package littlejlib.proj.cct.store;

import module java.base;

/**
 * Where this half of proj keeps its own files. The claude-code store it reads: {@link littlejlib.proj.claude.ClaudeHomes}.
 * <p>
 * The app home moved here from {@code ~/xyz-jphil/ccsearchconv} when this became part of proj: one
 * organisation, one project, one settings folder. The INDEX is under proj's cache folder (cct/db/Db).
 */
public final class StorePaths {

    private StorePaths() {}

    public static Path tempRoot() {
        var local = System.getenv("LOCALAPPDATA");
        if (local != null && !local.isBlank()) return Path.of(local, "Temp", "claude");
        return Path.of(System.getProperty("java.io.tmpdir"), "claude");
    }

    public static Path appHome() {
        return littlejlib.proj.util.AppPaths.home().resolve("cctranscripts");
    }

    public static Path trashDir() { return appHome().resolve("trash"); }

    public static Path exportDir() { return appHome().resolve("exports"); }

    public static Path settingsFile() { return appHome().resolve("Settings.toml"); }

    public static Path scratchFile() { return appHome().resolve("scratch.txt"); }

    public static Path logFile() { return appHome().resolve("cctranscripts.log"); }

    public static void ensureAppHome() {
        try {
            Files.createDirectories(trashDir());
            Files.createDirectories(exportDir());
        } catch (IOException e) {
            throw new UncheckedIOException("cannot create app home " + appHome(), e);
        }
    }
}
