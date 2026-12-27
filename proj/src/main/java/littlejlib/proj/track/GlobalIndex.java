package littlejlib.proj.track;

import littlejlib.proj.prp.PrpDirFinder;
import littlejlib.proj.prp.ProjFile;
import littlejlib.proj.util.AppPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Every PRP proj can find, in one file in proj's own folder ({@code prp-global.jsonl}). A cache of a
 * cache: rebuilt by walking the roots, never written into any project, safe to delete.
 */
public final class GlobalIndex {

    private GlobalIndex() { }

    /** A folder to walk and how many levels below it projects may sit. */
    public record Root(Path dir, int depth) { }

    public static Path file() {
        return AppPaths.home().resolve("prp-global.jsonl");
    }

    public static List<GlobalLine> build(List<Root> roots) {
        var dirs = new LinkedHashSet<Path>();
        for (var r : roots) {
            try {
                var t = System.currentTimeMillis();
                var found = Files.isDirectory(r.dir()) ? PrpDirFinder.find(r.dir(), r.depth()) : List.<Path>of();
                dirs.addAll(found);
                System.err.println("[prp find] " + r.dir() + " (depth " + r.depth() + "): " + found.size() + " prp folders in "
                        + (System.currentTimeMillis() - t) / 1000 + " s");
            } catch (IOException | RuntimeException e) {
                System.err.println("[prp find] skipped " + r.dir() + ": " + e.getMessage());
            }
        }
        var out = new ArrayList<GlobalLine>();
        var t = System.currentTimeMillis();
        for (var prpDir : dirs) {
            try {
                out.addAll(linesOf(prpDir));
            } catch (IOException | RuntimeException e) {
                System.err.println("[prp find] skipped " + prpDir + ": " + e.getMessage());
            }
        }
        System.err.println("[prp find] read " + out.size() + " PRPs in " + (System.currentTimeMillis() - t) / 1000 + " s");
        return out;
    }

    static List<GlobalLine> linesOf(Path prpDir) throws IOException {
        var out = new ArrayList<GlobalLine>();
        var project = prpDir.getParent();
        var pj = ProjFile.read(project);
        var key = pj == null || pj.name() == null || pj.name().isBlank() ? null : pj.name();
        var a3 = pj == null ? null : pj.alias3();
        var a4 = pj == null ? null : pj.alias4();
        for (var l : PrpIndex.build(prpDir))
            out.add(new GlobalLine().project(project.toString()).projectUuid(pj == null ? null : pj.uuid()).key(key).alias3(a3).alias4(a4)
                    .number(l.number()).uuid(l.uuid())
                    .name(l.name()).file(prpDir.resolve(l.file()).toString()).state(l.state())
                    .summary(l.summary()).progress(l.progress()).updated(l.updated()).was(l.was()));
        return out;
    }

    /** Projects with todos but no PRP yet: the list above has no line for them. */
    static Path extras() {
        return AppPaths.home().resolve("prp-global-projects.txt");
    }

    static List<Path> extraProjects() throws IOException {
        return Files.isRegularFile(extras()) ? Files.readAllLines(extras(), StandardCharsets.UTF_8).stream().filter(s -> !s.isBlank()).map(Path::of).toList() : List.of();
    }

    /** Reads this one project again and puts it into the list; no other folder is looked at. The age of the list stays. */
    public static void learn(Path project) throws IOException {
        var dir = project.toAbsolutePath().normalize();
        var prpDir = dir.resolve("prp");
        if (!Files.isDirectory(prpDir)) return;
        var lines = linesOf(prpDir);
        if (lines.isEmpty()) {
            Jsonl.locked(extras(), () -> {
                if (!extraProjects().contains(dir)) Files.writeString(extras(), dir + "\n", StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
                return null;
            });
            return;
        }
        replace(l -> Path.of(l.project()).toAbsolutePath().normalize().equals(dir), lines, true);
    }

    /** Walks one base again and replaces its part of the list. False when it came back nearly empty (a drive that is reconnecting): the old part stays. */
    public static boolean refresh(Path base, int depth) throws IOException {
        var root = base.toAbsolutePath().normalize();
        java.util.function.Predicate<GlobalLine> mine = l -> Path.of(l.project()).toAbsolutePath().normalize().startsWith(root);
        var before = read().stream().filter(mine).count();
        var fresh = build(List.of(new Root(root, depth)));
        if (before >= 20 && fresh.size() * 4L < before) return false;
        replace(mine, fresh, true);
        return true;
    }

    static void replace(java.util.function.Predicate<GlobalLine> old, List<GlobalLine> fresh, boolean keepAge) throws IOException {
        var f = file();
        Files.createDirectories(f.getParent());
        Jsonl.locked(f, () -> {
            var age = Files.isRegularFile(f) ? Files.getLastModifiedTime(f) : java.nio.file.attribute.FileTime.fromMillis(0);
            var all = new ArrayList<>(read());
            all.removeIf(old);
            all.addAll(fresh);
            store(all);
            if (keepAge) Files.setLastModifiedTime(f, age);
            return null;
        });
    }

    /** The code folders were all read again: the list counts as fresh. */
    public static void codeWasRead() {
        file().toFile().setLastModified(System.currentTimeMillis());
    }

    static Path mark(String group) {
        return AppPaths.home().resolve("prp-global-read-" + group.replaceAll("[^A-Za-z0-9_-]", "_"));
    }

    /** Remembers over restarts of the daemon when a group was last read whole. */
    public static void markRead(String group) {
        try {
            Files.writeString(mark(group), Now.iso());
        } catch (IOException e) {
            System.err.println("[prp find] " + e.getMessage());
        }
    }

    /** When a group was last read whole, in epoch milliseconds; 0 when never. */
    public static long readAt(String group) {
        return mark(group).toFile().lastModified();
    }

    static void store(List<GlobalLine> lines) throws IOException {
        var f = file();
        var tmp = f.resolveSibling(f.getFileName() + ".tmp");
        Files.writeString(tmp, lines.stream().map(l -> Jsonl.GSON.toJson(l) + "\n").collect(Collectors.joining()), StandardCharsets.UTF_8);
        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
    }

    public static void write(List<GlobalLine> lines) throws IOException {
        var f = file();
        Files.createDirectories(f.getParent());
        Jsonl.locked(f, () -> {
            store(lines);
            return null;
        });
    }

    /** Walks the configured group bases (plus {@code extra}) again and rewrites the cache. */
    public static List<GlobalLine> rebuild(List<Root> extra) throws IOException {
        var list = new ArrayList<Root>();
        for (var g : littlejlib.proj.group.Groups.of(new littlejlib.proj.SettingsManager().loadSettings()))
            for (var base : g.existingBasePaths()) list.add(new Root(base, g.depth()));
        list.addAll(extra);
        var lines = build(list);
        write(lines);
        littlejlib.proj.group.Groups.of(new littlejlib.proj.SettingsManager().loadSettings()).forEach(g -> markRead(g.slug()));
        System.err.println("indexed " + lines.size() + " PRPs from " + list.size() + " folders");
        return lines;
    }

    public static List<GlobalLine> read() throws IOException {
        return Jsonl.read(file(), GlobalLine.class);
    }

    public static String ageText() {
        var m = ageMinutes();
        return m == Long.MAX_VALUE ? "not written yet" : (m < 120 ? m + " minutes" : m < 2880 ? m / 60 + " hours" : m / 1440 + " days") + " old";
    }

    /** Minutes since the cache was written; a large number when there is none. */
    public static long ageMinutes() {
        try {
            return (System.currentTimeMillis() - Files.getLastModifiedTime(file()).toMillis()) / 60_000;
        } catch (IOException e) {
            return Long.MAX_VALUE;
        }
    }
}
