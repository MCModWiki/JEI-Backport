package jeibuild;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.CacheableTask;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Reads {@code inputJar}, remaps every {@code .class} entry through the
 * forward (or reverse) MCP mapping, and writes the result to {@code outputJar}.
 *
 * <p>Used at deobf time to turn the obfuscated vanilla MC 1.2.5 client.jar
 * into a {@code net.minecraft.src.*}-named compileOnly classpath. Could be
 * used in either direction by flipping {@link #getReverse()}.
 *
 * <p>Non-class entries (assets, sounds, META-INF) are streamed through
 * unchanged. The CODESIGN.SF / CODESIGN.RSA Mojang signed entries are
 * dropped since their signatures are invalidated by the bytecode rewrite.
 */
@CacheableTask
public abstract class RemapJarTask extends DefaultTask {

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getInputJar();

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getSrgFile();

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getFieldsCsv();

    @InputFile @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getMethodsCsv();

    @Input
    public abstract Property<Boolean> getReverse();

    @OutputFile
    public abstract RegularFileProperty getOutputJar();

    @TaskAction
    public void run() throws IOException {
        McpMappings mappings = McpMappings.load(
                getSrgFile().get().getAsFile(),
                getFieldsCsv().get().getAsFile(),
                getMethodsCsv().get().getAsFile());
        getLogger().lifecycle("[remap-jar] loaded mappings: {} classes, {} fields, {} methods",
                mappings.classCount(), mappings.fieldCount(), mappings.methodCount());

        Remapper remapper = getReverse().getOrElse(false)
                ? mappings.reobfRemapper()
                : mappings.deobfRemapper();

        java.io.File out = getOutputJar().get().getAsFile();
        out.getParentFile().mkdirs();
        int classesIn = 0, classesOut = 0, otherEntries = 0;

        try (ZipFile in = new ZipFile(getInputJar().get().getAsFile());
             ZipOutputStream zout = new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(out.toPath())))) {

            Enumeration<? extends ZipEntry> entries = in.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (entry.isDirectory()) continue;
                String name = entry.getName();

                // Drop the Mojang signature entries; the rewrite invalidates them.
                if (name.equals("META-INF/CODESIGN.SF") || name.equals("META-INF/CODESIGN.RSA")
                        || name.equals("META-INF/MANIFEST.MF")) {
                    continue;
                }

                if (name.endsWith(".class")) {
                    classesIn++;
                    byte[] original;
                    try (InputStream is = in.getInputStream(entry)) {
                        original = readAll(is);
                    }
                    byte[] remapped;
                    String remappedInternalName;
                    try {
                        ClassReader reader = new ClassReader(original);
                        ClassWriter writer = new ClassWriter(0);
                        ClassRemapper cr = new ClassRemapper(writer, remapper);
                        reader.accept(cr, 0);
                        remapped = writer.toByteArray();
                        // Re-read just for the new class name; cheaper than carrying it through.
                        remappedInternalName = new ClassReader(remapped).getClassName();
                    } catch (RuntimeException e) {
                        throw new GradleException("Failed to remap class entry " + name + ": " + e.getMessage(), e);
                    }
                    String outName = remappedInternalName + ".class";
                    ZipEntry outEntry = new ZipEntry(outName);
                    zout.putNextEntry(outEntry);
                    zout.write(remapped);
                    zout.closeEntry();
                    classesOut++;
                } else {
                    otherEntries++;
                    ZipEntry outEntry = new ZipEntry(name);
                    zout.putNextEntry(outEntry);
                    try (InputStream is = in.getInputStream(entry)) {
                        copy(is, zout);
                    }
                    zout.closeEntry();
                }
            }
        }
        getLogger().lifecycle("[remap-jar] {} → {} ({} classes remapped, {} other entries)",
                getInputJar().get().getAsFile().getName(),
                out.getName(), classesOut, otherEntries);
        if (classesIn != classesOut) {
            throw new GradleException("Class count drift during remap: " + classesIn + " in, " + classesOut + " out");
        }
    }

    private static byte[] readAll(InputStream is) throws IOException {
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream(4096);
        copy(is, baos);
        return baos.toByteArray();
    }

    private static void copy(InputStream in, java.io.OutputStream out) throws IOException {
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }
}
