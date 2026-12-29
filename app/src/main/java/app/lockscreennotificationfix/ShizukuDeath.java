package app.lockscreennotificationfix;

import android.os.IBinder;

public class ShizukuDeath implements android.os.IBinder.DeathRecipient {
    private IBinder watched;

    public ShizukuDeath(IBinder iBinder) {
        this.watched = iBinder;
    }

    @Override
    public void binderDied() {
        if (this.watched == ShizukuClient.server) {
            ShizukuClient.server = null;
            ShizukuClient.remote = null;
            ShizukuClient.attached = 0;
            ShizukuClient.requestInFlight = 0;
            LockListener.lastReply = 0L;
            LockListener.bridgeStatus = "Shizuku stopped";
            MainActivity.notifyUi();
        }
    }
}

