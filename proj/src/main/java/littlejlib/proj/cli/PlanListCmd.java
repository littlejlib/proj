package littlejlib.proj.cli;

import littlejlib.proj.track.Budget;
import littlejlib.proj.track.Jsonl;
import littlejlib.proj.track.PrpRefs;
import littlejlib.proj.track.Views;
import littlejlib.proj.track.Waiting;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.Set;

/** The items as they stand now, waiting-for-the-user first. Done and dropped are hidden unless asked for. */
@Command(name = "list", aliases = "ls", header = {"Use this to see what is still open in this project, or what waits for the user anywhere.",
                    "",
                    "  proj prp plan list                              open todos of this project",
                    "  proj prp plan list -p 4                         only those of PRP 4",
                    "  proj prp plan list --everywhere --for-me        questions for the user in all projects",
                    ""})
public class PlanListCmd implements Runnable {

    @Option(names = {"-t", "--type"}, paramLabel = "<type>", description = "Only this type: ${sys:proj.todo.types}")
    String type;

    @Option(names = {"-s", "--status"}, paramLabel = "<status>", description = "Only this status: ${sys:proj.todo.statuses}. Left out: all but done and dropped")
    String status;

    @Option(names = {"-p", "--prp"}, paramLabel = "<prp>", description = "Only todos of this PRP, for example 4")
    String prp;

    @Option(names = "--all", description = "Also those that are done or dropped")
    boolean all;

    @Option(names = "--budget", paramLabel = "<tokens>", description = "Stop at about this many tokens and say how many todos were left out")
    long budget;

    @Option(names = "--json", description = "One json line for each todo")
    boolean json;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Option(names = "--everywhere", description = "Of all projects, those that wait for the user first")
    boolean everywhere;

    @Option(names = "--for-me", description = "With --everywhere: only what waits for the user (type discuss or confirm)")
    boolean forMe;

    static final Set<String> LIVE = littlejlib.proj.track.Workplan.LIVE;

    @Override
    public void run() {
        TrackCli.run(() -> {
            if (everywhere) {
                var projects = Waiting.projects(PrpCommands.prpDir(dir).getParent());
                var b = new Budget(PrpCommands.OUT, budget);
                var lines = Waiting.everywhere(projects, forMe);
                b.line(lines.size() + " open todos in " + projects.size() + " projects");
                lines.forEach(b::line);
                b.end();
                return;
            }
            var prpDir = PrpCommands.prpDir(dir);
            var items = Workplan.current(prpDir);
            var owner = prp == null ? null : TrackCli.target(prpDir, prp);
            var shown = items.values().stream()
                    .filter(i -> type == null || type.equalsIgnoreCase(i.type()))
                    .filter(i -> status != null ? status.equalsIgnoreCase(i.status()) : all || LIVE.contains(i.status()))
                    .filter(i -> owner == null || owner.equals(i.prp()) || (i.related() != null && i.related().contains(owner)))
                    .toList();
            if (json) {
                shown.forEach(i -> PrpCommands.OUT.println(Jsonl.GSON.toJson(i)));
                return;
            }
            var b = new Budget(PrpCommands.OUT, budget);
            Views.items(b, PlanCli.projectName(prpDir), items, shown, PrpRefs.of(prpDir));
            b.end();
        });
    }
}
