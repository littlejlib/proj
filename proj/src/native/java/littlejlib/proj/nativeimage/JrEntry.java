package littlejlib.proj.nativeimage;

import littlejlib.proj.Main;
import org.graalvm.nativeimage.IsolateThread;
import org.graalvm.nativeimage.c.function.CEntryPoint;
import org.graalvm.nativeimage.c.type.CCharPointerPointer;
import org.graalvm.nativeimage.c.type.CTypeConversion;

/** The entry points jr calls when proj runs as a shared library inside the jr launcher (jarrunner PRP 001W). */
public class JrEntry {
    @CEntryPoint(name = "jr_main")
    static int jrMain(IsolateThread thread, int argc, CCharPointerPointer argv) {
        System.setProperty("littlejlib.proj.library", "true");
        var args = new java.util.ArrayList<String>();
        for (var i = 0; i < argc; i++) args.add(CTypeConversion.toJavaString(argv.read(i)));
        // a native exe takes -Dname=value from its command line; a library gets no such parsing, so do it here
        while (!args.isEmpty() && args.getFirst().startsWith("-D") && args.getFirst().contains("=")) {
            var d = args.removeFirst();
            System.setProperty(d.substring(2, d.indexOf('=')), d.substring(d.indexOf('=') + 1));
        }
        try {
            Main.main(args.toArray(String[]::new));
            joinNonDaemonThreads();
            return 0;
        } catch (Throwable t) {
            t.printStackTrace();
            return 1;
        }
    }

    /** What the JVM launcher does after main returns: wait for every live non-daemon thread. */
    static void joinNonDaemonThreads() throws InterruptedException {
        for (var t : Thread.getAllStackTraces().keySet())
            if (t != Thread.currentThread() && !t.isDaemon() && t.isAlive()) t.join();
    }

    @CEntryPoint(name = "jr_set_exit_callback")
    static void setExitCallback(IsolateThread thread, ExitCb cb) {
        Runtime.getRuntime().addShutdownHook(new ExitHookThread(cb));
    }
}
