package littlejlib.proj.prp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Finding the proj.json files under some folders, and turning an old string icon in one into the object. */
public final class IconMigration {

    private IconMigration() { }

    static final Set<String> SKIP = Set.of(".git", "node_modules", "target", ".m2", ".claude", ".idea", "build");
    static final int DEPTH = 6;

    /** One file whose icon is still a string: the string, and the object it becomes (null: no place for it). */
    public record Step(Path json, String old, IconSpec spec) { }

    /** Every {@code prp/proj.json} under the roots, to a few folders deep. */
    public static List<Path> find(List<Path> roots) {
        var out = new ArrayList<Path>();
        for (var root : roots) {
            if (!Files.isDirectory(root)) continue;
            try {
                Files.walkFileTree(root, Set.of(), DEPTH, new SimpleFileVisitor<>() {
                    @Override
                    public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) {
                        var n = d.getFileName() == null ? "" : d.getFileName().toString();
                        return !d.equals(root) && SKIP.contains(n) ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                        if (f.getFileName().toString().equals("proj.json") && f.getParent().getFileName() != null
                                && f.getParent().getFileName().toString().equals("prp")) out.add(f);
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path f, IOException e) {
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException e) {
                System.err.println("[IconMigration] " + root + ": " + e.getMessage());
            }
        }
        return out.stream().distinct().sorted().toList();
    }

    /** The step for one proj.json, or null when its icon is not a string. */
    public static Step plan(Path json) {
        try {
            var tree = JsonParser.parseString(Files.readString(json, StandardCharsets.UTF_8));
            if (!tree.isJsonObject() || !(tree.getAsJsonObject().get("icon") instanceof JsonPrimitive old)) return null;
            var folder = json.getParent();
            return new Step(json, old.getAsString(), IconLegacy.toSpec(old.getAsString(), folder.getParent(), folder));
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /** Rewrites the file with the object in place of the string, every other field and its order kept. */
    public static void apply(Step s) throws IOException {
        var tree = JsonParser.parseString(Files.readString(s.json(), StandardCharsets.UTF_8)).getAsJsonObject();
        if (s.spec() == null) tree.remove("icon");
        else tree.add("icon", ProjFile.GSON.toJsonTree(s.spec()));
        Files.writeString(s.json(), ProjFile.GSON.toJson((JsonObject) tree) + "\n", StandardCharsets.UTF_8);
    }
}
