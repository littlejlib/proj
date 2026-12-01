package littlejlib.proj.nativeimage;

/** An explicit Thread subclass: a lambda capturing the pointer fails the image build. */
public class ExitHookThread extends Thread {
    final ExitCb cb;

    ExitHookThread(ExitCb cb) { this.cb = cb; }

    @Override public void run() { cb.invoke(); }
}
