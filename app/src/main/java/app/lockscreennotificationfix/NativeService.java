package app.lockscreennotificationfix;

import android.app.ActivityThread;
import android.content.Context;
import android.os.Binder;
import android.os.Parcel;

public class NativeService extends Binder {
    private int clientUid;
    private RestoreWorker worker;

    public NativeService() throws android.content.pm.PackageManager.NameNotFoundException, android.os.RemoteException {
        attachInterface(null, "app.lockscreennotificationfix.IRestoreService");
        initialize(null);
    }

    public NativeService(Context context) throws android.content.pm.PackageManager.NameNotFoundException, android.os.RemoteException {
        attachInterface(null, "app.lockscreennotificationfix.IRestoreService");
        initialize(context);
    }

    public void initialize(Context context) throws android.content.pm.PackageManager.NameNotFoundException, android.os.RemoteException {
        this.clientUid = -1;
        if (context == null) {
            ActivityThread activityThreadCurrentActivityThread = ActivityThread.currentActivityThread();
            if (activityThreadCurrentActivityThread == null) {
                activityThreadCurrentActivityThread = ActivityThread.systemMain();
            }
            context = activityThreadCurrentActivityThread.getSystemContext();
        }
        this.clientUid = ("app.lockscreennotificationfix".equals(context.getPackageName()) ? context.getApplicationInfo() : context.getPackageManager().getApplicationInfo("app.lockscreennotificationfix", 0)).uid;
        Context contextCreatePackageContext = context.createPackageContext("com.android.shell", 0);
        RestoreWorker restoreWorker = new RestoreWorker();
        this.worker = restoreWorker;
        restoreWorker.initialize(contextCreatePackageContext);
    }

    @Override
    public boolean onTransact(int i, Parcel parcel, Parcel parcel2, int i2) {
        if (i == 1598968902) {
            parcel2.writeString("app.lockscreennotificationfix.IRestoreService");
            return true;
        }
        int callingUid = Binder.getCallingUid();
        if (callingUid != this.clientUid) {
            if (i != 16777115) {
                return false;
            }
            if (callingUid != 2000 && callingUid != 0) {
                return false;
            }
        } else if (i != 16777115) {
            parcel.enforceInterface("app.lockscreennotificationfix.IRestoreService");
            RestoreWorker restoreWorker = this.worker;
            if (restoreWorker == null) {
                return false;
            }
            if (i == 2) {
                restoreWorker.enqueue("restore");
            } else if (i == 3) {
                restoreWorker.enqueue("enable");
            } else if (i == 4) {
                restoreWorker.enqueue("disable");
            } else if (i == 5) {
                restoreWorker.enqueue("screen_on");
            } else if (i == 6) {
                restoreWorker.enqueue("unlocked");
            } else if (i == 7) {
                restoreWorker.setObserver(parcel.readStrongBinder());
            } else if (i != 1) {
                return false;
            }
            parcel2.writeNoException();
            parcel2.writeString(restoreWorker.getStatus());
            return true;
        }
        RestoreWorker restoreWorker2 = this.worker;
        if (restoreWorker2 == null) {
            System.exit(0);
            return true;
        }
        restoreWorker2.enqueue("stop");
        if (parcel2 == null) {
            return true;
        }
        parcel2.writeNoException();
        return true;
    }
}

