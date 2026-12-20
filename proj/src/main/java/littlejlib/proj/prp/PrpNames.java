package littlejlib.proj.prp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Short names for a new PRP (PRP 001R): the mechanical rule ({@link PrpShortName}), made unique in the folder, at once.
 * Creating a PRP never waits for an AI or the network; the user renames them in the file afterwards.
 */
public final class PrpNames {

    private PrpNames() { }

    static final long READ_MILLIS = 1000;

    public record Chosen(String shortName, String threeLetters, String by) { }

    public static Chosen choose(Path prpDir, String projectName, String prpName, Path except) {
        Set<String> takenShort = ConcurrentHashMap.newKeySet(), takenThree = ConcurrentHashMap.newKeySet();
        var reader = Thread.ofPlatform().daemon().start(() -> readTaken(prpDir, except, takenShort, takenThree));
        try {
            reader.join(READ_MILLIS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        var n = PrpShortName.derive(prpName, projectName, takenThree);
        return new Chosen(unique(n.shortName(), takenShort), n.threeLetters(), "rule");
    }

    /** The names already used in the folder. Not finishing in time (a network drive) only weakens the uniqueness check. */
    static void readTaken(Path prpDir, Path except, Set<String> takenShort, Set<String> takenThree) {
        try (var files = Files.list(prpDir)) {
            for (var f : (Iterable<Path>) files::iterator) {
                if (f.equals(except) || !PrpFiles.mainMatcher(f.getFileName().toString()).matches()) continue;
                var h = PrpHeader.of(f);
                if (h.shortName != null) takenShort.add(h.shortName);
                if (h.threeLetters != null) takenThree.add(h.threeLetters);
            }
        } catch (IOException | RuntimeException ignored) {
            // an unreadable folder only weakens the uniqueness check
        }
    }

    static String unique(String s, Set<String> taken) {
        if (!taken.contains(s)) return s;
        for (int i = 2; ; i++) if (!taken.contains(s + "-" + i)) return s + "-" + i;
    }
}
