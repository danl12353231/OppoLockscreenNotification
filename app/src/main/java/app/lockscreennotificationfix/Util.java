package app.lockscreennotificationfix;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.PowerManager;
import android.service.notification.NotificationListenerService;
import android.telecom.TelecomManager;
import java.util.UUID;

/* loaded from: classes.dex */
public class Util {
    public static boolean callActive(Context context) {
        if (context == null) {
            return false;
        }
        try {
            AudioManager audioManager = (AudioManager) context.getSystemService("audio");
            if (audioManager != null) {
                if (audioManager.getMode() > 0) {
                    return true;
                }
            }
        } catch (Throwable th) {
        }
        try {
            TelecomManager telecomManager = (TelecomManager) context.getSystemService("telecom");
            if (telecomManager != null) {
                return telecomManager.isInCall();
            }
            return false;
        } catch (Throwable th2) {
            return false;
        }
    }

    public static boolean confirmedLocked(Context context) {
        if (context == null) {
            return false;
        }
        try {
            return locked(context);
        } catch (Throwable th) {
            return false;
        }
    }

    public static boolean enabled(Context context) {
        return context.getSharedPreferences("settings", 0).getBoolean("enabled", false);
    }

    public static void lightCallbacks(NotificationListenerService notificationListenerService) {
        try {
            notificationListenerService.setOnNotificationPostedTrim(1);
        } catch (Throwable th) {
        }
    }

    public static boolean locked(Context context) {
        return ((KeyguardManager) context.getSystemService("keyguard")).isKeyguardLocked();
    }

    public static void request(Context context, String str) {
        ShizukuClient.request(context, str);
    }

    public static boolean screenOff(Context context) {
        if (context == null) {
            return false;
        }
        try {
            PowerManager powerManager = (PowerManager) context.getSystemService("power");
            if (powerManager != null) {
                return !powerManager.isInteractive();
            }
            return false;
        } catch (Throwable th) {
            return false;
        }
    }

    public static void setEnabled(Context context, boolean z) {
        context.getSharedPreferences("settings", 0).edit().putBoolean("enabled", z).apply();
    }

    public static String token(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences("settings", 0);
        String string = sharedPreferences.getString("token", "");
        if (!string.isEmpty()) {
            return string;
        }
        String string2 = UUID.randomUUID().toString();
        sharedPreferences.edit().putString("token", string2).apply();
        return string2;
    }
}
