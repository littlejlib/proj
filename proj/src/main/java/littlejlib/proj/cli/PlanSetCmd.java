package littlejlib.proj.cli;

import littlejlib.proj.track.Item;
import littlejlib.proj.track.Session;
import littlejlib.proj.track.TodoNames;
import littlejlib.proj.track.Todos;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.List;
import java.util.function.Consumer;

/** Changes an item by appending its new whole state; the old line stays as history. */
@Command(name = "set", header = {"Use this when you begin a todo, finish it or stop, and to change anything about it.",
                    "",
                    "  proj prp plan set 31 -s doing        before you begin",
                    "  proj prp plan set 31 -s done         when it is finished",
                    "  proj prp plan set 31 --after 28,exporter#5",
                    "  proj prp plan set 31,32,35 --from 4        PRP 4 sent these and stays accountable",
                    ""})
public class PlanSetCmd implements Runnable {

    @Parameters(arity = "1..*", paramLabel = "<id>", description = PrpHelp.ID + "; several as 31,32 get the same change")
    List<String> typed;

    @Option(names = "--from", paramLabel = "<prp>", description = "The PRP that sent it and stays accountable: 4, exporter-4 or a uuid; \"\" for none")
    String from;

    @Option(names = "--parent", paramLabel = "<id>", description = "The todo it came out of: exporter#5, its uuid, or a number of the project you are in; \"\" for none")
    String parent;

    @Option(names = {"-s", "--status"}, paramLabel = "<status>", description = {"One of: ${sys:proj.todo.statuses}",
            "doing = you work on it now; open = nobody does; hold = put aside; blocked = something outside is missing; dropped = will not be done"})
    String status;

    @Option(names = {"-t", "--type"}, paramLabel = "<type>", description = "todo: work for an agent. discuss: a question for the user. confirm: the user should try it")
    String type;

    @Option(names = "--title", paramLabel = "<title>", description = "New title")
    String title;

    @Option(names = {"-p", "--prp"}, paramLabel = "<prp>", description = "The PRP it now belongs to, for example 4; \"\" for none")
    String prp;

    @Option(names = "--related", paramLabel = "<prps>", description = "Other PRPs it touches: 4,5. Replaces the earlier ones")
    List<String> related;

    @Option(names = "--after", paramLabel = "<ids>", description = "It must wait for these todos: 28,29 in this project, exporter#5 in another. Replaces the earlier ones")
    List<String> after;

    @Option(names = "--blocks", paramLabel = "<ids>", description = "These todos must also wait for this one: 28,29 or exporter#5")
    List<String> blocks;

    @Option(names = "--detail", paramLabel = "<text>", description = "More about it, one to three sentences. Replaces the earlier text; \"\" removes it")
    String detail;

    @Option(names = "--ref", paramLabel = "<ref>", description = "A file, commit or url; may be repeated. Replaces the earlier ones")
    List<String> refs;

    @Option(names = "--owner", paramLabel = "<who>", description = "Who does it: user, agent, or a PRP")
    String owner;

    @Option(names = "--source", paramLabel = "<who, when>", description = "Who asked for it and when")
    String source;

    @Option(names = "--tag", paramLabel = "<tag>", description = "How important: ${sys:proj.todo.tags}; \"\" removes it")
    String tag;

    @Option(names = "--uses", paramLabel = "<names>", description = "Things only one todo at a time may use, such as git:billing-core. Replaces the earlier ones; \"\" removes them")
    List<String> uses;

    @Option(names = "--force", description = "Begin although another session holds something it uses. Only when the user said so")
    boolean force;

    @Option(names = "--session", paramLabel = "<session>", description = PrpHelp.SESSION)
    String session;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            var ids = PlanCli.ownIds(prpDir, typed);
            if (ids == null) throw new IllegalArgumentException("which todo? proj prp plan set 31 ...");
            if (ids.size() > 1 && title != null) throw new IllegalArgumentException("one title for several todos: give --title with one id");
            var known = Workplan.current(prpDir);
            for (var id : ids) if (!known.containsKey(id)) throw new IllegalArgumentException(PlanCli.noTodo(id, prpDir));
            var link = link(prpDir);
            var onlyLink = link != null && java.util.stream.Stream.of(status, type, title, prp, related, after, blocks, detail, refs, owner, source, tag, uses)
                    .allMatch(java.util.Objects::isNull);
            for (var id : ids) {
                Item next;
                if (onlyLink) next = Workplan.amend(prpDir, id, link);
                else {
                    next = Workplan.set(prpDir, id, i -> {
                        PlanCli.apply(i, prpDir, type, status, title, detail, prp, related, after, refs, owner, source, tag, uses);
                        if (link != null) link.accept(i);
                    }, Session.current(session), force ? null : PlanCli::refuseHeld);
                    PlanCli.blocks(prpDir, id, blocks, Session.current(session));
                }
                PrpCommands.OUT.println(TodoNames.load().of(Todos.nameOf(prpDir), prpDir, next) + "  " + next.type() + "  " + next.status() + "  " + next.title());
                if ("doing".equals(next.status()) && status != null) PrpCommands.ERR.println("when it is finished: proj prp plan set " + id + " -s done   (stopped halfway: -s open)");
            }
        });
    }

    /** What --from and --parent change, resolved once for all ids; null when neither is given. */
    private Consumer<Item> link(java.nio.file.Path prpDir) throws java.io.IOException {
        if (from == null && parent == null) return null;
        var here = PrpCommands.prpDir(null);
        var sender = from == null || from.isBlank() ? null : PlanCli.sender(here, from);
        String above = null;
        if (parent != null && !parent.isBlank()) {
            var found = Todos.find(here, parent);
            Workplan.giveUuids(found.prpDir(), found.item().id());
            above = Workplan.current(found.prpDir()).get(found.item().id()).uuid();
        }
        if (sender != null || above != null) Todos.remember(prpDir);
        var parentUuid = above;
        return i -> {
            if (from != null) i.from(sender);
            if (parent != null) {
                if (parentUuid != null && parentUuid.equals(i.uuid())) throw new IllegalArgumentException("todo " + i.id() + " cannot be its own parent");
                i.parent(parentUuid);
            }
        };
    }
}
