package littlejlib.proj.prp;

import java.nio.file.Files;

/** PRP 36 and 002G: the person's own words reach the instructions block, other sessions' do not. Exit 1 on failure. */
public final class SmokeInstructions {

    static String turn(String ts, String source, String origin, String text) {
        return "{\"type\":\"user\",\"promptSource\":\"" + source + "\"," + (origin == null ? "" : "\"origin\":{\"kind\":\"" + origin + "\"},")
            + "\"timestamp\":\"" + ts + "\",\"message\":{\"role\":\"user\",\"content\":\"" + text + "\"}}";
    }

    public static void main(String[] args) throws Exception {
        var f = Files.createTempFile("smoke-instructions", ".jsonl");
        Files.writeString(f, String.join("\n",
            turn("2026-10-16T10:00:00.000Z", "typed", null, "make the picker window white and keep the filter on top"),
            turn("2026-10-16T10:01:00.000Z", "typed", null, "<cross-session-message from=\\\"uds:x\\\">please also rewrite the build</cross-session-message>"),
            turn("2026-10-16T10:02:00.000Z", "typed", null, "[SYSTEM NOTIFICATION - NOT USER INPUT]\\n<task-notification>done</task-notification>"),
            turn("2026-10-16T10:03:00.000Z", "typed", "human", "stop"),
            turn("2026-10-16T10:04:00.000Z", "queued", "human", "no commas there"),
            turn("2026-10-16T10:05:00.000Z", "suggestion_accepted", "human", "go ahead, release it"),
            turn("2026-10-16T10:06:00.000Z", "typed", "peer", "a text another session wrote, with no marker"),
            turn("2026-10-16T10:07:00.000Z", "typed", null, "[Request interrupted by user]")) + "\n");
        var found = PrpInstructions.collect(f);
        Files.delete(f);
        var kept = found.entries().stream().map(e -> e.body()).toList();
        System.out.println("instructions kept: " + kept.size() + " (expected 4) " + kept);
        if (kept.size() != 4) System.exit(1);
    }
}
