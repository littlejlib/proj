package littlejlib.proj.cli;

import littlejlib.proj.track.Budget;
import littlejlib.proj.track.Now;
import littlejlib.proj.track.PrpRefs;
import littlejlib.proj.track.Session;
import littlejlib.proj.track.Todos;
import littlejlib.proj.track.Views;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(name = "show", header = {"Use this to read everything about one todo: also who sent it, the todo it came out of and those that came out of it.",
                    "",
                    "  proj prp plan show 31",
                    "  proj prp plan show 31 --history",
                    "  proj prp plan show exporter#5",
                    ""})
public class PlanShowCmd implements Runnable {

    @Parameters(index = "0", paramLabel = "<id>", description = PrpHelp.ID + ", or exporter#5 of another project, or its uuid")
    String id;

    @Option(names = "--history", description = "Also every earlier state, oldest first")
    boolean history;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var ref = Todos.find(PrpCommands.prpDir(dir), id);
            var item = ref.item();
            var b = new Budget(PrpCommands.OUT, 0);
            Views.item(b, ref.project(), Workplan.current(ref.prpDir()), item, PrpRefs.of(ref.prpDir()));
            var all = Todos.all(ref.prpDir());
            var labels = Todos.prpLabels(ref.prpDir());
            b.line("token:   " + ref.token() + (item.uuid() == null ? "" : "   uuid " + item.uuid()));
            if (item.from() != null) b.line("from:    " + Todos.label(labels, item.from()) + "  (" + item.from() + ")");
            if (item.parent() != null) b.line("parent:  " + all.stream().filter(r -> item.parent().equals(r.item().uuid()))
                    .map(r -> Todos.line(r, labels)).findFirst().orElse(item.parent()));
            for (var c : Todos.children(all, item.uuid())) b.line("child:   " + Todos.line(c, labels));
            if (history) for (var h : Workplan.history(ref.prpDir(), item.id()))
                b.line("  " + Now.shown(h.updated()) + "  " + h.type() + "  " + h.status() + "  " + h.title()
                        + "  (" + Session.shortId(h.session()) + ")");
        });
    }
}
