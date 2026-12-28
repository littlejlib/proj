package littlejlib.proj.track;

import littlejlib.proj.prp.Base34;
import littlejlib.proj.prp.PrpSessionStore;
import littlejlib.proj.prp.PrpUuid;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Work items across all projects (PRP 002G): naming one ({@code billing#5} or its uuid), what a PRP sent,
 * what came out of an item, and which PRP a session works on.
 */
public final class Todos {

    private Todos() { }

    public record Ref(String project, Path prpDir, Item item, TodoNames names) {
        public String token() {
            return names.of(project, prpDir, item);
        }
    }

    /** Every item of every known project; {@code here} is read too when the index does not know it yet. */
    public static List<Ref> all(Path here) throws IOException {
        var dirs = new LinkedHashMap<Path, String>();
        if (here != null) dirs.put(here.toAbsolutePath().normalize(), nameOf(here));
        for (var p : ProjectScope.known())
            dirs.putIfAbsent(p.dir().resolve("prp").toAbsolutePath().normalize(), p.name());
        var names = TodoNames.load();
        try (var pool = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var reads = dirs.entrySet().stream().map(e -> pool.submit(() -> refs(e.getKey(), e.getValue(), names))).toList();
            var out = new ArrayList<Ref>();
            for (var r : reads) out.addAll(r.get());
            return out;
        } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
            throw new IOException("could not read the todos of all projects: " + e.getMessage(), e);
        }
    }

    static List<Ref> refs(Path prpDir, String project, TodoNames names) throws IOException {
        if (!Files.isRegularFile(Workplan.file(prpDir))) return List.of();
        return Workplan.current(prpDir).values().stream().map(i -> new Ref(project, prpDir, i, names)).toList();
    }

    /** A project sent to must be in the index, or {@code sent} will not find the item there. */
    public static void remember(Path prpDir) throws IOException {
        var dir = prpDir.toAbsolutePath().normalize().getParent();
        if (ProjectScope.known().stream().noneMatch(p -> p.dir().toAbsolutePath().normalize().equals(dir)))
            GlobalIndex.learn(dir);
    }

    public static String nameOf(Path prpDir) {
        var project = prpDir.toAbsolutePath().normalize().getParent();
        var pj = littlejlib.proj.prp.ProjFile.read(project);
        return pj != null && pj.name() != null ? pj.name() : project.getFileName().toString();
    }

    /** {@code 5} or {@code #5} (this project), {@code billing#5}, {@code billing-2J#5}, or an item's uuid. */
    public static Ref find(Path prpDir, String typed) throws IOException {
        var t = typed.strip();
        var uuid = Base34.normalize(t);
        if (Base34.valid(uuid)) {
            for (var r : all(prpDir)) if (uuid.equals(r.item().uuid())) return r;
            for (var p : ProjectScope.nearby(ProjectScope.known()))
                for (var r : refs(p.dir().resolve("prp"), p.name(), TodoNames.load())) if (uuid.equals(r.item().uuid())) {
                    GlobalIndex.learn(p.dir());
                    return r;
                }
            throw new IllegalArgumentException("no todo with uuid " + uuid + " in the projects proj knows (list: " + GlobalIndex.ageText() + "). Name it as exporter#5, or read all folders again: proj prp find --rescan (may take minutes)");
        }
        var hash = Math.max(t.lastIndexOf('#'), t.lastIndexOf(':'));
        var dir = prpDir;
        if (hash > 0 && !ProjectScope.names(t.substring(0, hash), nameOf(prpDir)))
            dir = ProjectScope.ofTodo(t.substring(0, hash)).dir().resolve("prp");
        long id;
        try {
            id = Long.parseLong(t.substring(hash + 1));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("not an item: " + typed + " (5, billing#5 or a uuid)");
        }
        var item = Workplan.current(dir).get(id);
        if (item == null) throw new IllegalArgumentException("no todo " + id + " in " + nameOf(dir) + " (" + dir + "). The ids: proj prp plan list --all   (another project: exporter#5)");
        return new Ref(nameOf(dir), dir, item, TodoNames.load());
    }

    /** What a PRP sent: unfinished first, the longest untouched first; then the finished, newest first. */
    public static List<Ref> sent(List<Ref> all, String prpUuid) {
        Comparator<Ref> order = Comparator.comparing((Ref r) -> !live(r.item()));
        order = order.thenComparing((a, b) -> live(a.item())
                ? text(a.item().updated()).compareTo(text(b.item().updated()))
                : text(b.item().updated()).compareTo(text(a.item().updated())));
        return all.stream().filter(r -> prpUuid.equals(r.item().from())).sorted(order).toList();
    }

    public static List<Ref> children(List<Ref> all, String uuid) {
        return uuid == null ? List.of() : all.stream().filter(r -> uuid.equals(r.item().parent())).toList();
    }

    public static boolean live(Item i) {
        return Workplan.LIVE.contains(i.status());
    }

    static String text(String s) {
        return s == null ? "" : s;
    }

    /** One line: token, status, age since last touched, the doing PRP, title. */
    public static String line(Ref r, Map<String, String> prpLabels) {
        var i = r.item();
        return Views.pad(r.token(), 14) + " " + Views.pad(i.status(), 7) + " " + Views.pad(age(i.updated()), 4)
                + " " + Views.pad(label(prpLabels, i.prp()), 12) + " " + Budget.cut(i.title(), Views.TITLE_SHOWN);
    }

    public static String age(String iso) {
        try {
            var d = java.time.Duration.between(java.time.OffsetDateTime.parse(iso).toInstant(), java.time.Instant.now());
            return d.toDays() > 0 ? d.toDays() + "d" : d.toHours() > 0 ? d.toHours() + "h" : Math.max(0, d.toMinutes()) + "m";
        } catch (RuntimeException e) {
            return "-";
        }
    }

    /** PRP uuid to {@code billing 0007}, from the machine-wide PRP index and this project's own files. */
    public static Map<String, String> prpLabels(Path here) throws IOException {
        var out = new java.util.HashMap<String, String>();
        for (var l : GlobalIndex.read())
            if (l.uuid() != null) out.put(l.uuid(), (l.key() != null ? l.key() : Path.of(l.project()).getFileName()) + " " + l.number());
        if (here != null) {
            var name = nameOf(here);
            for (var e : PrpRefs.of(here).byUuid.entrySet()) out.put(e.getKey(), name + " " + e.getValue().getIndex());
        }
        return out;
    }

    public static String label(Map<String, String> labels, String uuid) {
        if (uuid == null) return "-";
        var l = labels.get(uuid);
        return l != null ? l : uuid.substring(0, Math.min(6, uuid.length())) + "..";
    }

    /**
     * The uuid of the PRP a session works on: the one it was launched on, else the one it last wrote to in
     * {@code here}'s timelines. Null when neither says.
     */
    public static String prpOfSession(String session, Path here) throws IOException {
        if (session == null) return null;
        var row = new PrpSessionStore().byId(session);
        if (row != null && row.prp() != null && Files.isRegularFile(row.prp())) {
            var u = PrpUuid.read(row.prp());
            if (u != null) return u;
        }
        if (here == null || !Files.isDirectory(here)) return null;
        Note latest = null;
        try (var files = Files.newDirectoryStream(here, "*.status.jsonl")) {
            for (var f : files)
                for (var n : Jsonl.read(f, Note.class))
                    if (session.equals(n.session()) && n.prp() != null && (latest == null || text(n.at()).compareTo(text(latest.at())) > 0))
                        latest = n;
        }
        return latest == null ? null : latest.prp();
    }
}
