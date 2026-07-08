package jeibuild;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputDirectory;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * Reobf-after-compile task: walks {@code inputDir} for .class files, runs
 * each through the reverse MCP mapping (MCP names → obf), and writes the
 * results to {@code outputDir} at their (possibly renamed) internal-name path.
 *
 * <p>For mc-1.2.5: our compiled main classes live under packages like
 * {@code org/ftbwiki/mod/...} which are not in the SRG, so the file paths
 * don't move. What gets rewritten is the bytecode references inside our
 * classes — every {@code net/minecraft/src/Item} reference becomes
 * {@code aaw}, every {@code net/minecraft/src/ItemStack.itemID} becomes
 * the obfuscated field name, etc. This makes our compiled classes link
 * against the runtime Forge 1.2.5 jarmod, which ships MC at obf names.
 *
 * <p>Symmetric to {@link RemapJarTask} but operates on directories of
 * loose class files, which is what {@code compileJava}'s output looks like.
 */
public abstract class RemapClassDirTask extends DefaultTask {

    @InputDirectory @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getInputDir();

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSrgFile();

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getFieldsCsv();

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getMethodsCsv();

    /**
     * Deobf jar used to seed the class hierarchy. Required for correct
     * remapping of method calls on subclasses where the method is actually
     * declared on a parent (see McpMappings javadoc).
     */
    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getHierarchyJar();

    @Input
    public abstract Property<Boolean> getReverse();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDir();

    @TaskAction
    public void run() throws IOException {
        McpMappings mappings = McpMappings.load(
                getSrgFile().get().getAsFile(),
                getFieldsCsv().get().getAsFile(),
                getMethodsCsv().get().getAsFile());
        mappings.loadHierarchyFromDeobfJar(getHierarchyJar().get().getAsFile());
        // Load OUR class hierarchy too — overrides like RenderGui.drawScreen
        // need to know that RenderGui extends GuiScreen so the remapper can
        // walk up to the GuiScreen.drawScreen mapping in the SRG.
        mappings.loadHierarchyFromClassDir(getInputDir().get().getAsFile());
        getLogger().lifecycle("[remap-classes] hierarchy size: {} classes", mappings.hierarchySize());

        Remapper remapper = getReverse().getOrElse(false)
                ? mappings.reobfRemapper()
                : mappings.deobfRemapper();

        Path inDir = getInputDir().get().getAsFile().toPath();
        Path outDir = getOutputDir().get().getAsFile().toPath();
        // Wipe the output directory each run — Gradle's @OutputDirectory cleans
        // it on cache invalidation but not when the input set changes shape
        // (e.g. a class is renamed away). Manual cleanup keeps stale outputs
        // from polluting downstream Jar tasks.
        if (Files.exists(outDir)) {
            try (Stream<Path> walk = Files.walk(outDir)) {
                walk.sorted(java.util.Comparator.reverseOrder())
                        .map(Path::toFile)
                        .forEach(java.io.File::delete);
            }
        }
        Files.createDirectories(outDir);

        int total = 0;
        try (Stream<Path> walk = Files.walk(inDir)) {
            for (Path p : (Iterable<Path>) walk::iterator) {
                if (Files.isDirectory(p)) continue;
                String relative = inDir.relativize(p).toString().replace(java.io.File.separator, "/");
                if (!relative.endsWith(".class")) {
                    Path dst = outDir.resolve(relative);
                    Files.createDirectories(dst.getParent());
                    Files.copy(p, dst);
                    continue;
                }
                byte[] original = Files.readAllBytes(p);
                byte[] remapped;
                String remappedName;
                try {
                    ClassReader reader = new ClassReader(original);
                    ClassWriter writer = new ClassWriter(0);
                    ClassRemapper cr = new ClassRemapper(writer, remapper);
                    reader.accept(cr, 0);
                    remapped = writer.toByteArray();
                    remappedName = new ClassReader(remapped).getClassName();
                } catch (RuntimeException e) {
                    throw new GradleException("Failed to remap class file " + relative + ": " + e.getMessage(), e);
                }
                Path dst = outDir.resolve(remappedName + ".class");
                Files.createDirectories(dst.getParent());
                Files.write(dst, remapped);
                total++;
            }
        }
        getLogger().lifecycle("[remap-classes] rewrote {} classes from {} → {}", total, inDir, outDir);
    }
}
