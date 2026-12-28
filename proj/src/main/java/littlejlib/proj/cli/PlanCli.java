package littlejlib.proj.cli;

import littlejlib.proj.track.Item;
import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** {@code proj prp plan}: the project's work items (prp/workplan.jsonl). */
@Command(name = "plan", mixinStandardHelpOptions = true,
        description = "The todo list of the project",
        subcommands = {PlanAddCmd.class, PlanSetCmd.class, PlanListCmd.class, PlanShowCmd.class, PlanCheckCmd.class, PlanImportCmd.class, PlanReportCmd.class,
                PlanSentCmd.class, PlanUuidsCmd.class})
public class PlanCli implements Runnable {

    @CommandLine.Spec
    CommandLine.Model.CommandSpec spec;

    @Override
    public void run() {
        spec.commandLine().usage(spec.commandLine().getOut());
    }

    /** "3,4" and "3 4" and repeated options all give [3, 4]. */
    static List<Long> ids(List<String> typed) {
        if (typed == null) return null;
        var out = new ArrayList<Long>();
        for (var t : typed) for (var part : t.split("[,\\s]+")) if (!part.isBlank()) out.add(Long.parseLong(part.strip()));
        return out.isEmpty() ? null : out;
    }

    /** Ids of this project as typed: 31, #31 or billing#31, as plan add prints it; several with commas. */
    static List<Long> ownIds(Path prpDir, List<String> typed) {
        var out = new ArrayList<Long>();
        for (var t : typed) for (var part : t.split("[,\\s]+")) {
            if (part.isBlank()) continue;
            var cut = part.lastIndexOf('#');
            var project = cut < 0 ? "" : part.substring(0, cut);
            if (!part.substring(cut + 1).matches("\\d{1,18}"))
                throw new IllegalArgumentException("not the id of a todo: " + part + ". An id looks like 31; proj prp plan list shows them");
            if (!project.isEmpty() && !namesHere(project, prpDir))
                throw new IllegalArgumentException(part + " is a todo of another project. Name its folder: proj prp plan set " + part.substring(cut + 1) + " ... --dir <folder of " + project + ">");
            out.add(Long.parseLong(part.substring(cut + 1)));
        }
        return out.isEmpty() ? null : out;
    }

    static boolean namesHere(String prefix, Path prpDir) {
        try {
            return littlejlib.proj.track.ProjectScope.names(prefix, projectName(prpDir));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static List<String> uuids(Path prpDir, List<String> typed) {
        if (typed == null) return null;
        var out = new ArrayList<String>();
        for (var t : typed) for (var part : t.split("[,\\s]+")) if (!part.isBlank()) out.add(TrackCli.target(prpDir, part));
        return out.isEmpty() ? null : out;
    }

    static String noTodo(long id, Path prpDir) {
        return "no todo " + id + " in " + projectName(prpDir) + " (" + prpDir + "). The ids: proj prp plan list --all   (another project: --dir <its folder>)";
    }

    /** The uuid of a PRP named as a uuid, a ticket ({@code billing-7}) or a number of {@code here}. */
    static String sender(Path here, String typed) throws java.io.IOException {
        var t = typed.strip();
        var n = littlejlib.proj.prp.Base34.normalize(t);
        if (littlejlib.proj.prp.Base34.valid(n)) return n;
        var dash = t.lastIndexOf('-');
        if (dash < 0) return TrackCli.target(here, t);
        var there = littlejlib.proj.track.ProjectScope.resolve(t.substring(0, dash)).dir().resolve("prp");
        return TrackCli.target(there, t.substring(dash + 1));
    }

    /** Names the unfinished items a PRP sent to others; {@code listed} are the ones already on screen. */
    static void sayOpenSent(Path prpDir, String uuid, java.util.Set<Long> listed) throws java.io.IOException {
        var me = prpDir.toAbsolutePath().normalize();
        var open = littlejlib.proj.track.Todos.sent(littlejlib.proj.track.Todos.all(prpDir), uuid).stream()
                .filter(r -> littlejlib.proj.track.Todos.live(r.item()))
                .filter(r -> !(r.prpDir().equals(me) && listed.contains(r.item().id()))).toList();
        if (open.isEmpty()) return;
        var labels = littlejlib.proj.track.Todos.prpLabels(prpDir);
        PrpCommands.OUT.println("sent by this PRP and still unfinished: " + open.size() + " (it stays accountable; proj prp plan sent)");
        open.forEach(r -> PrpCommands.OUT.println("  " + littlejlib.proj.track.Todos.line(r, labels)));
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    /** Refuses to start an item (doing) while live items hold up to capacity a resource it uses. */
    static void refuseHeld(Path prpDir, Item was, Item next) throws java.io.IOException {
        if (!"doing".equals(next.status()) || "doing".equals(was.status()) || next.uses() == null || next.uses().isEmpty()) return;
        var project = prpDir.getParent();
        var pj = littlejlib.proj.prp.ProjFile.read(project);
        var name = pj != null && pj.name() != null ? pj.name() : project.getFileName().toString();
        var projects = new java.util.LinkedHashMap<String, Path>();
        projects.put(name, project);
        for (var p : littlejlib.proj.track.ProjectScope.known())
            if (p.hasWorkplan() && !p.dir().equals(project)) projects.putIfAbsent(p.name(), p.dir());
        var held = littlejlib.proj.track.Claims.conflicts(name, next, projects);
        if (!held.isEmpty()) throw new IllegalArgumentException("todo " + littlejlib.proj.track.TodoNames.load().of(name, prpDir, next) + " not started: " + String.join("; ", held)
                + ". Do not work on it now: tell the user, or take another todo (proj prp plan list).");
    }

    /** The short name of the project owning {@code prpDir}. */
    static String projectName(Path prpDir) {
        var pj = littlejlib.proj.prp.ProjFile.read(prpDir.getParent());
        return pj != null && pj.name() != null ? pj.name() : prpDir.getParent().getFileName().toString();
    }

    /**
     * {@code billing#5} or {@code billing:5} in another project: a checked link (that item exists); null for a plain id
     * or for this project's own name.
     */
    static littlejlib.proj.track.Link link(Path prpDir, String typed) {
        var ref = littlejlib.proj.report.ReportQuery.itemRef(typed);
        if (ref == null || namesHere(ref[0], prpDir)) return null;
        try {
            var p = littlejlib.proj.track.ProjectScope.ofTodo(ref[0]);
            if (p.dir().toAbsolutePath().normalize().equals(prpDir.getParent().toAbsolutePath().normalize())) return null;
            var id = Long.parseLong(ref[1]);
            if (!littlejlib.proj.track.Workplan.current(p.dir().resolve("prp")).containsKey(id))
                throw new IllegalArgumentException("no todo " + id + " in " + p.name() + ". Its todos: proj prp plan list --dir " + p.dir());
            return new littlejlib.proj.track.Link().project(p.name()).uuid(p.uuid()).id(id);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** {@code --blocks billing#5}: that item now waits for this one; written into ITS project's plan, under its lock. */
    static void blocks(Path prpDir, long thisId, List<String> typed, String session) throws java.io.IOException {
        if (typed == null) return;
        var pj = littlejlib.proj.prp.ProjFile.read(prpDir.getParent());
        var me = new littlejlib.proj.track.Link().project(projectName(prpDir)).uuid(pj == null ? null : pj.uuid()).id(thisId);
        for (var t : typed) for (var part : t.split("[,\\s]+")) {
            if (part.isBlank()) continue;
            var target = link(prpDir, part.strip());
            if (target == null) {
                var id = Long.parseLong(part.strip().replaceAll("^.*[#:]", ""));
                littlejlib.proj.track.Workplan.set(prpDir, id, i -> {
                    var d = i.deps() == null ? new ArrayList<Long>() : new ArrayList<>(i.deps());
                    if (!d.contains(thisId)) d.add(thisId);
                    i.deps(d);
                }, session);
                continue;
            }
            var other = littlejlib.proj.track.ProjectScope.resolve(target.uuid() != null ? target.uuid() : target.project()).dir().resolve("prp");
            littlejlib.proj.track.Workplan.set(other, target.id(), i -> {
                var x = i.xdeps() == null ? new ArrayList<littlejlib.proj.track.Link>() : new ArrayList<>(i.xdeps());
                if (x.stream().noneMatch(l -> l.key().equalsIgnoreCase(me.key()))) x.add(me);
                i.xdeps(x);
            }, session);
        }
    }

    /** Applies whichever fields were given; null means "leave as it is". */
    static void apply(Item i, Path prpDir, String type, String status, String title, String detail, String prp,
                      List<String> related, List<String> after, List<String> refs, String owner, String source, String tag, List<String> uses) {
        if (uses != null) {
            var u = new ArrayList<String>();
            for (var t : uses) for (var part : t.split("[,\\s]+")) if (!part.isBlank()) u.add(part.strip());
            i.uses(u.isEmpty() ? null : u);
        }
        if (tag != null) i.tag(tag.isBlank() ? null : tag.strip().toLowerCase());
        if (type != null) i.type(type.strip().toLowerCase());
        if (status != null) i.status(status.strip().toLowerCase());
        if (title != null) i.title(title.strip());
        if (detail != null) i.detail(blankToNull(detail));
        if (prp != null) i.prp(prp.isBlank() ? null : TrackCli.target(prpDir, prp));
        if (related != null) i.related(uuids(prpDir, related));
        if (after != null) {
            var local = new ArrayList<Long>();
            var cross = new ArrayList<littlejlib.proj.track.Link>();
            for (var t : after) for (var part : t.split("[,\\s]+")) {
                if (part.isBlank()) continue;
                var link = link(prpDir, part.strip());
                if (link == null) local.add(Long.parseLong(part.strip().replaceAll("^.*[#:]", "")));
                else cross.add(link);
            }
            i.deps(local.isEmpty() ? null : local);
            i.xdeps(cross.isEmpty() ? null : cross);
        }
        if (refs != null) i.refs(refs.isEmpty() ? null : refs);
        if (owner != null) i.owner(blankToNull(owner));
        if (source != null) i.source(blankToNull(source));
    }
}
