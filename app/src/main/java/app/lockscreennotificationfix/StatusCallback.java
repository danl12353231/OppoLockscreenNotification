package app.lockscreennotificationfix;

import android.os.Binder;
import android.os.Parcel;

public class StatusCallback extends Binder {
    public StatusCallback() {
        attachInterface(null, "app.lockscreennotificationfix.IStatusCallback");
    }

    @Override
    public boolean onTransact(int i, Parcel parcel, Parcel parcel2, int i2) throws android.os.RemoteException {
        String string;
        if (i == 1598968902) {
            parcel2.writeString("app.lockscreennotificationfix.IStatusCallback");
            return true;
        }
        int callingUid = Binder.getCallingUid();
        if (callingUid != 2000 && callingUid != 0) {
            return false;
        }
        if (i != 1) {
            return super.onTransact(i, parcel, parcel2, i2);
        }
        parcel.enforceInterface("app.lockscreennotificationfix.IStatusCallback");
        if (ShizukuClient.remote == null || (string = parcel.readString()) == null) {
            return true;
        }
        LockListener.bridgeStatus = string;
        MainActivity.notifyUi();
        return true;
    }
}

