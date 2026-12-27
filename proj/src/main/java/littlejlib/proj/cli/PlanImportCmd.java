package littlejlib.proj.cli;

import littlejlib.proj.track.Workplan;
import littlejlib.proj.track.WorkplanImport;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;

/** Brings an older work-plan jsonl ("0001" ids, rows changed in place) into an empty prp/workplan.jsonl. */
@Command(name = "import", header = {"Use this once, to bring an older list (a jsonl file) into a project that has no todos yet.",
                    "",
                    "  proj prp plan import old-plan.jsonl -p 4 --dry-run",
                    ""})
public class PlanImportCmd implements Runnable {

    @Parameters(index = "0", description = "The jsonl file to import (it is only read)")
    Path from;

    @Option(names = {"-p", "--prp"}, required = true, paramLabel = "<prp>", description = "The PRP for todos that name none, for example 4")
    String prp;

    @Option(names = "--dry-run", description = "Check and count, write nothing")
    boolean dryRun;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            var items = WorkplanImport.run(from, prpDir, TrackCli.target(prpDir, prp), dryRun);
            PrpCommands.OUT.println((dryRun ? "would import " : "imported ") + items.size() + " todos into "
                    + Workplan.file(prpDir));
        });
    }
}
