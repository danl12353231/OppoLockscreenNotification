package app.lockscreennotificationfix;

import android.content.Context;
import android.os.IBinder;

/* loaded from: classes.dex */
public class ShizukuTask implements Runnable {
    private IBinder binder;

    public ShizukuTask(IBinder iBinder) {
        this.binder = iBinder;
    }

    @Override // java.lang.Runnable
    public void run() {
        IBinder iBinder = this.binder;
        if (iBinder != null) {
            ShizukuClient.attach(iBinder);
            return;
        }
        Context context = ShizukuClient.context;
        if (context != null) {
            ShizukuClient.ensure(context, false);
        }
    }
}
