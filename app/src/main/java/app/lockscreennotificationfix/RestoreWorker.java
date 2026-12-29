package app.lockscreennotificationfix;

import android.app.ActivityManager;
import android.app.INotificationManager;
import android.app.INotificationManager$Stub;
import android.app.KeyguardManager;
import android.app.Notification;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ParceledListSlice;
import android.os.Build$VERSION;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.PowerManager;
import android.os.PowerManager$WakeLock;
import android.os.ServiceManager;
import android.os.SystemClock;
import android.service.notification.INotificationListener;
import android.service.notification.INotificationListener$Stub;
import android.service.notification.NotificationListenerService;
import android.service.notification.NotificationListenerService$Ranking;
import android.service.notification.NotificationListenerService$RankingMap;
import android.service.notification.StatusBarNotification;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.Executor;

/* loaded from: classes.dex */
public class RestoreWorker extends NotificationListenerService implements Runnable {
    public static FileChannel channel;
    public static RestoreWorker instance;
    public static FileLock lock;
    private HashSet acknowledged;
    private int activeBefore;
    private HashMap activeGroupSummaries;
    private HashSet audibleKeys;
    private volatile int autoEnabled;
    private long batchStartElapsed;
    private long batchStartMillis;
    private HashSet blockedGroups;
    private RecoveryDeadline deadline;
    private int deadlineHit;
    private HashSet deferredGroups;
    private HashSet earlyRequests;
    private int groupSnapshotReady;
    private int groupsSkipped;
    private volatile String keyguardLabel;
    private int keyguardProof;
    private KeyguardWatch keyguardWatch;
    private long lastLock;
    private String lastSource;
    private int lockCount;
    private HashSet ownedSummaryCandidates;
    private HashSet pending;
    private int phase;
    private int queuedLock;
    private long queuedLockElapsed;
    private volatile int ready;
    private HashSet reposted;
    private int restoredSession;
    private int rounds;
    private int serverStarted;
    private Context shellContext;
    private int shutdownRequested;
    private int silentSummaries;
    private int startGeneration;
    private volatile IBinder statusObserver;
    private int summaryFailures;
    private String token;
    private int unlockGeneration;
    private int verificationRetry;
    private PowerManager$WakeLock wakeLock;
    private volatile String watchLabel;
    private ScreenWatch watcher;
    private Handler handler = new Handler(Looper.getMainLooper());
    private volatile String status = "Registering native system notification listener...";

    public boolean allowGroup(StatusBarNotification statusBarNotification) {
        if (!statusBarNotification.isGroup()) {
            return true;
        }
        if (this.groupSnapshotReady != 0) {
            String groupKey = statusBarNotification.getGroupKey();
            if (!this.blockedGroups.contains(groupKey)) {
                Object obj = this.activeGroupSummaries.get(groupKey);
                if (obj == null) {
                    return true;
                }
                this.ownedSummaryCandidates.add(obj);
                return true;
            }
        }
        this.groupsSkipped++;
        return false;
    }

    public void beginRecovery() {
        this.phase = 1;
        takeWake();
        this.handler.postDelayed(this, 200L);
        RecoveryDeadline recoveryDeadline = new RecoveryDeadline(this);
        this.deadline = recoveryDeadline;
        this.handler.postDelayed(recoveryDeadline, 1400L);
    }

    public boolean canRestoreChild(StatusBarNotification statusBarNotification) {
        if (isSummary(statusBarNotification)) {
            return false;
        }
        if (this.deadlineHit == 0 && statusBarNotification.isGroup()) {
            return !this.deferredGroups.contains(statusBarNotification.getGroupKey());
        }
        return true;
    }

    public boolean eligible(StatusBarNotification statusBarNotification) {
        Notification notification;
        if (!statusBarNotification.isClearable() || statusBarNotification.isOngoing() || statusBarNotification.getUid() < 10000) {
            return false;
        }
        if (statusBarNotification.getPostTime() >= System.currentTimeMillis() - 500) {
            return false;
        }
        String packageName = statusBarNotification.getPackageName();
        if ("app.lockscreennotificationfix".equals(packageName) || "android".equals(packageName) || "com.android.systemui".equals(packageName) || "com.android.phone".equals(packageName) || "com.android.server.telecom".equals(packageName) || "com.android.dialer".equals(packageName) || "com.google.android.dialer".equals(packageName) || "com.android.cellbroadcastreceiver".equals(packageName) || "com.google.android.cellbroadcastreceiver".equals(packageName) || "com.android.cellbroadcastservice".equals(packageName) || "com.google.android.cellbroadcastservice".equals(packageName) || "com.android.deskclock".equals(packageName) || "com.google.android.deskclock".equals(packageName) || (notification = statusBarNotification.getNotification()) == null || (notification.flags & 4706) != 0 || notification.fullScreenIntent != null) {
            return false;
        }
        String str = notification.category;
        return ("call".equals(str) || "alarm".equals(str) || "transport".equals(str) || "sys".equals(str) || "service".equals(str) || "err".equals(str) || "navigation".equals(str) || "emergency".equals(str) || "location_sharing".equals(str) || "missed_call".equals(str)) ? false : true;
    }

    public void enqueue(String str) {
        this.handler.post(new BridgeTask(this, str));
    }

    public void finishRecovery() {
        Handler handler = this.handler;
        handler.removeCallbacks(this);
        RecoveryDeadline recoveryDeadline = this.deadline;
        if (recoveryDeadline != null) {
            handler.removeCallbacks(recoveryDeadline);
        }
        this.phase = 2;
        if (this.reposted.size() < this.pending.size()) {
            this.handler.postDelayed(this, 350L);
        } else {
            verify();
        }
    }

    public void finishStop() {
        try {
            unregisterAsSystemService();
        } catch (Throwable th) {
        }
        System.exit(0);
    }

    public String getStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append(this.ready != 0 ? "Ready\n" : "Starting\n");
        sb.append(this.status);
        sb.append("\nMonitor: ");
        String str = this.watchLabel;
        if (str == null) {
            str = "initialising";
        }
        sb.append(str);
        sb.append("\nLock sessions: ");
        String str2 = this.keyguardLabel;
        if (str2 == null) {
            str2 = "initialising";
        }
        sb.append(str2);
        sb.append("\nAutomatic mode: ");
        sb.append(this.autoEnabled != 0 ? "ON" : "OFF");
        return sb.toString();
    }

    public String getToken() {
        return this.token;
    }

    public void initialize(Context context) {
        this.shellContext = context;
        this.token = "binder-transport";
        registerAsSystemService(context, new ComponentName("com.android.shell", "com.android.shell.LockScreenNotificationFix"), ActivityManager.getCurrentUser());
    }

    public boolean isSummary(StatusBarNotification statusBarNotification) {
        Notification notification = statusBarNotification.getNotification();
        if (notification != null) {
            return notification.isGroupSummary();
        }
        return false;
    }

    public void keyguardChanged(boolean z) {
        if (z) {
            keyguardLockEvent();
            return;
        }
        this.keyguardProof = 1;
        markUnlocked();
        this.keyguardLabel = "Unlock callback verified; repeat lock-session refreshes suppressed.";
    }

    public void keyguardLockEvent() {
        try {
            if (((PowerManager) this.shellContext.getSystemService("power")).isInteractive()) {
                return;
            }
            lockEvent("Shizuku keyguard lock callback");
        } catch (Throwable th) {
        }
    }

    public StatusBarNotification[] lightSnoozed() {
        List list;
        try {
            ParceledListSlice snoozedNotificationsFromListener = INotificationManager$Stub.asInterface(ServiceManager.getService("notification")).getSnoozedNotificationsFromListener(INotificationListener$Stub.asInterface(onBind(null)), 1);
            if (snoozedNotificationsFromListener != null && (list = snoozedNotificationsFromListener.getList()) != null) {
                return (StatusBarNotification[]) list.toArray(new StatusBarNotification[0]);
            }
        } catch (Throwable th) {
        }
        return getSnoozedNotifications();
    }

    public void lockEvent(String str) {
        Handler handler;
        if (this.autoEnabled != 0) {
            if (!Util.callActive(this.shellContext) && Util.screenOff(this.shellContext)) {
                if (!Util.confirmedLocked(this.shellContext)) {
                    if (!"Deferred keyguard check".equals(str) && (handler = this.handler) != null) {
                        handler.postDelayed(new BridgeTask(this, "Deferred keyguard check"), 250L);
                    }
                }
            }
            this.queuedLock = 0;
            return;
        }
        if (this.autoEnabled == 0) {
            this.status = "Screen off detected; automatic restoration is disabled.";
            reply();
            return;
        }
        if (this.ready == 0) {
            this.queuedLock = 1;
            this.queuedLockElapsed = SystemClock.elapsedRealtime();
            this.status = "Screen off detected; system notification listener is not ready.";
            return;
        }
        long jElapsedRealtime = SystemClock.elapsedRealtime();
        long j = this.lastLock;
        if (j == 0 || jElapsedRealtime - j >= 1800) {
            if (this.keyguardProof != 0 && this.restoredSession != 0) {
                try {
                    if (Util.locked(this.shellContext)) {
                        return;
                    }
                } catch (Throwable th) {
                }
            }
            this.lastLock = SystemClock.elapsedRealtime();
            if (this.phase != 0) {
                this.queuedLock = 1;
                this.queuedLockElapsed = SystemClock.elapsedRealtime();
            } else {
                this.lockCount++;
                startRestore(str);
            }
        }
    }

    public void markUnlocked() {
        this.unlockGeneration++;
        this.restoredSession = 0;
        this.queuedLock = 0;
        this.lastLock = 0L;
    }

    public boolean needsGroups(StatusBarNotification[] statusBarNotificationArr) {
        for (StatusBarNotification statusBarNotification : statusBarNotificationArr) {
            if (eligible(statusBarNotification) && statusBarNotification.isGroup()) {
                return true;
            }
        }
        return false;
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerConnected() {
        Util.lightCallbacks(this);
        this.ready = 1;
        this.status = "Connected - native restoration ready.";
        startWatch();
        startKeyguard();
        reply();
        resumeQueued();
    }

    @Override // android.service.notification.NotificationListenerService
    public void onListenerDisconnected() {
        this.ready = 0;
        this.status = "System listener disconnected. Disconnect and reconnect Shizuku.";
        reply();
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationPosted(StatusBarNotification statusBarNotification) {
        if (this.phase != 0) {
            String key = statusBarNotification.getKey();
            if (this.earlyRequests.contains(key)) {
                HashSet hashSet = this.reposted;
                hashSet.add(key);
                if (hashSet.size() < this.pending.size() || this.phase != 2) {
                    return;
                }
                this.handler.removeCallbacks(this);
                verify();
            }
        }
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationPosted(StatusBarNotification statusBarNotification, NotificationListenerService$RankingMap notificationListenerService$RankingMap) {
        HashSet hashSet;
        if (this.phase != 0 && notificationListenerService$RankingMap != null) {
            try {
                String key = statusBarNotification.getKey();
                if (this.earlyRequests.contains(key) || ((hashSet = this.ownedSummaryCandidates) != null && hashSet.contains(key))) {
                    NotificationListenerService$Ranking notificationListenerService$Ranking = new NotificationListenerService$Ranking();
                    if (notificationListenerService$RankingMap.getRanking(key, notificationListenerService$Ranking) && notificationListenerService$Ranking.getLastAudiblyAlertedMillis() >= this.batchStartMillis) {
                        this.audibleKeys.add(key);
                    }
                }
            } catch (Throwable th) {
            }
        }
        onNotificationPosted(statusBarNotification);
    }

    @Override // android.service.notification.NotificationListenerService
    public void onNotificationRemoved(StatusBarNotification statusBarNotification, NotificationListenerService$RankingMap notificationListenerService$RankingMap, int i) {
        if (this.phase == 1 && i == 18) {
            String key = statusBarNotification.getKey();
            HashSet hashSet = this.pending;
            if (!hashSet.contains(key) || this.earlyRequests.contains(key)) {
                return;
            }
            if (this.rounds != 0) {
                if (this.handler.hasCallbacks(this)) {
                    return;
                }
                this.handler.postDelayed(this, 20L);
            } else {
                HashSet hashSet2 = this.acknowledged;
                if (!hashSet2.add(key) || hashSet2.size() < hashSet.size()) {
                    return;
                }
                this.handler.removeCallbacks(this);
                this.handler.postDelayed(this, 15L);
            }
        }
    }

    public void prepareGroups(StatusBarNotification[] statusBarNotificationArr) {
        this.activeGroupSummaries = new HashMap();
        this.blockedGroups = new HashSet();
        this.ownedSummaryCandidates = new HashSet();
        this.deferredGroups = new HashSet();
        this.groupSnapshotReady = 0;
        this.silentSummaries = 0;
        this.groupsSkipped = 0;
        this.summaryFailures = 0;
        if (needsGroups(statusBarNotificationArr)) {
            try {
                StatusBarNotification[] statusBarNotificationArrLightSnoozed = lightSnoozed();
                if (statusBarNotificationArrLightSnoozed != null) {
                    for (StatusBarNotification statusBarNotification : statusBarNotificationArrLightSnoozed) {
                        if (isSummary(statusBarNotification)) {
                            this.blockedGroups.add(statusBarNotification.getGroupKey());
                        }
                    }
                    for (StatusBarNotification statusBarNotification2 : statusBarNotificationArr) {
                        if (isSummary(statusBarNotification2)) {
                            String groupKey = statusBarNotification2.getGroupKey();
                            if (safeSummary(statusBarNotification2)) {
                                this.activeGroupSummaries.put(groupKey, statusBarNotification2.getKey());
                            } else {
                                this.blockedGroups.add(groupKey);
                            }
                        }
                    }
                    this.groupSnapshotReady = 1;
                }
            } catch (Throwable th) {
            }
        }
    }

    public void recoveryDeadline() {
        if (this.phase == 1) {
            this.deadlineHit = 1;
            this.handler.removeCallbacks(this);
            run();
        }
    }

    public void release() {
        PowerManager$WakeLock powerManager$WakeLock = this.wakeLock;
        if (powerManager$WakeLock != null && powerManager$WakeLock.isHeld()) {
            powerManager$WakeLock.release();
        }
        this.wakeLock = null;
    }

    public void reply() {
        IBinder iBinder = this.statusObserver;
        if (iBinder != null) {
            Parcel parcelObtain = Parcel.obtain();
            try {
                parcelObtain.writeInterfaceToken("app.lockscreennotificationfix.IStatusCallback");
                parcelObtain.writeString(getStatus());
                iBinder.transact(1, parcelObtain, null, 1);
            } catch (Throwable th) {
            }
            parcelObtain.recycle();
        }
    }

    public void request(Intent intent) {
        if (this.token.equals(intent.getStringExtra("token"))) {
            String stringExtra = intent.getStringExtra("operation");
            if ("stop".equals(stringExtra)) {
                this.autoEnabled = 0;
                this.shutdownRequested = 1;
                if (this.phase == 0) {
                    finishStop();
                    return;
                }
                return;
            }
            if ("enable".equals(stringExtra)) {
                this.autoEnabled = 1;
                reply();
                return;
            }
            if ("disable".equals(stringExtra)) {
                this.autoEnabled = 0;
                this.restoredSession = 0;
                this.queuedLock = 0;
                reply();
                return;
            }
            if ("restore".equals(stringExtra)) {
                ScreenWatch screenWatch = this.watcher;
                if (screenWatch != null) {
                    screenWatch.appOff();
                }
                lockEvent("App screen-off event");
                return;
            }
            if ("screen_on".equals(stringExtra)) {
                ScreenWatch screenWatch2 = this.watcher;
                if (screenWatch2 != null) {
                    screenWatch2.appOn();
                    return;
                }
                return;
            }
            if ("unlocked".equals(stringExtra)) {
                markUnlocked();
                ScreenWatch screenWatch3 = this.watcher;
                if (screenWatch3 != null) {
                    screenWatch3.appOn();
                }
            }
        }
    }

    public void restoreSummaries(StatusBarNotification[] statusBarNotificationArr, INotificationManager iNotificationManager, INotificationListener iNotificationListener) {
        this.deferredGroups.clear();
        HashSet hashSet = this.ownedSummaryCandidates;
        HashSet hashSet2 = this.pending;
        HashSet hashSet3 = this.earlyRequests;
        for (StatusBarNotification statusBarNotification : statusBarNotificationArr) {
            String key = statusBarNotification.getKey();
            if (hashSet.contains(key) && isSummary(statusBarNotification)) {
                hashSet2.add(key);
                if (!hashSet3.contains(key)) {
                    if (unsnoozeOne(iNotificationManager, iNotificationListener, key)) {
                        hashSet3.add(key);
                        this.silentSummaries++;
                    } else {
                        this.summaryFailures++;
                        this.deferredGroups.add(statusBarNotification.getGroupKey());
                    }
                }
            }
        }
    }

    public void resumeQueued() {
        if (this.queuedLock != 0) {
            this.queuedLock = 0;
            if (SystemClock.elapsedRealtime() - this.queuedLockElapsed >= 5000 || this.autoEnabled == 0 || this.ready == 0) {
                return;
            }
            try {
                if (((PowerManager) this.shellContext.getSystemService("power")).isInteractive()) {
                    return;
                }
                this.lastLock = 0L;
                lockEvent("Queued screen-off");
            } catch (Throwable th) {
            }
        }
    }

    public boolean retryMissing() {
        try {
            StatusBarNotification[] statusBarNotificationArrLightSnoozed = lightSnoozed();
            if (statusBarNotificationArrLightSnoozed == null) {
                return false;
            }
            boolean z = false;
            HashSet hashSet = this.pending;
            HashSet hashSet2 = this.reposted;
            HashSet hashSet3 = this.earlyRequests;
            for (StatusBarNotification statusBarNotification : statusBarNotificationArrLightSnoozed) {
                String key = statusBarNotification.getKey();
                if (hashSet.contains(key) && !hashSet2.contains(key)) {
                    hashSet3.remove(key);
                    z = true;
                }
            }
            return z;
        } catch (Throwable th) {
            return false;
        }
    }

    @Override // java.lang.Runnable
    public void run() {
        int i = this.phase;
        if (i == 2) {
            verify();
            return;
        }
        if (i != 0) {
            this.rounds++;
            try {
                StatusBarNotification[] statusBarNotificationArrLightSnoozed = lightSnoozed();
                if (statusBarNotificationArrLightSnoozed != null) {
                    INotificationManager iNotificationManagerAsInterface = INotificationManager$Stub.asInterface(ServiceManager.getService("notification"));
                    INotificationListener iNotificationListenerAsInterface = INotificationListener$Stub.asInterface(onBind(null));
                    restoreSummaries(statusBarNotificationArrLightSnoozed, iNotificationManagerAsInterface, iNotificationListenerAsInterface);
                    HashSet hashSet = this.pending;
                    HashSet hashSet2 = this.earlyRequests;
                    for (StatusBarNotification statusBarNotification : statusBarNotificationArrLightSnoozed) {
                        if (canRestoreChild(statusBarNotification)) {
                            String key = statusBarNotification.getKey();
                            if (hashSet.contains(key) && !hashSet2.contains(key) && unsnoozeOne(iNotificationManagerAsInterface, iNotificationListenerAsInterface, key)) {
                                hashSet2.add(key);
                            }
                        }
                    }
                }
            } catch (Throwable th) {
            }
            if (this.earlyRequests.size() >= this.pending.size() || this.deadlineHit != 0) {
                finishRecovery();
            }
        }
    }

    public boolean safeSummary(StatusBarNotification statusBarNotification) {
        Notification notification;
        if (!statusBarNotification.isClearable() || statusBarNotification.isOngoing() || statusBarNotification.getUid() < 10000 || (notification = statusBarNotification.getNotification()) == null || (notification.flags & 4194) != 0 || notification.fullScreenIntent != null) {
            return false;
        }
        String str = notification.category;
        return ("call".equals(str) || "alarm".equals(str) || "transport".equals(str) || "sys".equals(str) || "service".equals(str) || "err".equals(str) || "navigation".equals(str) || "emergency".equals(str) || "location_sharing".equals(str) || "missed_call".equals(str)) ? false : true;
    }

    public void screenOn() {
        this.queuedLock = 0;
        this.lastLock = 0L;
    }

    public void setObserver(IBinder iBinder) {
        this.statusObserver = iBinder;
    }

    public void setWatchLabel(String str) {
        this.watchLabel = str;
    }

    public void snoozeOne(String str) {
        if (Util.screenOff(this.shellContext) && Util.confirmedLocked(this.shellContext)) {
            try {
                snoozeNotification(str, 30000L);
            } catch (Throwable th) {
            }
        } else {
            HashSet hashSet = this.pending;
            if (hashSet != null) {
                hashSet.remove(str);
            }
        }
    }

    public void startKeyguard() {
        if (this.keyguardWatch == null) {
            if (Build$VERSION.SDK_INT >= 33) {
                try {
                    Context context = this.shellContext;
                    KeyguardManager keyguardManager = (KeyguardManager) context.getSystemService("keyguard");
                    Executor mainExecutor = context.getMainExecutor();
                    KeyguardWatch keyguardWatch = new KeyguardWatch(this);
                    keyguardManager.addKeyguardLockedStateListener(mainExecutor, keyguardWatch);
                    this.keyguardWatch = keyguardWatch;
                    this.keyguardLabel = "Keyguard callback registered; awaiting unlock proof.";
                    return;
                } catch (Throwable th) {
                }
            }
            this.keyguardLabel = "Keyguard callback unavailable; each screen-off remains eligible.";
        }
    }

    public void startRestore(String str) {
        if (Util.callActive(this.shellContext) || !Util.screenOff(this.shellContext) || !Util.confirmedLocked(this.shellContext)) {
            this.queuedLock = 0;
            return;
        }
        this.startGeneration = this.unlockGeneration;
        this.lastSource = str;
        this.activeBefore = 0;
        this.pending = new HashSet();
        this.phase = 0;
        this.earlyRequests = new HashSet();
        this.reposted = new HashSet();
        this.acknowledged = new HashSet();
        this.batchStartElapsed = SystemClock.elapsedRealtime();
        this.verificationRetry = 0;
        this.rounds = 0;
        this.deadlineHit = 0;
        this.silentSummaries = 0;
        this.groupsSkipped = 0;
        this.summaryFailures = 0;
        this.audibleKeys = new HashSet();
        this.batchStartMillis = System.currentTimeMillis();
        this.status = "Lock detected: " + str + "; selecting eligible notifications...";
        try {
            StatusBarNotification[] activeNotifications = getActiveNotifications(1);
            if (activeNotifications != null) {
                int length = activeNotifications.length;
                this.activeBefore = length;
                prepareGroups(activeNotifications);
                int i = 0;
                for (int i2 = 0; i2 < length && i < 100; i2++) {
                    StatusBarNotification statusBarNotification = activeNotifications[i2];
                    if (eligible(statusBarNotification) && allowGroup(statusBarNotification)) {
                        String key = statusBarNotification.getKey();
                        if (this.pending.add(key)) {
                            if (i == 0) {
                                beginRecovery();
                            }
                            snoozeOne(key);
                            i++;
                        }
                    }
                }
            }
        } catch (Throwable th) {
        }
        if (this.phase == 0) {
            verify();
        }
    }

    public void startWatch() {
        if (this.watcher == null) {
            ScreenWatch screenWatch = new ScreenWatch(this, this.shellContext, this.handler);
            this.watcher = screenWatch;
            screenWatch.start();
        }
    }

    public void takeWake() {
        try {
            PowerManager$WakeLock powerManager$WakeLockNewWakeLock = ((PowerManager) this.shellContext.getSystemService("power")).newWakeLock(1, "LockScreenNotificationFix:Restore");
            this.wakeLock = powerManager$WakeLockNewWakeLock;
            powerManager$WakeLockNewWakeLock.acquire(10000L);
        } catch (Throwable th) {
        }
    }

    public boolean unsnoozeOne(INotificationManager iNotificationManager, INotificationListener iNotificationListener, String str) {
        try {
            iNotificationManager.unsnoozeNotificationFromSystemListener(iNotificationListener, str);
            return true;
        } catch (Throwable th) {
            return false;
        }
    }

    public void verify() {
        int i = 0;
        HashSet hashSet = this.pending;
        int size = hashSet.size();
        if (size != 0) {
            try {
                StatusBarNotification[] activeNotifications = getActiveNotifications((String[]) hashSet.toArray(new String[size]), 1);
                if (activeNotifications != null) {
                    for (StatusBarNotification statusBarNotification : activeNotifications) {
                        if (hashSet.contains(statusBarNotification.getKey())) {
                            i++;
                        }
                    }
                }
            } catch (Throwable th) {
            }
        }
        if (i != size && this.verificationRetry == 0) {
            this.verificationRetry = 1;
            if (retryMissing()) {
                this.phase = 1;
                this.deadlineHit = 1;
                run();
                return;
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Lock #");
        sb.append(this.lockCount);
        sb.append(" (");
        sb.append(this.lastSource);
        sb.append("): ");
        sb.append(this.activeBefore);
        sb.append(" active before; ");
        sb.append(size);
        sb.append(" eligible; ");
        sb.append(this.earlyRequests.size());
        sb.append(" early restore calls; ");
        sb.append(i);
        sb.append(" original keys active.\nSilent group summaries: ");
        sb.append(this.silentSummaries);
        sb.append("; groups skipped for safety: ");
        sb.append(this.groupsSkipped);
        sb.append("; summary restore failures: ");
        sb.append(this.summaryFailures);
        sb.append("\nFresh audible ranking events: ");
        sb.append(this.audibleKeys.size());
        sb.append("\nRestore time: ");
        sb.append(SystemClock.elapsedRealtime() - this.batchStartElapsed);
        sb.append(" ms");
        if (i != size) {
            sb.append(" Some may return by timed fallback or have been dismissed.");
        }
        if (size != 0 && i == size && this.earlyRequests.size() == size && this.unlockGeneration == this.startGeneration) {
            this.restoredSession = 1;
        }
        this.status = sb.toString();
        this.phase = 0;
        this.pending = null;
        this.earlyRequests = null;
        this.reposted = null;
        this.activeGroupSummaries = null;
        this.blockedGroups = null;
        this.ownedSummaryCandidates = null;
        this.deferredGroups = null;
        this.audibleKeys = null;
        this.acknowledged = null;
        this.deadline = null;
        release();
        reply();
        if (this.shutdownRequested != 0) {
            finishStop();
        } else {
            resumeQueued();
        }
    }
}
