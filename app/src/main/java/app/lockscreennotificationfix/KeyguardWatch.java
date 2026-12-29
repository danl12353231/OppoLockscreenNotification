package app.lockscreennotificationfix;


public class KeyguardWatch implements android.app.KeyguardManager.KeyguardLockedStateListener {
    private RestoreWorker worker;

    public KeyguardWatch(RestoreWorker restoreWorker) {
        this.worker = restoreWorker;
    }

    @Override
    public void onKeyguardLockedStateChanged(boolean z) {
        this.worker.keyguardChanged(z);
    }
}

