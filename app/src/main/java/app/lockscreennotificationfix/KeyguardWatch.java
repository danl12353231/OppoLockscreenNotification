package app.lockscreennotificationfix;

import android.app.KeyguardManager$KeyguardLockedStateListener;

/* loaded from: classes.dex */
public class KeyguardWatch implements KeyguardManager$KeyguardLockedStateListener {
    private RestoreWorker worker;

    public KeyguardWatch(RestoreWorker restoreWorker) {
        this.worker = restoreWorker;
    }

    @Override // android.app.KeyguardManager$KeyguardLockedStateListener
    public void onKeyguardLockedStateChanged(boolean z) {
        this.worker.keyguardChanged(z);
    }
}
