package littlejlib.proj.cli;

import littlejlib.proj.SettingsManager;
import littlejlib.proj.prp.IconMigration;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * Every proj.json under the code bases whose {@code icon} is still the old string, and the object it
 * becomes. Only prints unless {@code --apply} is given.
 */
@Command(name = "migrate", mixinStandardHelpOptions = true,
        description = "Turn old string icons of proj.json files into icon objects. Dry run unless --apply")
public final class PrpIconsMigrateCmd implements Runnable {

    @Parameters(arity = "0..*", paramLabel = "<dir>",
            description = "Folders to search instead of the code bases of the settings")
    List<String> dirs = List.of();

    @Option(names = "--apply", description = "Rewrite the files. Without it nothing is written")
    boolean apply;

    @Override
    public void run() {
        var roots = dirs.isEmpty()
                ? new SettingsManager().loadSettings().getCodeRepoBases().stream()
                        .map(b -> Path.of(b.getPath())).toList()
                : dirs.stream().map(Path::of).toList();
        var files = IconMigration.find(roots);
        var steps = files.stream().map(IconMigration::plan).filter(java.util.Objects::nonNull).toList();
        for (var s : steps) {
            PrpCommands.OUT.println(s.json());
            PrpCommands.OUT.println("    " + quote(s.old()) + "  ->  "
                    + (s.spec() == null ? "(no place in the new form: the icon is dropped)" : s.spec()));
            if (apply) {
                try {
                    IconMigration.apply(s);
                } catch (IOException e) {
                    PrpCommands.ERR.println("    cannot write: " + e.getMessage());
                }
            }
        }
        PrpCommands.OUT.println(files.size() + " proj.json files, " + steps.size() + " with a string icon"
                + (apply ? ", rewritten" : ", dry run: nothing written, add --apply to rewrite"));
    }

    static String quote(String s) {
        return "\"" + s + "\"";
    }
}
