package littlejlib.proj.nativeimage;

/** Calls jr's exit callback from a shutdown hook. */
public final class ExitHookThread extends Thread {

    final ExitCallback cb;

    ExitHookThread(ExitCallback cb) {
        this.cb = cb;
    }

    @Override
    public void run() {
        cb.invoke();
    }
}
