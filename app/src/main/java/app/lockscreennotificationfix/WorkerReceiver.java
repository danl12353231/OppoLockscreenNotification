package app.lockscreennotificationfix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/* loaded from: classes.dex */
public class WorkerReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        RestoreWorker restoreWorker = RestoreWorker.instance;
        if (restoreWorker != null) {
            restoreWorker.request(intent);
        }
    }
}
