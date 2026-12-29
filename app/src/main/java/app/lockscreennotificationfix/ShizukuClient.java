package app.lockscreennotificationfix;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.PowerManager;
import android.os.SystemClock;
import android.widget.Toast;

/* loaded from: classes.dex */
public class ShizukuClient {
    public static volatile int attached;
    public static ShizukuApplicationCallback callback;
    public static ShizukuConnectionCallback connection;
    public static volatile Context context;
    public static long lastBind;
    public static volatile long queuedAt;
    public static volatile IBinder remote;
    public static volatile int requestInFlight;
    public static volatile IBinder server;
    public static StatusCallback statusCallback;

    public static Bundle args() {
        Bundle bundle = new Bundle();
        bundle.putParcelable("shizuku:user-service-arg-component", new ComponentName("app.lockscreennotificationfix", "app.lockscreennotificationfix.NativeService"));
        bundle.putString("shizuku:user-service-arg-tag", "lockscreennotificationfix");
        bundle.putString("shizuku:user-service-arg-process-name", "restore");
        bundle.putInt("shizuku:user-service-arg-version-code", 8);
        bundle.putBoolean("shizuku:user-service-arg-daemon", false);
        bundle.putBoolean("shizuku:user-service-remove", true);
        return bundle;
    }

    public static void ask() {
        IBinder iBinder = server;
        if (iBinder != null) {
            Parcel parcel = parcel("moe.shizuku.server.IShizukuService");
            parcel.writeInt(72);
            Parcel parcelTransact = transact(iBinder, 15, parcel);
            if (parcelTransact != null) {
                parcelTransact.recycle();
                return;
            }
        }
        requestInFlight = 0;
        LockListener.bridgeStatus = "Permission request failed";
        MainActivity.notifyUi();
    }

    /* JADX WARN: Code restructure failed: missing block: B:11:0x0070, code lost:
    
        if (r0 != null) goto L12;
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public static void attach(IBinder iBinder) {
        if (server == iBinder && attached != 0) {
            return;
        }
        server = iBinder;
        remote = null;
        attached = 0;
        requestInFlight = 0;
        lastBind = 0L;
        LockListener.bridgeStatus = "Connecting…";
        MainActivity.notifyUi();
        try {
            iBinder.linkToDeath(new ShizukuDeath(iBinder), 0);
            ShizukuApplicationCallback shizukuApplicationCallback = new ShizukuApplicationCallback();
            callback = shizukuApplicationCallback;
            connection = new ShizukuConnectionCallback();
            Parcel parcel = parcel("moe.shizuku.server.IShizukuService");
            parcel.writeStrongBinder(shizukuApplicationCallback);
            Bundle bundle = new Bundle();
            bundle.putString("shizuku:attach-package-name", "app.lockscreennotificationfix");
            bundle.putInt("shizuku:attach-api-version", 13);
            writeBundle(parcel, bundle);
            Parcel parcelTransact = transact(iBinder, 18, parcel);
            if (parcelTransact == null) {
                Parcel parcel2 = parcel("moe.shizuku.server.IShizukuService");
                parcel2.writeStrongBinder(shizukuApplicationCallback);
                parcel2.writeString("app.lockscreennotificationfix");
                parcelTransact = transact(iBinder, 14, parcel2);
            }
            parcelTransact.recycle();
            return;
        } catch (Throwable th) {
        }
        LockListener.bridgeStatus = "Shizuku update needed";
        MainActivity.notifyUi();
        server = null;
    }

    public static void clearQueued() {
        queuedAt = 0L;
    }

    public static void ensure(Context context2, boolean z) {
        init(context2);
        try {
            IBinder iBinder = server;
            if (iBinder == null || !iBinder.pingBinder()) {
                remote = null;
                attached = 0;
                LockListener.lastReply = 0L;
                LockListener.bridgeStatus = "Start Shizuku";
                MainActivity.notifyUi();
                return;
            }
            if (attached == 0) {
                LockListener.bridgeStatus = "Connecting…";
                MainActivity.notifyUi();
                return;
            }
            if (!permitted()) {
                remote = null;
                LockListener.lastReply = 0L;
                if (!z) {
                    LockListener.bridgeStatus = "Permission required";
                    MainActivity.notifyUi();
                    return;
                }
                if (rationale()) {
                    LockListener.bridgeStatus = "Permission blocked";
                    MainActivity.notifyUi();
                    return;
                } else if (requestInFlight != 0) {
                    LockListener.bridgeStatus = "Waiting for permission…";
                    MainActivity.notifyUi();
                    return;
                } else {
                    requestInFlight = 1;
                    LockListener.bridgeStatus = "Waiting for permission…";
                    MainActivity.notifyUi();
                    ask();
                    return;
                }
            }
            requestInFlight = 0;
            if (!wanted(context2)) {
                LockListener.lastReply = 0L;
                LockListener.bridgeStatus = "Ready to connect";
                MainActivity.notifyUi();
                return;
            }
            IBinder iBinder2 = remote;
            if (iBinder2 != null && iBinder2.pingBinder()) {
                remoteCall((LockListener.connected == 0 || !Util.enabled(context2)) ? 4 : 3);
                remoteCall(7);
                flushQueued(context2);
                return;
            }
            long jElapsedRealtime = SystemClock.elapsedRealtime();
            long j = lastBind;
            if (j == 0 || jElapsedRealtime - j >= 8000) {
                lastBind = SystemClock.elapsedRealtime();
                if (!userService(12)) {
                    LockListener.bridgeStatus = "Service start failed";
                    MainActivity.notifyUi();
                    return;
                }
            }
            LockListener.bridgeStatus = "Starting service…";
            MainActivity.notifyUi();
        } catch (Throwable th) {
            LockListener.lastReply = 0L;
            LockListener.bridgeStatus = "Connection error";
            MainActivity.notifyUi();
        }
    }

    public static void flushQueued(Context context2) {
        long j = queuedAt;
        clearQueued();
        if (j == 0 || SystemClock.elapsedRealtime() - j >= 5000 || !Util.enabled(context2) || LockListener.connected == 0) {
            return;
        }
        try {
            if (((PowerManager) context2.getSystemService("power")).isInteractive()) {
                return;
            }
            remoteCall(2);
        } catch (Throwable th) {
        }
    }

    public static void init(Context context2) {
        Context applicationContext = context2.getApplicationContext();
        if (applicationContext == null) {
            applicationContext = context2;
        }
        context = applicationContext;
    }

    public static void openManager(Context context2) {
        try {
            Intent launchIntentForPackage = context2.getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if (launchIntentForPackage != null) {
                context2.startActivity(launchIntentForPackage);
                return;
            }
        } catch (Throwable th) {
        }
        Toast.makeText(context2, "Open the Shizuku app manually, or install it first.", 1).show();
    }

    public static Parcel parcel(String str) {
        Parcel parcelObtain = Parcel.obtain();
        parcelObtain.writeInterfaceToken(str);
        return parcelObtain;
    }

    /* JADX WARN: Type inference failed for: r1v2, types: [boolean, int] */
    public static boolean permitted() {
        Parcel parcelTransact;
        IBinder iBinder = server;
        if (iBinder == null || (parcelTransact = transact(iBinder, 16, parcel("moe.shizuku.server.IShizukuService"))) == null) {
            return false;
        }
        ?? r1 = parcelTransact.readInt();
        parcelTransact.recycle();
        return r1;
    }

    public static void queueLock() {
        queuedAt = SystemClock.elapsedRealtime();
    }

    /* JADX WARN: Type inference failed for: r1v2, types: [boolean, int] */
    public static boolean rationale() {
        Parcel parcelTransact;
        IBinder iBinder = server;
        if (iBinder == null || (parcelTransact = transact(iBinder, 17, parcel("moe.shizuku.server.IShizukuService"))) == null) {
            return false;
        }
        ?? r1 = parcelTransact.readInt();
        parcelTransact.recycle();
        return r1;
    }

    public static Bundle readBundle(Parcel parcel) {
        return parcel.readInt() != 0 ? (Bundle) Bundle.CREATOR.createFromParcel(parcel) : new Bundle();
    }

    public static void remoteCall(int i) {
        IBinder iBinder = remote;
        if (iBinder != null && iBinder.pingBinder()) {
            Parcel parcel = parcel("app.lockscreennotificationfix.IRestoreService");
            if (i == 7) {
                StatusCallback statusCallback2 = statusCallback;
                if (statusCallback2 == null) {
                    statusCallback2 = new StatusCallback();
                    statusCallback = statusCallback2;
                }
                parcel.writeStrongBinder(statusCallback2);
            }
            Parcel parcelTransact = transact(iBinder, i, parcel);
            if (parcelTransact != null) {
                String string = parcelTransact.readString();
                parcelTransact.recycle();
                if (string != null) {
                    LockListener.bridgeStatus = string;
                    LockListener.lastReply = SystemClock.elapsedRealtime();
                    MainActivity.notifyUi();
                    return;
                }
            }
        }
        remote = null;
        LockListener.lastReply = 0L;
        LockListener.bridgeStatus = "Not connected";
        MainActivity.notifyUi();
    }

    public static void request(Context context2, String str) {
        int i;
        if ("stop".equals(str)) {
            setWanted(context2, false);
            clearQueued();
            userService(13);
            remote = null;
            lastBind = 0L;
            LockListener.lastReply = 0L;
            LockListener.bridgeStatus = "Disconnected";
            MainActivity.notifyUi();
            return;
        }
        if ("pause".equals(str)) {
            clearQueued();
            if (remote != null) {
                remoteCall(4);
                return;
            }
            return;
        }
        if ("restore".equals(str)) {
            i = 2;
        } else {
            if (!"screen_on".equals(str)) {
                if ("unlocked".equals(str)) {
                    clearQueued();
                    i = 6;
                }
                ensure(context2, false);
            }
            clearQueued();
            i = 5;
        }
        if (wanted(context2)) {
            if (!permitted()) {
                if (i == 2) {
                    queueLock();
                }
                ensure(context2, false);
            } else if (remote == null) {
                if (i == 2) {
                    queueLock();
                }
                ensure(context2, false);
            } else {
                remoteCall(i);
                if (i == 2 && remote == null) {
                    queueLock();
                    ensure(context2, false);
                }
            }
        }
    }

    public static void schedule(IBinder iBinder) {
        new Handler(Looper.getMainLooper()).post(new ShizukuTask(iBinder));
    }

    public static void setWanted(Context context2, boolean z) {
        context2.getSharedPreferences("settings", 0).edit().putBoolean("shizuku_wanted", z).apply();
    }

    public static Parcel transact(IBinder iBinder, int i, Parcel parcel) {
        Parcel parcelObtain = Parcel.obtain();
        try {
            if (iBinder.transact(i, parcel, parcelObtain, 0)) {
                parcelObtain.readException();
                parcel.recycle();
                return parcelObtain;
            }
            parcelObtain.recycle();
            parcel.recycle();
            return null;
        } catch (Throwable th) {
            parcelObtain.recycle();
            parcel.recycle();
            return null;
        }
    }

    public static boolean userService(int i) {
        IBinder iBinder = server;
        if (iBinder == null) {
            return false;
        }
        Parcel parcel = parcel("moe.shizuku.server.IShizukuService");
        parcel.writeStrongBinder(connection);
        writeBundle(parcel, args());
        Parcel parcelTransact = transact(iBinder, i, parcel);
        if (parcelTransact == null) {
            return false;
        }
        parcelTransact.recycle();
        return true;
    }

    public static boolean wanted(Context context2) {
        return context2.getSharedPreferences("settings", 0).getBoolean("shizuku_wanted", Util.enabled(context2));
    }

    public static void writeBundle(Parcel parcel, Bundle bundle) {
        parcel.writeInt(1);
        bundle.writeToParcel(parcel, 0);
    }
}
