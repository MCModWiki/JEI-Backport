package jeibuild;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.commons.Remapper;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Parses MCP 6.2 mapping files (client.srg + fields.csv + methods.csv) into
 * forward (obf → MCP) and reverse (MCP → obf) ASM {@link Remapper}s.
 *
 * <p>The SRG file is the canonical source of class/field/method renames and
 * carries searge-style names (e.g. {@code field_1003_b}, {@code func_1000_a}).
 * The CSVs map those searge names to human-readable MCP names
 * ({@code mc}, {@code addEntity}). The forward remapper applies SRG then CSV;
 * the reverse remapper applies CSV-then-SRG in reverse, since at reobf time
 * our compiled code references MC types and members by their MCP names.
 *
 * <p>Class names that don't appear in the SRG (e.g. {@code argo/jdom/...}
 * library code embedded in vanilla MC) are passed through unchanged. Methods
 * and fields not in the SRG (overrides of java.lang.Object methods,
 * unmapped private members) are likewise unchanged.
 *
 * <p><b>Class-hierarchy lookups.</b> When javac compiles
 * {@code mc.thePlayer.getCurrentEquippedItem()} where {@code thePlayer} is
 * statically typed as {@code EntityPlayerSP}, the call site becomes
 * {@code invokevirtual EntityPlayerSP.getCurrentEquippedItem()} — even
 * though the method is defined on the parent {@code EntityPlayer}. The SRG
 * only carries the entry under {@code EntityPlayer}, so a direct
 * {@code (EntityPlayerSP, getCurrentEquippedItem, …)} lookup misses and
 * the call leaks through unmapped — leading to a runtime
 * {@code NoSuchMethodError: vq.getCurrentEquippedItem()…}.
 *
 * <p>The fix is to walk the deobf class hierarchy when a direct lookup
 * misses: for each parent up the chain, retry the lookup keyed under the
 * parent's name. The hierarchy is parsed once from the deobf jar produced
 * by the deobf step and cached in {@link #deobfSuperclass}.
 */
public final class McpMappings {

    /** obf internal name → MCP internal name (e.g. "aaw" → "net/minecraft/src/Item"). */
    private final Map<String, String> classObfToMcp = new HashMap<>();
    /** MCP internal name → obf internal name. */
    private final Map<String, String> classMcpToObf = new HashMap<>();

    /** "obfOwner/obfName" → MCP field name. */
    private final Map<String, String> fieldObfToMcp = new HashMap<>();
    /** "mcpOwner/mcpName" → obf field name. */
    private final Map<String, String> fieldMcpToObf = new HashMap<>();

    /** "obfOwner/obfName obfDesc" → MCP method name. */
    private final Map<String, String> methodObfToMcp = new HashMap<>();
    /** "mcpOwner/mcpName mcpDesc" → obf method name. */
    private final Map<String, String> methodMcpToObf = new HashMap<>();

    /** Deobf-side superclass chain: deobf internal name → deobf parent internal name. */
    private final Map<String, String> deobfSuperclass = new HashMap<>();
    /** Obf-side superclass chain: obf internal name → obf parent internal name. */
    private final Map<String, String> obfSuperclass = new HashMap<>();

    private McpMappings() {}

    public static McpMappings load(File srg, File fieldsCsv, File methodsCsv) throws IOException {
        Map<String, String> seargeToMcpField = parseCsv(fieldsCsv);
        Map<String, String> seargeToMcpMethod = parseCsv(methodsCsv);

        McpMappings m = new McpMappings();
        try (BufferedReader r = Files.newBufferedReader(srg.toPath(), StandardCharsets.UTF_8)) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split(" +");
                if (parts.length < 2) continue;
                String tag = parts[0];
                if ("CL:".equals(tag) && parts.length >= 3) {
                    String obfCls = parts[1];
                    String mcpCls = parts[2];
                    m.classObfToMcp.put(obfCls, mcpCls);
                    m.classMcpToObf.put(mcpCls, obfCls);
                } else if ("FD:".equals(tag) && parts.length >= 3) {
                    String[] obf = splitOwnerMember(parts[1]);
                    String[] mcp = splitOwnerMember(parts[2]);
                    if (obf == null || mcp == null) continue;
                    String mcpName = seargeToMcpField.getOrDefault(mcp[1], mcp[1]);
                    m.fieldObfToMcp.put(obf[0] + "/" + obf[1], mcpName);
                    m.fieldMcpToObf.put(mcp[0] + "/" + mcpName, obf[1]);
                } else if ("MD:".equals(tag) && parts.length >= 5) {
                    String[] obf = splitOwnerMember(parts[1]);
                    String obfDesc = parts[2];
                    String[] mcp = splitOwnerMember(parts[3]);
                    String mcpDesc = parts[4];
                    if (obf == null || mcp == null) continue;
                    String mcpName = seargeToMcpMethod.getOrDefault(mcp[1], mcp[1]);
                    m.methodObfToMcp.put(obf[0] + "/" + obf[1] + " " + obfDesc, mcpName);
                    m.methodMcpToObf.put(mcp[0] + "/" + mcpName + " " + mcpDesc, obf[1]);
                }
            }
        }
        return m;
    }

    /**
     * Reads every class file in {@code jar} and records its (deobf, super)
     * relationship. Used by the remappers to walk the class hierarchy when
     * a direct {@code (owner, name, desc)} lookup misses — see the class-level
     * javadoc for why this is necessary.
     *
     * <p>The same jar is used for both deobf-direction and reobf-direction
     * hierarchy: we record under the class's own internal name (which is
     * deobf-style), and additionally translate to obf names via the class
     * map so the deobf-direction remapper can walk parents from an obf
     * starting point.
     */
    public void loadHierarchyFromDeobfJar(File deobfJar) throws IOException {
        try (ZipFile zf = new ZipFile(deobfJar)) {
            Enumeration<? extends ZipEntry> entries = zf.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                if (!entry.getName().endsWith(".class")) continue;
                try (InputStream is = zf.getInputStream(entry)) {
                    recordHierarchy(new ClassReader(is));
                }
            }
        }
    }

    /**
     * Walks {@code dir} for {@code .class} files and adds each
     * (className, superName) pair to the hierarchy. Required so the
     * reobf-side hierarchy walker can resolve overrides on OUR own classes —
     * e.g. {@code RenderGui extends GuiScreen} so {@code RenderGui.drawScreen}
     * can be remapped via the {@code GuiScreen.drawScreen} entry in the SRG.
     * Without this the override emits with its deobf name unchanged and the
     * runtime virtual dispatch resolves to the parent's no-op default
     * instead of our impl.
     */
    public void loadHierarchyFromClassDir(File dir) throws IOException {
        if (!dir.exists()) return;
        java.nio.file.Path root = dir.toPath();
        try (java.util.stream.Stream<java.nio.file.Path> walk = java.nio.file.Files.walk(root)) {
            for (java.nio.file.Path p : (Iterable<java.nio.file.Path>) walk::iterator) {
                if (java.nio.file.Files.isDirectory(p)) continue;
                if (!p.toString().endsWith(".class")) continue;
                try (InputStream is = java.nio.file.Files.newInputStream(p)) {
                    recordHierarchy(new ClassReader(is));
                }
            }
        }
    }

    private void recordHierarchy(ClassReader cr) {
        String deobfName = cr.getClassName();
        String deobfSuper = cr.getSuperName();
        if (deobfName == null || deobfSuper == null) return;
        deobfSuperclass.put(deobfName, deobfSuper);
        // Also record the obf-side relationship for the deobf-direction
        // remapper. Translate via the class map; classes not in the SRG
        // (library code, embedded argo/paulscode/..., and our own classes
        // outside the SRG namespace) keep the same name on both sides.
        String obfName = classMcpToObf.getOrDefault(deobfName, deobfName);
        String obfSuper = classMcpToObf.getOrDefault(deobfSuper, deobfSuper);
        obfSuperclass.put(obfName, obfSuper);
    }

    private static Map<String, String> parseCsv(File csv) throws IOException {
        Map<String, String> out = new HashMap<>();
        try (BufferedReader r = Files.newBufferedReader(csv.toPath(), StandardCharsets.UTF_8)) {
            String line = r.readLine(); // skip header
            while ((line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                int c1 = line.indexOf(',');
                if (c1 < 0) continue;
                int c2 = line.indexOf(',', c1 + 1);
                if (c2 < 0) continue;
                String searge = line.substring(0, c1);
                String name = line.substring(c1 + 1, c2);
                if (!searge.isEmpty() && !name.isEmpty()) {
                    out.put(searge, name);
                }
            }
        }
        return out;
    }

    private static String[] splitOwnerMember(String qualified) {
        int slash = qualified.lastIndexOf('/');
        if (slash < 0) return null;
        return new String[]{ qualified.substring(0, slash), qualified.substring(slash + 1) };
    }

    public Remapper deobfRemapper() {
        return new Remapper() {
            @Override public String map(String internalName) {
                String mapped = classObfToMcp.get(internalName);
                return mapped != null ? mapped : internalName;
            }
            @Override public String mapFieldName(String owner, String name, String descriptor) {
                String mapped = lookupWithHierarchy(fieldObfToMcp, obfSuperclass, owner, name, null);
                return mapped != null ? mapped : name;
            }
            @Override public String mapMethodName(String owner, String name, String descriptor) {
                String mapped = lookupWithHierarchy(methodObfToMcp, obfSuperclass, owner, name, descriptor);
                return mapped != null ? mapped : name;
            }
        };
    }

    public Remapper reobfRemapper() {
        return new Remapper() {
            @Override public String map(String internalName) {
                String mapped = classMcpToObf.get(internalName);
                return mapped != null ? mapped : internalName;
            }
            @Override public String mapFieldName(String owner, String name, String descriptor) {
                String mapped = lookupWithHierarchy(fieldMcpToObf, deobfSuperclass, owner, name, null);
                return mapped != null ? mapped : name;
            }
            @Override public String mapMethodName(String owner, String name, String descriptor) {
                String mapped = lookupWithHierarchy(methodMcpToObf, deobfSuperclass, owner, name, descriptor);
                return mapped != null ? mapped : name;
            }
        };
    }

    /**
     * Tries the direct {@code (owner, name[, descriptor])} key first, then
     * walks {@code superMap} from {@code owner} towards the root, retrying
     * the lookup at each parent. Used for both fields and methods (descriptor
     * may be null for fields).
     */
    private static String lookupWithHierarchy(Map<String, String> table, Map<String, String> superMap,
                                              String owner, String name, String descriptor) {
        String suffix = descriptor != null ? " " + descriptor : "";
        String mapped = table.get(owner + "/" + name + suffix);
        if (mapped != null) return mapped;
        String parent = superMap.get(owner);
        int safety = 0;
        while (parent != null && safety++ < 64) {
            mapped = table.get(parent + "/" + name + suffix);
            if (mapped != null) return mapped;
            parent = superMap.get(parent);
        }
        return null;
    }

    public int classCount() { return classObfToMcp.size(); }
    public int fieldCount() { return fieldObfToMcp.size(); }
    public int methodCount() { return methodObfToMcp.size(); }
    public int hierarchySize() { return deobfSuperclass.size(); }
}
