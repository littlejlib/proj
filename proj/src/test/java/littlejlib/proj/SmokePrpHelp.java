package littlejlib.proj;

import littlejlib.proj.claude.ClaudeSetup;
import littlejlib.proj.cli.CliWiring;
import littlejlib.proj.cli.PrpHelp;
import littlejlib.proj.prp.PrpGuide;
import littlejlib.proj.prp.PrpState;
import littlejlib.proj.track.MetaFile;
import littlejlib.proj.track.Timeline;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The PRP texts an AI reads: every command is on its overview page, every list of values is complete, every
 * example is a command that exists with options that exist and stands on one line, the guide is not too long.
 * With a folder as argument it also writes every text there, one file each.
 */
public class SmokePrpHelp {

    static final int GUIDE_LIMIT = 9000;

    static final List<String> failures = new ArrayList<>();

    public static void main(String[] a) throws Exception {
        var root = CliWiring.wire(new CommandLine(new Main()), SmokeHelp.sink(), SmokeHelp.sink());
        var prp = root.getSubcommands().get("prp");
        var plan = prp.getSubcommands().get("plan");
        var out = a.length == 0 ? null : Files.createDirectories(Path.of(a[0]));

        var prpPage = page(out, "_prp", prp);
        var planPage = page(out, "prp-plan", plan);
        verbs(prp, prpPage);
        verbs(plan, planPage);
        for (var c : prp.getSubcommands().values().stream().distinct().toList()) if (c != plan) verb(out, "prp-" + c.getCommandName(), c);
        for (var c : plan.getSubcommands().values().stream().distinct().toList()) verb(out, "plan-" + c.getCommandName(), c);

        for (var v : List.of(Workplan.STATUSES, Workplan.TAGS, Workplan.TYPES)) for (var w : v) check(planPage.contains(w), "proj prp plan --help does not name " + w);
        for (var w : MetaFile.RELATIONS) check(prpPage.contains(w), "proj prp --help does not name " + w);
        for (var w : PrpState.keys().split(", ")) check(prpPage.contains(w), "proj prp --help does not name " + w);
        values(plan, "set", Workplan.STATUSES);
        values(plan, "set", Workplan.TAGS);
        values(plan, "add", Workplan.TYPES);
        values(prp, "note", Timeline.KINDS);
        values(prp, "relate", MetaFile.RELATIONS);
        values(prp, "set-status", List.of(PrpState.keys().split(", ")));

        var guide = PrpGuide.bundled();
        examples("guide", guide, prp);
        var top = PrpHelp.text("/prp-guide/proj-help.txt");
        examples("proj --help", top, prp);
        for (var c : root.getSubcommands().values()) if (!c.getCommandName().matches("help|shell|aot|store"))
            check(top.matches("(?s).*\\b" + c.getCommandName() + "\\b.*"), c.getCommandName() + " is missing in proj --help");
        examples("proj.md", ClaudeSetup.text(), prp);
        check(guide.length() <= GUIDE_LIMIT, "the guide has " + guide.length() + " characters, the limit is " + GUIDE_LIMIT);
        var bad = SmokeHelp.main(List.of("plan", "add", "x"));
        check(bad.code() != 0 && bad.err().contains("proj prp plan"), "`proj plan` names proj prp plan: " + bad.err());
        if (out != null) {
            write(out, "_guide", guide);
            write(out, "_top", top);
            write(out, "_badverb", SmokeHelp.main(List.of("VERB")).err().contains("mean") ? bad.err().replace("'plan', 'add', 'x'", "'VERB'").replace("prp plan", "prp VERB") : bad.err());
        }
        failures.forEach(f -> System.out.println("FAIL " + f));
        System.out.println("guide " + guide.length() + " characters, " + failures.size() + " failed");
        System.exit(failures.isEmpty() ? 0 : 1);
    }

    static String page(Path out, String name, CommandLine c) throws Exception {
        var text = c.getUsageMessage();
        check(text.contains("Usage: proj prp"), name + " has a usage line");
        examples(name, text, c.getCommandName().equals("prp") ? c : c.getParent());
        write(out, name, text);
        return text;
    }

    static void verbs(CommandLine c, String page) {
        var listed = List.of(page.substring(page.indexOf("All commands")).split("\\s+"));
        for (var s : c.getSubcommands().values()) check(listed.contains(s.getCommandName()), s.getCommandName() + " is missing on the page of " + c.getCommandName());
    }

    static void verb(Path out, String name, CommandLine c) throws Exception {
        var text = c.getUsageMessage();
        check(text.lines().findFirst().orElse("").matches("(Use this|Upkeep|Called by).*"), name + " begins with when to use it");
        check(!text.contains("${"), name + " has an unfilled variable");
        var prp = c.getParent();
        while (!prp.getCommandName().equals("prp")) prp = prp.getParent();
        examples(name, text, prp);
        write(out, name, text);
    }

    static void values(CommandLine parent, String verb, List<String> values) {
        var text = parent.getSubcommands().get(verb).getUsageMessage();
        for (var v : values) check(text.contains(v), verb + " --help does not name " + v);
    }

    /** Each `proj prp ...` in a text: the command exists, and so does every option in it. */
    static void examples(String where, String text, CommandLine prp) {
        var m = java.util.regex.Pattern.compile("proj prp ([a-z][a-z-]*)(.*)").matcher(text.replaceAll("[ ]{4,}", "\n"));
        while (m.find()) {
            var rest = m.group(2).split("`|: ", 2)[0];
            var c = prp.getSubcommands().get(m.group(1));
            if (c == null) { check(false, where + ": no command proj prp " + m.group(1)); continue; }
            var words = rest.strip().split("\\s+");
            if (c.getSubcommands().containsKey(words[0])) c = c.getSubcommands().get(words[0]);
            for (var w : words) if (w.matches("-{1,2}[a-z][a-z0-9-]*[.,)]?") && !w.startsWith("--jq")) {
                var option = w.replaceAll("[.,)]$", "");
                check(c.getCommandSpec().findOption(option) != null, where + ": " + c.getCommandName() + " has no option " + option + " in: " + m.group());
            }
        }
    }

    static void write(Path out, String name, String text) throws Exception {
        if (out != null) Files.writeString(out.resolve(name + ".txt"), text);
    }

    static void check(boolean ok, String what) {
        if (!ok) failures.add(what);
    }
}
