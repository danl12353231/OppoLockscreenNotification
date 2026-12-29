package app.lockscreennotificationfix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/* loaded from: classes.dex */
public class AppReceiver extends BroadcastReceiver {
    @Override // android.content.BroadcastReceiver
    public void onReceive(Context context, Intent intent) {
        LockListener lockListener = LockListener.instance;
        if (lockListener != null) {
            lockListener.event(intent);
        }
    }
}
