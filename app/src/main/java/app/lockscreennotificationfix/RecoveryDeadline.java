package app.lockscreennotificationfix;

public class RecoveryDeadline implements Runnable {
    private RestoreWorker worker;

    public RecoveryDeadline(RestoreWorker restoreWorker) {
        this.worker = restoreWorker;
    }

    @Override
    public void run() {
        this.worker.recoveryDeadline();
    }
}

