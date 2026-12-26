package littlejlib.proj.cli;

import littlejlib.proj.track.Todos;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.nio.file.Path;
import java.util.LinkedHashSet;

@Command(name = "uuids", header = {"Upkeep: give a uuid to every todo written before todos had one. Run once after an update of proj.",
                    "",
                    "  proj prp plan uuids --everywhere",
                    ""})
public class PlanUuidsCmd implements Runnable {

    @Option(names = "--everywhere", description = "Every project proj knows, not only this one")
    boolean everywhere;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var dirs = new LinkedHashSet<Path>();
            var here = PrpCommands.prpDir(dir);
            if (everywhere) Todos.all(here).forEach(r -> dirs.add(r.prpDir()));
            else dirs.add(here);
            for (var d : dirs) {
                var n = Workplan.giveUuids(d, null);
                if (n > 0) PrpCommands.OUT.println(Todos.nameOf(d) + ": " + n);
            }
        });
    }
}
