package littlejlib.proj.cli;

import littlejlib.proj.prp.PrpUuid;
import littlejlib.proj.track.Item;
import littlejlib.proj.track.Todos;
import littlejlib.proj.track.Workplan;
import picocli.CommandLine;

import java.nio.file.Files;
import java.util.Comparator;

/**
 * {@code proj prp plan set} with several ids, --from and --parent, on temp projects with a temp user.home.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.cli.SmokePlanSet" -Dexec.classpathScope=test
 */
public class SmokePlanSet {

    public static void main(String[] args) throws Exception {
        var work = Files.createTempDirectory("planset");
        System.setProperty("user.home", work.resolve("home").toString());
        try {
            var code = work.resolve("code");
            var settings = Files.createDirectories(work.resolve("home/littlejlib/proj")).resolve("Settings.toml");
            Files.writeString(settings, "codebase.primary = ['" + code + "']\ncodebase.mirror = ['" + work.resolve("m")
                    + "']\ncodebase.auxiliary = ['" + work.resolve("a") + "']\n");
            var billing = Files.createDirectories(code.resolve("billing/prp"));
            var ledger = Files.createDirectories(code.resolve("ledger/prp"));
            Files.writeString(billing.getParent().resolve("pom.xml"), "<project></project>\n");
            Files.writeString(ledger.getParent().resolve("pom.xml"), "<project></project>\n");
            var file = billing.resolve("000100-export.md");
            Files.writeString(file, "---\nprp_number: 1\nprp_name: export\n---\n");
            Files.writeString(ledger.resolve("000100-books.md"), "---\nprp_number: 1\nprp_name: books\n---\n");
            var sender = PrpUuid.ensure(file, false).uuid();
            var top = Workplan.add(billing, new Item().type("todo").title("the exporter"));
            var one = Workplan.add(ledger, new Item().type("todo").title("first"));
            var two = Workplan.add(ledger, new Item().type("todo").title("second"));

            check(run(ledger.getParent().toString(), "1,2", "--from", sender, "--parent", top.uuid()) == 0, "set succeeds");
            var now = Workplan.current(ledger);
            for (var was : new Item[]{one, two}) {
                var i = now.get(was.id());
                check(sender.equals(i.from()) && top.uuid().equals(i.parent()), "from and parent set on " + i.id());
                check(was.updated().equals(i.updated()) && was.uuid().equals(i.uuid()), "a backfill keeps updated and uuid");
            }
            check(Todos.sent(Todos.all(billing), sender).size() == 2, "sent finds both");
            check(run(ledger.getParent().toString(), "1", "2", "--from", "") == 0
                    && Todos.sent(Todos.all(billing), sender).isEmpty(), "an empty --from clears it; ids also as two words");
            check(run(ledger.getParent().toString(), "2", "-s", "done", "--from", sender) == 0
                    && "done".equals(Workplan.current(ledger).get(2L).status())
                    && sender.equals(Workplan.current(ledger).get(2L).from()), "--from together with another change");
            System.out.println("ok");
        } finally {
            try (var all = Files.walk(work)) {
                all.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        }
        System.exit(0);
    }

    static int run(String dir, String... args) {
        var all = new java.util.ArrayList<>(java.util.List.of(args));
        all.add("-d");
        all.add(dir);
        return new CommandLine(new PlanSetCmd()).execute(all.toArray(String[]::new));
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
