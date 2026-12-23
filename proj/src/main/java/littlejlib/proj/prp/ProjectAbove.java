package littlejlib.proj.prp;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Stops a new prp folder appearing in a module or sub-folder of a project that already has one. */
public final class ProjectAbove {

    private ProjectAbove() { }

    /**
     * The nearest project above the one {@code prpDir} belongs to, or null. Always null when
     * {@code prpDir} is already in use: a sub-folder that has its own PRPs stays a project.
     */
    public static Path of(Path prpDir) {
        var project = ProjNames.projectOf(prpDir);
        if (project == null || inUse(prpDir.toAbsolutePath().normalize())) return null;
        for (var up = project.getParent(); up != null; up = up.getParent()) {
            if (inUse(up.resolve("prp"))) return up;
        }
        return null;
    }

    public static String name(Path project) {
        var p = ProjFile.read(project);
        if (p != null && p.name() != null && !p.name().isBlank()) return p.name();
        var folder = project.getFileName();
        return folder == null ? project.toString() : folder.toString();
    }

    public static String refusal(Path prpDir, Path above) {
        var project = ProjNames.projectOf(prpDir);
        return project + " is inside the project '" + name(above) + "', whose PRPs are in " + above.resolve("prp")
                + "\nuse: --dir " + above
                + "\nto make " + project.getFileName() + " a project of its own: proj prp new --here --dir " + project + " \"<name>\"";
    }

    static boolean inUse(Path prpDir) {
        if (!Files.isDirectory(prpDir)) return false;
        try (var files = Files.list(prpDir)) {
            return files.map(p -> p.getFileName().toString())
                    .anyMatch(n -> n.equals("proj.json") || n.equals("workplan.jsonl") || PrpFiles.isNew(n) || PrpFiles.isLegacy(n));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
