package littlejlib.proj.cli;

import littlejlib.proj.track.MetaFile;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/**
 * How a PRP relates to another, stored by the other PRP's uuid in NN-prp.meta.json so it survives
 * renames and moves. The inverse ("superseded-by" seen from 48) is derived by the index, not written twice.
 */
@Command(name = "relate", header = {"Use this when one PRP belongs to another: it came out of it, replaces it, or must wait for it.",
                    "",
                    "  proj prp relate 9 supersedes 4         PRP 9 replaces PRP 4", "  proj prp relate 9 parent 4             PRP 4 is the parent of 9",
                    "  proj prp relate 9 depends-on 4",
                    ""})
public class PrpRelateCmd implements Runnable {

    @Parameters(index = "0", paramLabel = "<prp>", description = PrpHelp.PRP)
    String index;

    @Parameters(index = "1", paramLabel = "<relation>", description = "What the other PRP is to the first. One of: ${sys:proj.prp.relations}")
    String kind;

    @Parameters(index = "2", paramLabel = "<other prp>", description = "The other PRP: its number, or for another project its uuid (proj prp find shows it)")
    String target;

    @Option(names = "--note", paramLabel = "<text>", description = "A few words about it")
    String note;

    @Option(names = "--remove", description = "Take the relation away")
    boolean remove;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            var entry = PrpCommands.resolve(prpDir, index);
            var self = TrackCli.uuid(entry);
            var other = TrackCli.target(prpDir, target);
            if (other.equals(self)) throw new IllegalArgumentException("a PRP cannot relate to itself");
            var k = kind.strip().toLowerCase();
            MetaFile.update(prpDir, entry.getIndex(), self, m -> MetaFile.relate(m, other, remove ? null : k, note));
            PrpCommands.OUT.println(entry.getIndex() + (remove ? "  no longer related to " : "  " + k + " ") + other);
        });
    }
}
