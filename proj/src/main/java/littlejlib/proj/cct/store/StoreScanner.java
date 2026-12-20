package littlejlib.proj.cct.store;

import module java.base;

import littlejlib.proj.claude.ClaudeHomes;

public final class StoreScanner {

    private StoreScanner() {}

    /** The project folders of every Claude home. A project worked on from two homes has a folder of one name in each. */
    public static List<Path> projectDirs() {
        var out = new ArrayList<Path>();
        for (var root : ClaudeHomes.each(ClaudeHomes.PROJECTS)) {
            try (var s = Files.list(root)) {
                out.addAll(s.filter(Files::isDirectory).sorted().toList());
            } catch (IOException | UncheckedIOException e) {
                // a home that cannot be listed does not hide the others
            }
        }
        return out;
    }

    public static List<SessionFile> scan() {
        var out = new ArrayList<SessionFile>();
        for (var dir : projectDirs()) collectProject(dir, out);
        return newestCopies(out);
    }

    /** A session copied or moved between folders has several files; only the one written last counts. */
    static List<SessionFile> newestCopies(List<SessionFile> files) {
        var out = new LinkedHashMap<String, SessionFile>();
        for (var f : files)
            out.merge(f.parentSessionId() + "/" + f.sessionId(), f, (a, b) -> b.lastModified() > a.lastModified() ? b : a);
        return List.copyOf(out.values());
    }

    public static List<SessionFile> scanProject(Path dir) {
        var out = new ArrayList<SessionFile>();
        collectProject(dir, out);
        return out;
    }

    private static void collectProject(Path dir, List<SessionFile> out) {
        var encoded = dir.getFileName().toString();
        try (var s = Files.list(dir)) {
            for (var entry : s.toList()) {
                if (Files.isRegularFile(entry)) topLevel(entry, encoded, out);
                else if (Files.isDirectory(entry)) subagents(entry, encoded, out);
            }
        } catch (IOException e) {
            // a folder we cannot list is reported as empty rather than aborting the scan
        }
    }

    private static void topLevel(Path file, String encoded, List<SessionFile> out) {
        var name = file.getFileName().toString();
        if (!name.endsWith(".jsonl")) return;
        out.add(describe(file, encoded, name.substring(0, name.length() - 6), null, false));
    }

    private static void subagents(Path sessionDir, String encoded, List<SessionFile> out) {
        var parent = sessionDir.getFileName().toString();
        if ("memory".equals(parent)) return;
        var subs = sessionDir.resolve("subagents");
        if (!Files.isDirectory(subs)) return;
        try (var s = Files.list(subs)) {
            for (var f : s.toList()) {
                var name = f.getFileName().toString();
                if (!name.endsWith(".jsonl")) continue;
                out.add(describe(f, encoded, name.substring(0, name.length() - 6), parent, true));
            }
        } catch (IOException e) {
            // ignore an unreadable subagents folder
        }
    }

    private static SessionFile describe(Path f, String encoded, String id,
                                        String parentId, boolean sub) {
        var size = 0L;
        var mtime = 0L;
        try {
            var a = Files.readAttributes(f, BasicFileAttributes.class);
            size = a.size();
            mtime = a.lastModifiedTime().toMillis();
        } catch (IOException e) {
            // keep zeroes; the indexer treats a zero-size file as nothing to read
        }
        return new SessionFile()
            .path(f.toString())
            .projectEncoded(encoded)
            .sessionId(id)
            .parentSessionId(parentId)
            .subagent(sub)
            .sizeBytes(size)
            .lastModified(mtime);
    }
}
