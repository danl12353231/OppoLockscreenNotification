package app.lockscreennotificationfix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AppReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        LockListener lockListener = LockListener.instance;
        if (lockListener != null) {
            lockListener.event(intent);
        }
    }
}

