package littlejlib.proj.cli;

import littlejlib.proj.prp.PrpState;
import littlejlib.proj.track.MetaFile;
import littlejlib.proj.track.Timeline;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

/**
 * How the help of {@code proj prp} looks: the two overview pages come from a text, every verb shows when to use
 * it and real calls first, then its options in the order they are declared. The words said in more than one
 * place are here, and every list of allowed values is read from the code that checks it.
 */
public final class PrpHelp {

    private PrpHelp() { }

    public static final String
            PRP = "The number of the PRP, for example 4",
            PRP_OR_LATEST = PRP + ". Left out: the PRP the latest session in this folder began with, else the newest open one. Better give it",
            ID = "The todo: 31, or as proj prints it, billing-4#31",
            DIR = "Another project: its folder, for example D:/work/exporter (not its name). Left out: the current folder",
            SESSION = "Id of the Claude Code session. Left out: this session",
            JSON = "Print json";

    static final Map<String, String> PAGES = Map.of("proj prp", "/prp-guide/prp-help.txt", "proj prp plan", "/prp-guide/plan-help.txt");

    static final int WIDTH = 150;

    static final String BODY = "page";

    /** Used in the descriptions as ${sys:proj.todo.statuses} and so on. */
    static void values() {
        Map.of("proj.todo.statuses", Workplan.STATUSES, "proj.todo.types", Workplan.TYPES, "proj.todo.tags", Workplan.TAGS,
                "proj.note.kinds", Timeline.KINDS, "proj.prp.relations", MetaFile.RELATIONS, "proj.prp.statuses", List.of(PrpState.keys()))
                .forEach((k, v) -> System.setProperty(k, String.join(", ", v)));
    }

    static void style(CommandLine root) {
        values();
        var prp = root.getSubcommands().get("prp");
        if (prp != null) each(prp);
    }

    static void each(CommandLine c) {
        var usage = c.getCommandSpec().usageMessage();
        usage.abbreviateSynopsis(true).sortOptions(false).width(WIDTH);
        var page = PAGES.get(c.getCommandSpec().qualifiedName(" "));
        if (page != null) {
            usage.sectionMap().put(BODY, h -> text(page));
            usage.sectionKeys(List.of(BODY));
        } else {
            var parent = c.getParent().getCommandSpec().qualifiedName(" ");
            usage.footer("", "More: " + parent + " --help shows the commands beside this one; proj prp guide says what to run in which situation.");
        }
        c.getSubcommands().values().stream().distinct().forEach(PrpHelp::each);
    }

    public static String text(String resource) {
        try (var in = PrpHelp.class.getResourceAsStream(resource)) {
            if (in == null) throw new IOException("missing from this build: " + resource);
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** `proj plan` and `proj note` typed without prp: the command that was meant, or null. */
    static String meant(CommandLine root, String[] args) {
        if (args.length == 0 || root.getSubcommands().containsKey(args[0])) return null;
        var prp = root.getSubcommands().get("prp");
        return prp != null && prp.getSubcommands().containsKey(args[0]) ? "proj prp " + args[0] : null;
    }
}
