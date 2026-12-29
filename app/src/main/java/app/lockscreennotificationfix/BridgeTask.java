package app.lockscreennotificationfix;

import android.content.Intent;

/* loaded from: classes.dex */
public class BridgeTask implements Runnable {
    private String operation;
    private RestoreWorker worker;

    public BridgeTask(RestoreWorker restoreWorker, String str) {
        this.worker = restoreWorker;
        this.operation = str;
    }

    @Override // java.lang.Runnable
    public void run() {
        if ("Deferred keyguard check".equals(this.operation)) {
            this.worker.lockEvent("Deferred keyguard check");
            return;
        }
        RestoreWorker restoreWorker = this.worker;
        String str = this.operation;
        Intent intent = new Intent();
        intent.putExtra("token", restoreWorker.getToken());
        intent.putExtra("operation", str);
        restoreWorker.request(intent);
    }
}
