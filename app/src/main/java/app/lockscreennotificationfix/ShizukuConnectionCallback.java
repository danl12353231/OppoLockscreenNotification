package app.lockscreennotificationfix;

import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;

/* loaded from: classes.dex */
public class ShizukuConnectionCallback extends Binder {
    public ShizukuConnectionCallback() {
        attachInterface(null, "moe.shizuku.server.IShizukuServiceConnection");
    }

    @Override // android.os.Binder
    public boolean onTransact(int i, Parcel parcel, Parcel parcel2, int i2) {
        if (i == 1598968902) {
            parcel2.writeString("moe.shizuku.server.IShizukuServiceConnection");
            return true;
        }
        int callingUid = Binder.getCallingUid();
        if (callingUid != 2000 && callingUid != 0) {
            return false;
        }
        if (i == 1) {
            parcel.enforceInterface("moe.shizuku.server.IShizukuServiceConnection");
            ShizukuClient.remote = parcel.readStrongBinder();
            ShizukuClient.schedule(null);
            return true;
        }
        if (i != 2) {
            return super.onTransact(i, parcel, parcel2, i2);
        }
        parcel.enforceInterface("moe.shizuku.server.IShizukuServiceConnection");
        IBinder iBinder = ShizukuClient.remote;
        ShizukuClient.remote = null;
        LockListener.lastReply = 0L;
        LockListener.bridgeStatus = "Disconnected";
        MainActivity.notifyUi();
        if (iBinder == null) {
            return true;
        }
        ShizukuClient.lastBind = 0L;
        ShizukuClient.schedule(null);
        return true;
    }
}
