package littlejlib.proj.cli;

import littlejlib.proj.track.Session;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.List;

/** Changes an item by appending its new whole state; the old line stays as history. */
@Command(name = "set", header = {"Use this when you begin a todo, finish it or stop, and to change anything about it.",
                    "",
                    "  proj prp plan set 31 -s doing        before you begin",
                    "  proj prp plan set 31 -s done         when it is finished",
                    "  proj prp plan set 31 --after 28,exporter#5",
                    ""})
public class PlanSetCmd implements Runnable {

    @Parameters(index = "0", paramLabel = "<id>", description = PrpHelp.ID)
    long id;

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
            var next = Workplan.set(prpDir, id, i -> PlanCli.apply(i, prpDir, type, status, title, detail, prp,
                    related, after, refs, owner, source, tag, uses), Session.current(session), force ? null : PlanCli::refuseHeld);
            PlanCli.blocks(prpDir, id, blocks, Session.current(session));
            PrpCommands.OUT.println(next.id() + "  " + next.type() + "  " + next.status() + "  " + next.title());
            if ("doing".equals(next.status()) && status != null) PrpCommands.ERR.println("when it is finished: proj prp plan set " + id + " -s done   (stopped halfway: -s open)");
        });
    }
}
