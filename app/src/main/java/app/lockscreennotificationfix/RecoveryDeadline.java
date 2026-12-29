package app.lockscreennotificationfix;

/* loaded from: classes.dex */
public class RecoveryDeadline implements Runnable {
    private RestoreWorker worker;

    public RecoveryDeadline(RestoreWorker restoreWorker) {
        this.worker = restoreWorker;
    }

    @Override // java.lang.Runnable
    public void run() {
        this.worker.recoveryDeadline();
    }
}
