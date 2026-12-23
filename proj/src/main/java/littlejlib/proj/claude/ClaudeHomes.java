package littlejlib.proj.claude;

import module java.base;

import littlejlib.proj.config.SettingsCodec;
import littlejlib.proj.config.Toml;
import littlejlib.proj.util.AppPaths;

/**
 * The folders in which Claude Code keeps its state: {@code projects/}, {@code sessions/}, {@code history.jsonl}.
 * A machine can have several, because a session started with {@code CLAUDE_CONFIG_DIR} keeps everything in that
 * folder and nothing in {@code ~/.claude}. This is the only place that knows them: every reader goes over
 * {@link #each}, and nothing else builds a path to one.
 */
public final class ClaudeHomes {

    private ClaudeHomes() { }

    public static final String ENV = "CLAUDE_CONFIG_DIR", PROJECTS = "projects", SESSIONS = "sessions", HISTORY = "history.jsonl";

    /** The CLAUDE_CONFIG_DIR of the client the daemon is serving ("" when it has none); null: this process's own. */
    static volatile String caller;

    /** Runs {@code work} with a client's CLAUDE_CONFIG_DIR in place of this process's, which is whoever started the daemon. */
    public static <T> T asCaller(String configDir, Supplier<T> work) {
        caller = configDir == null ? "" : configDir;
        try {
            return work.get();
        } finally {
            caller = null;
        }
    }

    /** CLAUDE_CONFIG_DIR as an absolute path, or null. */
    public static String configDir() {
        var c = caller;
        var dir = c != null ? c : System.getenv(ENV);
        return dir == null || dir.isBlank() ? null : path(dir.strip()).map(p -> p.toAbsolutePath().toString()).orElse(null);
    }

    public static Path standard() {
        return Path.of(System.getProperty("user.home"), ".claude");
    }

    /** The home of the calling process, whether it exists or not: CLAUDE_CONFIG_DIR, else {@code ~/.claude}. */
    public static Path own() {
        var dir = configDir();
        return dir == null ? standard() : Path.of(dir);
    }

    /** Every home that exists: the calling process's, {@code ~/.claude}, then the claudeHomes setting. */
    public static List<Path> all() {
        return distinct(Stream.concat(Stream.of(own(), standard()), listed().stream().flatMap(e -> expand(e).stream()))
                .filter(Files::isDirectory));
    }

    /** One file or folder of every home, where it exists. */
    public static List<Path> each(String name) {
        return distinct(all().stream().map(h -> h.resolve(name)).filter(Files::exists));
    }

    /** For a message that says nothing was found. */
    public static String searched() {
        var dirs = all().stream().map(h -> h.resolve(PROJECTS).toString()).toList();
        return dirs.isEmpty() ? "there is no Claude home to search: " + own() + " does not exist"
                : "searched " + String.join(", ", dirs) + " (the setting claudeHomes adds others)";
    }

    /** The home a transcript is in, or null. */
    public static Path of(Path transcript) {
        for (var p = transcript == null ? null : transcript.getParent(); p != null; p = p.getParent())
            if (p.endsWith(PROJECTS)) return p.getParent();
        return null;
    }

    /** The same, but null for {@code ~/.claude}, which a Claude Code started without CLAUDE_CONFIG_DIR uses anyway. */
    public static Path toSet(Path transcript) {
        return forHome(of(transcript));
    }

    /** The folder to put in CLAUDE_CONFIG_DIR to reach a session whose files are in {@code home}: null for ~/.claude. */
    public static Path forHome(Path home) {
        return home == null || same(home, standard()) ? null : home;
    }

    public static boolean same(Path a, Path b) {
        return a != null && b != null && real(a).equals(real(b));
    }

    static List<String> listed() {
        try {
            return Toml.list(Toml.parse(Files.readString(AppPaths.settings(), StandardCharsets.UTF_8)), SettingsCodec.CLAUDE_HOMES);
        } catch (IOException | RuntimeException e) {
            return List.of();
        }
    }

    /** A folder, or with {@code \*} at the end every folder in it that has a {@code projects} folder. */
    static List<Path> expand(String entry) {
        var e = entry.strip();
        if (e.startsWith("~")) e = System.getProperty("user.home") + e.substring(1);
        if (!e.endsWith("\\*") && !e.endsWith("/*")) return path(e).filter(Path::isAbsolute).stream().toList();
        var parent = path(e.substring(0, e.length() - 1)).filter(Path::isAbsolute).orElse(null);
        if (parent == null) return List.of();
        try (var dirs = Files.list(parent)) {
            return dirs.filter(d -> Files.isDirectory(d.resolve(PROJECTS))).sorted().toList();
        } catch (IOException | UncheckedIOException x) {
            return List.of();
        }
    }

    /** Two names of one folder count once, under the first name. */
    static List<Path> distinct(Stream<Path> paths) {
        var out = new LinkedHashMap<Path, Path>();
        paths.forEach(p -> out.putIfAbsent(real(p), p));
        return List.copyOf(out.values());
    }

    static Path real(Path p) {
        try {
            return p.toRealPath();
        } catch (IOException e) {
            return p.toAbsolutePath().normalize();
        }
    }

    static Optional<Path> path(String s) {
        try {
            return Optional.of(Path.of(s));
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }
}
