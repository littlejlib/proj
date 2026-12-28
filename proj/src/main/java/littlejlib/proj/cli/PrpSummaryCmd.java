package littlejlib.proj.cli;

import littlejlib.proj.track.MetaFile;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.List;

/** The one-line summary of a PRP, kept in NN-prp.meta.json (never in the PRP file). */
@Command(name = "summary", header = {"Use this after making a PRP, or when it changed: one line that says what it is about. Lists and searches show it.",
                    "",
                    "  proj prp summary 4 \"Invoices can be exported as PDF\"",
                    "  proj prp summary 4                     prints it",
                    ""})
public class PrpSummaryCmd implements Runnable {

    @Parameters(index = "0", paramLabel = "<prp>", description = PrpHelp.PRP)
    String index;

    @Parameters(index = "1..*", arity = "0..*", paramLabel = "<text>", description = "The summary, at most " + MetaFile.MAX_SUMMARY + " characters. Left out: the present one is printed")
    List<String> text;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            var entry = PrpCommands.resolve(prpDir, index);
            if (text == null || text.isEmpty()) {
                var m = MetaFile.read(prpDir, entry.getIndex());
                PrpCommands.OUT.println(m == null || m.summary() == null ? "" : m.summary());
                return;
            }
            var m = MetaFile.update(prpDir, entry.getIndex(), TrackCli.uuid(entry),
                    x -> x.summary(String.join(" ", text).strip()));
            littlejlib.proj.track.GlobalIndex.touch(entry.getMainFile(), null);
            PrpCommands.OUT.println(entry.getIndex() + "  " + m.summary());
        });
    }
}
