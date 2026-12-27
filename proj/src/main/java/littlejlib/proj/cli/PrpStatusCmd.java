package littlejlib.proj.cli;

import littlejlib.proj.track.Budget;
import littlejlib.proj.track.Jsonl;
import littlejlib.proj.track.MetaFile;
import littlejlib.proj.track.PrpRefs;
import littlejlib.proj.track.Timeline;
import littlejlib.proj.track.Views;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/** Where a PRP stands: its state, summary, relations and its latest notes, within a budget. */
@Command(name = "status", aliases = "st", header = {"Use this for a short look at one PRP: its status and latest notes. To begin work on it use recall, which also shows what was said.",
                    "It does not show whether an agent is alive: proj prp recall 4 --list",
                    "",
                    "  proj prp status 4",
                    "  proj prp status 4 --all",
                    ""})
public class PrpStatusCmd implements Runnable {

    @Parameters(arity = "0..1", paramLabel = "<prp>", description = PrpHelp.PRP_OR_LATEST)
    String index;

    @Option(names = "--all", description = "Every note, not only the newest " + Views.LAST_NOTES)
    boolean all;

    @Option(names = "--budget", paramLabel = "<tokens>", description = "Stop at about this many tokens and say how much was left out")
    long budget;

    @Option(names = "--json", description = "The notes as json lines")
    boolean json;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            var entry = PrpCommands.resolve(prpDir, index);
            var notes = Timeline.read(prpDir, entry.getIndex());
            if (json) {
                notes.forEach(n -> PrpCommands.OUT.println(Jsonl.GSON.toJson(n)));
                return;
            }
            var b = new Budget(PrpCommands.OUT, budget);
            Views.timeline(b, entry, TrackCli.uuid(entry), MetaFile.read(prpDir, entry.getIndex()), notes, all, PrpRefs.of(prpDir));
            if (notes.isEmpty() && entry.getStatusFile() != null) b.line("(no timeline yet; the older notes are in " + entry.getStatusFile().getFileName() + ")");
            b.end();
        });
    }
}
