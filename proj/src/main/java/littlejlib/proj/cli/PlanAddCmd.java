package littlejlib.proj.cli;

import littlejlib.proj.track.Item;
import littlejlib.proj.track.Session;
import littlejlib.proj.track.Todos;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.List;

@Command(name = "add", header = {"Use this when something is to be done, asked or tried and not right now: one command for each wish. Then name the id it prints in your answer to the user.",
                    "",
                    "  proj prp plan add \"Sort the invoices by date\" -p 4",
                    "  proj prp plan add \"Keep the old log format?\" -t discuss -p 4",
                    "  proj prp plan add \"Call the new parser\" -p 4 --after exporter#5",
                    "  proj prp plan add \"Cover the parser with tests\" -p 4 --parent 31",
                    ""})
public class PlanAddCmd implements Runnable {

    @Parameters(arity = "1..*", paramLabel = "<title>", description = "What is to be done, in one line of at most " + Workplan.MAX_TITLE + " characters")
    List<String> title;

    @Option(names = {"-p", "--prp"}, paramLabel = "<prp>", description = PrpHelp.PRP + ": the PRP it belongs to. Give it whenever there is one")
    String prp;

    @Option(names = {"-t", "--type"}, paramLabel = "<type>", defaultValue = "todo", description = "todo: work for an agent (when left out). discuss: a question for the user. confirm: the user should try it and say if it works")
    String type;

    @Option(names = "--detail", paramLabel = "<text>", description = "More about it: one to three sentences, at most " + Workplan.MAX_DETAIL + " characters")
    String detail;

    @Option(names = "--ref", paramLabel = "<ref>", description = "A file, commit or url with more about it; may be repeated")
    List<String> refs;

    @Option(names = "--after", paramLabel = "<ids>", description = "It must wait for these todos: 28,29 in this project, exporter#5 in another")
    List<String> after;

    @Option(names = "--blocks", paramLabel = "<ids>", description = "These todos must wait for this one: 28,29 in this project, exporter#5 in another (written into that plan)")
    List<String> blocks;

    @Option(names = "--related", paramLabel = "<prps>", description = "Other PRPs it touches: 4,5")
    List<String> related;

    @Option(names = "--owner", paramLabel = "<who>", description = "Who does it: user, agent, or a PRP")
    String owner;

    @Option(names = "--source", paramLabel = "<who, when>", description = "Who asked for it and when: \"user 2026-11-21 05:10 EET\"")
    String source;

    @Option(names = "--tag", paramLabel = "<tag>", description = "How important: ${sys:proj.todo.tags}. Left out: infra")
    String tag;

    @Option(names = "--uses", paramLabel = "<names>", description = "Things only one todo at a time may use, such as git:billing-core; account:free*2 allows two. Todos with the same name never run together")
    List<String> uses;

    @Option(names = "--parent", paramLabel = "<id>", description = "The todo this one comes out of: exporter#5, its uuid, or a number of the project you are in")
    String parent;

    @Option(names = "--from", paramLabel = "<prp>", description = "The PRP that sends it and stays accountable: 4, exporter-4 or a uuid. Left out: the PRP this session works on")
    String from;

    @Option(names = "--session", paramLabel = "<session>", description = PrpHelp.SESSION)
    String session;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            PrpCommands.requireNoProjectAbove(prpDir);
            var draft = new Item().session(Session.current(session));
            PlanCli.apply(draft, prpDir, type, null, String.join(" ", title), detail, prp, related, after, refs, owner, source, tag, uses);
            var here = PrpCommands.prpDir(null);
            draft.from(from != null ? PlanCli.sender(here, from) : Todos.prpOfSession(Session.current(session), here));
            var siblings = java.util.List.<Todos.Ref>of();
            if (parent != null) {
                var p = Todos.find(here, parent);
                Workplan.giveUuids(p.prpDir(), p.item().id());
                draft.parent(Workplan.current(p.prpDir()).get(p.item().id()).uuid());
                siblings = Todos.children(Todos.all(prpDir), draft.parent());
            }
            var added = Workplan.add(prpDir, draft);
            PlanCli.blocks(prpDir, added.id(), blocks, Session.current(session));
            if (!prpDir.toAbsolutePath().normalize().equals(here.toAbsolutePath().normalize())) {
                Todos.remember(here);
                Todos.remember(prpDir);
            }
            var labels = Todos.prpLabels(prpDir);
            var name = littlejlib.proj.track.TodoNames.load().of(Todos.nameOf(prpDir), prpDir, added);
            PrpCommands.OUT.println(name + "  " + added.type() + "  " + added.title());
            PrpCommands.ERR.println("added as " + name + ". Name this id in your answer to the user."
                    + ("todo".equals(added.type()) ? " When you begin with it: proj prp plan set " + added.id() + " -s doing" : ""));
            PrpCommands.OUT.println("uuid " + added.uuid() + (added.from() == null ? "" : "  from " + Todos.label(labels, added.from())));
            if (added.from() == null) PrpCommands.ERR.println("sender unknown (this session is on no PRP): nobody is accountable for it; give --from next time");
            if (!siblings.isEmpty()) {
                PrpCommands.OUT.println("the same parent already had these; drop this one if it repeats one:");
                siblings.forEach(s -> PrpCommands.OUT.println("  " + Todos.line(s, labels)));
            }
        });
    }
}
