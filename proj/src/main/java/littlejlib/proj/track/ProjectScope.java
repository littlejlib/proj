package littlejlib.proj.track;

import littlejlib.proj.prp.ProjFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Projects named the way people and sessions name them: uuid, short name, 3- or 4-letter alias, or path.
 * The list comes from proj's machine-wide PRP index; a name it does not know makes it walk the folders once more.
 * Two matches is an error naming both, never a guess.
 */
public final class ProjectScope {

    private ProjectScope() { }

    public record Project(String name, String uuid, Path dir, String alias3, String alias4) {
        public boolean hasWorkplan() {
            return Files.isRegularFile(Workplan.file(dir.resolve("prp")));
        }
    }

    public static List<Project> known() throws IOException {
        var out = fromIndex(GlobalIndex.read());
        for (var dir : GlobalIndex.extraProjects())
            if (Files.isDirectory(dir.resolve("prp")) && out.stream().noneMatch(p -> p.dir().equals(dir))) out.add(at(dir));
        return out;
    }

    static List<Project> fromIndex(List<GlobalLine> lines) {
        var byDir = new LinkedHashMap<String, Project>();
        for (var l : lines) {
            if (l.project() == null || byDir.containsKey(l.project())) continue;
            var dir = Path.of(l.project());
            var uuid = l.projectUuid();
            var name = l.key();
            if (uuid == null || name == null) {
                var pj = ProjFile.read(dir);
                if (pj != null) {
                    if (uuid == null) uuid = pj.uuid();
                    if (name == null) name = pj.name();
                }
            }
            byDir.put(l.project(), new Project(name != null ? name : dir.getFileName().toString(), uuid, dir, l.alias3(), l.alias4()));
        }
        return new ArrayList<>(byDir.values());
    }

    static Project at(Path dir) {
        var pj = ProjFile.read(dir);
        return new Project(pj != null && pj.name() != null ? pj.name() : dir.getFileName().toString(), pj == null ? null : pj.uuid(), dir,
                pj == null ? null : pj.alias3(), pj == null ? null : pj.alias4());
    }

    static final long LOOK_MILLIS = 800;

    /** Projects of the code folders that the list does not have: base/project and base/organisation/project, never deeper, never a network drive, and only as long as {@link #LOOK_MILLIS}. */
    static List<Project> nearby(List<Project> known) {
        var end = System.currentTimeMillis() + LOOK_MILLIS;
        var have = known.stream().map(p -> p.dir().toAbsolutePath().normalize()).collect(java.util.stream.Collectors.toSet());
        var out = new ArrayList<Project>();
        for (var base : littlejlib.proj.group.Groups.code(new littlejlib.proj.SettingsManager().loadSettings()).existingBasePaths())
            for (var a : folders(base, end)) {
                var deeper = new ArrayList<Path>(List.of(a));
                deeper.addAll(folders(a, end));
                for (var d : deeper) if (System.currentTimeMillis() < end && !have.contains(d) && Files.isDirectory(d.resolve("prp"))) out.add(at(d));
            }
        return out;
    }

    static List<Path> folders(Path dir, long end) {
        var out = new ArrayList<Path>();
        if (System.currentTimeMillis() > end) return out;
        try (var s = Files.newDirectoryStream(dir, Files::isDirectory)) {
            for (var p : s) out.add(p.toAbsolutePath().normalize());
        } catch (IOException | java.nio.file.DirectoryIteratorException ignored) {
            // a folder that cannot be read holds no project for us
        }
        return out;
    }

    /** One project for a uuid, name, alias or path: from the list, else from the code folders at once. Never a walk of all folders. */
    public static Project resolve(String token) throws IOException {
        var seen = RESOLVED.get(token.strip().toLowerCase(Locale.ROOT));
        if (seen != null && Files.isDirectory(seen.dir())) return seen;
        var known = known();
        var hit = match(token, known);
        if (hit == null && (hit = match(token, nearby(known))) != null) GlobalIndex.learn(hit.dir());
        if (hit == null) throw new IllegalArgumentException("no project named " + token + " in proj's list of projects (" + GlobalIndex.ageText() + ") or in the code folders. Give its folder instead of its name, or read all folders again: proj prp find --rescan (may take minutes)");
        RESOLVED.put(token.strip().toLowerCase(Locale.ROOT), hit);
        RESOLVED.put(hit.name().toLowerCase(Locale.ROOT), hit);
        if (hit.uuid() != null) RESOLVED.put(hit.uuid(), hit);
        return hit;
    }

    static final String PRP_SUFFIX = "-[0-9A-HJ-NP-Za-hj-np-z]{1,4}$";

    /** Whether what stands before the {@code #} of a todo names this project: {@code billing} or {@code billing-2J}. */
    public static boolean names(String prefix, String project) throws IOException {
        if (prefix.equalsIgnoreCase(project)) return true;
        return prefix.replaceFirst(PRP_SUFFIX, "").equalsIgnoreCase(project) && match(prefix, known()) == null;
    }

    /** The project of a todo's name, with or without its PRP: {@code billing#5}, {@code billing-2J#5}. A project so named wins. */
    public static Project ofTodo(String prefix) throws IOException {
        var bare = prefix.replaceFirst(PRP_SUFFIX, "");
        if (bare.equals(prefix) || match(prefix, known()) != null) return resolve(prefix);
        if (match(bare, known()) != null) return resolve(bare);
        try {
            return resolve(prefix);
        } catch (IllegalArgumentException e) {
            return resolve(bare);
        }
    }

    /** What this process has resolved already: a project outside the index is walked for once, not on every request. */
    static final Map<String, Project> RESOLVED = new java.util.concurrent.ConcurrentHashMap<>();

    static Project match(String token, List<Project> known) {
        var t = token.strip();
        for (var p : known) if (t.equalsIgnoreCase(p.uuid())) return p;
        var named = known.stream().filter(p -> t.equalsIgnoreCase(p.name()) || t.equalsIgnoreCase(p.alias3()) || t.equalsIgnoreCase(p.alias4())).toList();
        if (named.size() > 1) throw new IllegalArgumentException(token + " names " + named.size() + " projects: "
                + String.join(", ", named.stream().map(p -> p.dir() + " (uuid " + p.uuid() + ")").toList()) + ". Use the uuid or the path.");
        if (named.size() == 1) return named.get(0);
        try {
            var asPath = Path.of(t).toAbsolutePath().normalize();
            for (var p : known) if (p.dir().toAbsolutePath().normalize().toString().toLowerCase(Locale.ROOT)
                    .equals(asPath.toString().toLowerCase(Locale.ROOT))) return p;
            if (Files.isDirectory(asPath.resolve("prp"))) {
                var pj = ProjFile.read(asPath);
                return new Project(pj != null && pj.name() != null ? pj.name() : asPath.getFileName().toString(),
                        pj == null ? null : pj.uuid(), asPath, pj == null ? null : pj.alias3(), pj == null ? null : pj.alias4());
            }
        } catch (RuntimeException ignored) {
            // not a path
        }
        return null;
    }

    /** Short name to directory, in the order given, for {@link WorkGraph#load}. */
    public static Map<String, Path> dirs(List<Project> projects) {
        var out = new LinkedHashMap<String, Path>();
        for (var p : projects) out.put(p.name(), p.dir());
        return out;
    }
}
