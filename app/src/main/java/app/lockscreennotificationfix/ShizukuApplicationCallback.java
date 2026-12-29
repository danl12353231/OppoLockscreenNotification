package app.lockscreennotificationfix;

import android.os.Binder;
import android.os.Parcel;

/* loaded from: classes.dex */
public class ShizukuApplicationCallback extends Binder {
    public ShizukuApplicationCallback() {
        attachInterface(null, "moe.shizuku.server.IShizukuApplication");
    }

    @Override // android.os.Binder
    public boolean onTransact(int i, Parcel parcel, Parcel parcel2, int i2) {
        if (i == 1598968902) {
            parcel2.writeString("moe.shizuku.server.IShizukuApplication");
            return true;
        }
        int callingUid = Binder.getCallingUid();
        if (callingUid != 2000 && callingUid != 0) {
            return false;
        }
        if (i == 2) {
            parcel.enforceInterface("moe.shizuku.server.IShizukuApplication");
            ShizukuClient.readBundle(parcel);
            ShizukuClient.attached = 1;
            ShizukuClient.schedule(null);
            return true;
        }
        if (i != 3) {
            return super.onTransact(i, parcel, parcel2, i2);
        }
        parcel.enforceInterface("moe.shizuku.server.IShizukuApplication");
        parcel.readInt();
        boolean z = ShizukuClient.readBundle(parcel).getBoolean("shizuku:request-permission-reply-allowed", false);
        ShizukuClient.requestInFlight = 0;
        if (z) {
            ShizukuClient.schedule(null);
            return true;
        }
        LockListener.bridgeStatus = "Permission denied";
        MainActivity.notifyUi();
        return true;
    }
}
