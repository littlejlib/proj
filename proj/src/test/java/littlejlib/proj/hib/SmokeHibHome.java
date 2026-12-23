package littlejlib.proj.hib;

import module java.base;

import littlejlib.proj.Settings;
import littlejlib.proj.claude.ClaudeHomes;

/**
 * PRP 002E: a hibernated conversation is restored under the Claude folder it ran with, not the one its transcript is found in.
 * When a second folder's projects folder is a link into ~/.claude/projects, the transcript is found under ~/.claude for both.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.hib.SmokeHibHome" -Dexec.classpathScope=test
 */
public class SmokeHibHome {

    public static void main(String[] args) throws Exception {
        var root = Files.createTempDirectory("hibhome").toRealPath();
        var user = root.resolve("user");
        System.setProperty("user.home", user.toString());
        var standard = Files.createDirectories(user.resolve(".claude").resolve("projects"));
        var second = Files.createDirectories(root.resolve("second"));
        var transcript = Files.createDirectories(standard.resolve("C--work")).resolve("def-456.jsonl");
        Files.writeString(transcript, "{\"type\":\"user\",\"sessionId\":\"def-456\",\"cwd\":\"C:\\\\work\"}\n");
        var settings = new Settings();

        var plain = new HibRecord().sessionId("def-456").cwd("C:\\work");
        check(!Restorer.command(plain, settings).contains("CLAUDE_CONFIG_DIR"), "a record without a folder restores as plain claude");
        var lane = new HibRecord().sessionId("def-456").cwd("C:\\work").claudeHome(second.toString());
        var line = Restorer.command(lane, settings);
        check(line.contains("CLAUDE_CONFIG_DIR") && line.contains(second.toString()), "a record with a folder restores with it, although its transcript lies under ~/.claude: " + line);
        check(ClaudeHomes.forHome(user.resolve(".claude")) == null && ClaudeHomes.forHome(second).equals(second), "forHome: nothing to set for ~/.claude, the folder otherwise");
        System.out.println("ok");
        System.exit(0);
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("  pass  " + what);
    }
}
