package littlejlib.proj.nativeimage;

import module java.base;
import littlejlib.proj.Main;
import org.graalvm.nativeimage.IsolateThread;
import org.graalvm.nativeimage.c.function.CEntryPoint;
import org.graalvm.nativeimage.c.type.CCharPointer;
import org.graalvm.nativeimage.c.type.CCharPointerPointer;
import org.graalvm.nativeimage.c.type.CTypeConversion;
import org.graalvm.word.WordFactory;

/**
 * The entry points jr calls in the {@code --shared} library: {@code jr_set_property} (once per {@code
 * io.github.jarrunner.jr.*} property, before {@code jr_main}), {@code jr_main(thread, argc, argv)} and
 * {@code jr_set_exit_callback}. proj's {@code Main.main} ends the process with {@code System.exit} almost everywhere,
 * which here ends the jr exe with that code, so {@code jr_main} only has to return 0 when {@code main} comes back.
 */
public final class JrEntry {

    private JrEntry() { }

    @CEntryPoint(name = "jr_main")
    static int jrMain(IsolateThread thread, int argc, CCharPointerPointer argv) {
        var args = new String[argc];
        for (var i = 0; i < argc; i++) args[i] = utf8(argv.read(i));
        System.setProperty("proj.jr.hosted", "true");
        try {
            Main.main(args);
            joinNonDaemonThreads();
            return 0;
        } catch (Throwable t) {
            t.printStackTrace();
            return 1;
        }
    }

    @CEntryPoint(name = "jr_set_property")
    static void setProperty(IsolateThread thread, CCharPointer key, CCharPointer value) {
        System.setProperty(utf8(key), utf8(value));
    }

    @CEntryPoint(name = "jr_set_exit_callback")
    static void setExitCallback(IsolateThread thread, ExitCallback cb) {
        Runtime.getRuntime().addShutdownHook(new ExitHookThread(cb));
    }

    static String utf8(CCharPointer p) {
        var n = 0;
        while (p.read(n) != 0) n++;
        return CTypeConversion.toJavaString(p, WordFactory.unsigned(n), StandardCharsets.UTF_8);
    }

    static void joinNonDaemonThreads() throws InterruptedException {
        for (var t : Thread.getAllStackTraces().keySet())
            if (t != Thread.currentThread() && !t.isDaemon() && t.isAlive()) t.join();
    }
}
