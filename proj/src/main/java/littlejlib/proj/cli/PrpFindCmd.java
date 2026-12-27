package littlejlib.proj.cli;

import littlejlib.proj.SettingsManager;
import littlejlib.proj.group.Groups;
import littlejlib.proj.track.Budget;
import littlejlib.proj.track.GlobalFind;
import littlejlib.proj.track.GlobalIndex;
import littlejlib.proj.track.GlobalLine;
import littlejlib.proj.track.Jsonl;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds a PRP on this machine by uuid, ticket (key-NN), number or words, across every group proj knows.
 * The cache ({@code prp-global.jsonl} in proj's folder) is rebuilt when older than --max-age, when asked,
 * or when the query is a uuid and its cached location no longer holds it (the PRP moved or was renamed).
 */
@Command(name = "find", header = {"Use this to find a PRP of any project on this machine.",
                    "It searches a stored list. A PRP made since the list was written is missing in it: --rescan writes the list new first (may take minutes).",
                    "",
                    "  proj prp find invoice export",
                    "  proj prp find invoice export --rescan         for a PRP made in the last days",
                    "  proj prp find billing-4",
                    ""})
public class PrpFindCmd implements Runnable {

    @Parameters(arity = "0..*", paramLabel = "<words>", description = "Words from its name or summary, billing-4, a number, a uuid or its first 6 symbols; was:14 for an old number")
    List<String> query;

    @Option(names = "--rescan", description = "Read all project folders again first")
    boolean rescan;

    @Option(names = "--max-age", paramLabel = "<minutes>", description = "Read the folders again only if the list is older than this")
    long maxAge = -1;

    @Option(names = "--root", paramLabel = "<folder>", description = "Read this folder too; may be repeated")
    List<Path> roots;

    @Option(names = "--depth", paramLabel = "<n>", description = "With --root: how many folder levels to look into (2 when left out)")
    int depth = 2;

    @Option(names = "--open", description = "Only PRPs that are not closed")
    boolean openOnly;

    @Option(names = "--limit", paramLabel = "<n>", description = "At most this many (30 when left out)")
    int limit = 30;

    @Option(names = "--json", description = "The hits as json lines")
    boolean json;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var q = query == null ? "" : String.join(" ", query).strip();
            var age = GlobalIndex.ageMinutes();
            var all = fresh(rescan || roots != null || age == Long.MAX_VALUE || (maxAge >= 0 && age > maxAge));
            var hits = q.isEmpty() ? List.<GlobalLine>of() : GlobalFind.find(all, q);
            // Only an id is looked up where it lives now. Opening every hit of a number or a word took minutes: many are on a network drive.
            if (hits.size() == 1 && GlobalFind.isUuid(q) && GlobalFind.gone(hits.getFirst()))
                hits = GlobalFind.find(all = fresh(true), q);
            if (openOnly) hits = hits.stream().filter(h -> !"closed".equals(h.state()) && !"cancelled".equals(h.state())).toList();
            if (q.isEmpty()) {
                PrpCommands.OUT.println(all.size() + " PRPs in " + GlobalIndex.file());
                return;
            }
            print(hits);
            if (GlobalIndex.ageMinutes() > 5) (hits.isEmpty() ? PrpCommands.OUT : PrpCommands.ERR).println("this list is " + since(GlobalIndex.ageMinutes())
                    + " old; PRPs made since then are missing. To include them: proj prp find " + q + " --rescan");
        });
    }

    static String since(long minutes) {
        return minutes < 120 ? minutes + " minutes" : minutes < 2880 ? minutes / 60 + " hours" : minutes / 1440 + " days";
    }

    List<GlobalLine> fresh(boolean rebuild) throws java.io.IOException {
        if (!rebuild) return GlobalIndex.read();
        PrpCommands.ERR.println("reading all project folders again; network drives can take minutes...");
        var extra = new ArrayList<GlobalIndex.Root>();
        if (roots != null) for (var r : roots) extra.add(new GlobalIndex.Root(r, depth));
        return GlobalIndex.rebuild(extra);
    }

    void print(List<GlobalLine> hits) {
        if (json) {
            hits.stream().limit(limit).forEach(h -> PrpCommands.OUT.println(Jsonl.GSON.toJson(h)));
            return;
        }
        if (hits.isEmpty()) {
            PrpCommands.OUT.println("no PRP matches");
            return;
        }
        for (var h : hits.stream().limit(limit).toList()) {
            var ticket = (h.key() == null ? "" : h.key() + "-") + h.number();
            PrpCommands.OUT.println(ticket + "  [" + h.state() + (h.progress() == null ? "" : ", " + h.progress()) + "]  "
                    + h.name() + "  " + (h.uuid() == null || h.uuid().isEmpty() ? "(no uuid)" : h.uuid()));
            PrpCommands.OUT.println("    " + h.file());
            if (h.summary() != null) PrpCommands.OUT.println("    " + Budget.cut(h.summary(), 160));
        }
        if (hits.size() > limit) PrpCommands.OUT.println("(" + (hits.size() - limit) + " more; --limit)");
    }
}
