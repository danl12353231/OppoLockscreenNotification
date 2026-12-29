package app.lockscreennotificationfix;

import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.PowerManager$WakeLock;
import android.service.notification.NotificationListenerService;

/* loaded from: classes.dex */
public class LockListener extends NotificationListenerService implements Runnable {
    public static volatile String bridgeStatus;
    public static int connected;
    public static LockListener instance;
    public static volatile long lastReply;
    public static volatile String screenEvent;
    private int armed;
    private int attempts;
    private Handler handler = new Handler(Looper.getMainLooper());
    private BroadcastReceiver receiver;
    private PowerManager$WakeLock wakeLock;

    public void cleanup() {
        this.handler.removeCallbacks(this);
        release();
        BroadcastReceiver broadcastReceiver = this.receiver;
        if (broadcastReceiver != null) {
            unregisterReceiver(broadcastReceiver);
        }
        this.receiver = null;
        instance = null;
        connected = 0;
        MainActivity.notifyUi();
        Util.request(this, "pause");
    }

    public void event(Intent intent) {
        if ("android.intent.action.SCREEN_OFF".equals(intent.getAction()) && Util.enabled(this) && Util.callActive(this)) {
            return;
        }
        String action = intent.getAction();
        if (Util.enabled(this)) {
            if ("android.intent.action.SCREEN_OFF".equals(action)) {
                screenEvent = "App detected screen off.";
                release();
                PowerManager$WakeLock powerManager$WakeLockNewWakeLock = ((PowerManager) getSystemService("power")).newWakeLock(1, "LockScreenNotificationFix:ScreenOff");
                this.wakeLock = powerManager$WakeLockNewWakeLock;
                powerManager$WakeLockNewWakeLock.acquire(5000L);
                run();
                return;
            }
            if ("android.intent.action.SCREEN_ON".equals(action)) {
                Util.request(this, "screen_on");
            } else if ("android.intent.action.USER_PRESENT".equals(action)) {
                Util.request(this, "unlocked");
            }
        }
    }

    @Override // android.service.notification.NotificationListenerService, android.app.Service
    public void onDestroy() {
        cleanup();
        super.onDestroy();
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerConnected() {
        super.onListenerConnected();
        Util.lightCallbacks(this);
        instance = this;
        connected = 1;
        MainActivity.notifyUi();
        if (this.receiver == null) {
            AppReceiver appReceiver = new AppReceiver();
            this.receiver = appReceiver;
            IntentFilter intentFilter = new IntentFilter();
            intentFilter.addAction("android.intent.action.SCREEN_OFF");
            intentFilter.addAction("android.intent.action.SCREEN_ON");
            intentFilter.addAction("android.intent.action.USER_PRESENT");
            registerReceiver(appReceiver, intentFilter, 2);
        }
        screenEvent = "App screen-off receiver registered.";
        Util.request(this, "ping");
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerDisconnected() {
        cleanup();
        super.onListenerDisconnected();
    }

    public void release() {
        PowerManager$WakeLock powerManager$WakeLock = this.wakeLock;
        if (powerManager$WakeLock != null && powerManager$WakeLock.isHeld()) {
            powerManager$WakeLock.release();
        }
        this.wakeLock = null;
    }

    @Override // java.lang.Runnable
    public void run() {
        if (Util.enabled(this)) {
            Util.request(this, "restore");
            screenEvent = "App detected screen off; restoration requested.";
        }
        release();
    }
}
