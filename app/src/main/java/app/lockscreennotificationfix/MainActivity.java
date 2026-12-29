package app.lockscreennotificationfix;

import android.app.Activity;
import android.app.AlertDialog$Builder;
import android.content.DialogInterface$OnClickListener;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.TypedValue;
import android.view.View;
import android.view.View$OnClickListener;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.LinearLayout$LayoutParams;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/* loaded from: classes.dex */
public class MainActivity extends Activity implements View$OnClickListener, Runnable {
    public static volatile MainActivity visible;
    private Button accessButton;
    private Button batteryButton;
    private TextView batteryView;
    private Button connectButton;
    private Handler handler;
    private Button openButton;
    private TextView setupView;
    private TextView statusView;
    private Button stopButton;
    private Button toggleButton;
    private TextView triggerView;

    public static boolean bridgeReady() {
        String str = LockListener.bridgeStatus;
        if (str != null) {
            return str.startsWith("Ready\n");
        }
        return false;
    }

    public static void notifyUi() {
        if (visible != null) {
            new Handler(Looper.getMainLooper()).post(new UiRefresh());
        }
    }

    public Button addButton(LinearLayout linearLayout, CharSequence charSequence, int i) {
        int i2;
        int i3;
        Button button = new Button(this);
        button.setText(charSequence);
        button.setId(i);
        button.setOnClickListener(this);
        button.setAllCaps(false);
        button.setTextSize(15);
        GradientDrawable gradientDrawable = new GradientDrawable();
        if (i == 10) {
            i2 = -15377589;
            i3 = -1;
        } else {
            i2 = -1182736;
            i3 = -15377589;
        }
        gradientDrawable.setColor(i2);
        button.setTextColor(i3);
        gradientDrawable.setCornerRadius(dp(12));
        button.setBackground(gradientDrawable);
        button.setMinimumHeight(dp(48));
        LinearLayout$LayoutParams linearLayout$LayoutParams = new LinearLayout$LayoutParams(-1, -2);
        linearLayout$LayoutParams.setMargins(0, dp(5), 0, 0);
        linearLayout.addView(button, linearLayout$LayoutParams);
        return button;
    }

    public TextView addText(LinearLayout linearLayout, CharSequence charSequence, int i, int i2) {
        TextView textView = new TextView(this);
        textView.setText(charSequence);
        textView.setTextSize(i);
        textView.setTextColor(i2);
        if (i >= 18) {
            textView.setTypeface(Typeface.DEFAULT_BOLD);
        }
        int iDp = dp(3);
        textView.setPadding(0, iDp, 0, iDp);
        linearLayout.addView(textView);
        return textView;
    }

    public LinearLayout card(LinearLayout linearLayout, int i) {
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(1);
        int iDp = dp(16);
        linearLayout2.setPadding(iDp, iDp, iDp, iDp);
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(i);
        gradientDrawable.setCornerRadius(dp(20));
        linearLayout2.setBackground(gradientDrawable);
        LinearLayout$LayoutParams linearLayout$LayoutParams = new LinearLayout$LayoutParams(-1, -2);
        linearLayout$LayoutParams.setMargins(0, 0, 0, dp(10));
        linearLayout.addView(linearLayout2, linearLayout$LayoutParams);
        return linearLayout2;
    }

    public void dialog(String str, String str2) {
        AlertDialog$Builder alertDialog$Builder = new AlertDialog$Builder(this);
        alertDialog$Builder.setTitle(str);
        alertDialog$Builder.setMessage(str2);
        alertDialog$Builder.setPositiveButton("Close", (DialogInterface$OnClickListener) null);
        alertDialog$Builder.show();
    }

    public int dp(int i) {
        return (int) TypedValue.applyDimension(1, i, getResources().getDisplayMetrics());
    }

    @Override // android.view.View$OnClickListener
    public void onClick(View view) {
        boolean z;
        Intent intent;
        String str;
        int id = view.getId();
        if (id == 10) {
            if (Util.enabled(this)) {
                z = false;
            } else {
                ShizukuClient.setWanted(this, true);
                z = true;
            }
            Util.setEnabled(this, z);
            ShizukuClient.ensure(this, false);
            refresh();
            return;
        }
        if (id == 11) {
            intent = new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS");
        } else {
            if (id == 12) {
                ShizukuClient.setWanted(this, true);
                ShizukuClient.ensure(this, true);
                refresh();
                return;
            }
            if (id == 13) {
                Util.request(this, "ping");
                refresh();
                String str2 = LockListener.bridgeStatus;
                if (str2 == null) {
                    str2 = "Shizuku not connected.";
                }
                dialog("Diagnostics", str2);
                return;
            }
            if (id == 14) {
                Util.setEnabled(this, false);
                Util.request(this, "stop");
                refresh();
                return;
            }
            if (id == 15) {
                str = "android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS";
            } else {
                if (id != 16) {
                    if (id == 17) {
                        ShizukuClient.openManager(this);
                        return;
                    } else {
                        if (id != 18) {
                            return;
                        }
                        dialog("Setup help", "1. Allow notification access in Settings. If blocked, open App info > three-dot menu > Allow restricted settings.\n\n2. Start Shizuku, tap Connect and grant permission. After reboot, start Shizuku again.\n\n3. Allow unrestricted battery use. In ColorOS App settings, allow background activity and auto-launch if available.\n\nEnable the fix and lock your phone. Protected notifications are skipped. Watch alerts cannot be guaranteed.");
                        return;
                    }
                }
                str = "android.settings.APPLICATION_DETAILS_SETTINGS";
            }
            intent = new Intent(str);
            intent.setData(Uri.parse("package:app.lockscreennotificationfix"));
        }
        try {
            startActivity(intent);
        } catch (Throwable th) {
            Toast.makeText(this, "Open this setting manually in Android Settings.", 1).show();
        }
    }

    @Override // android.app.Activity
    public void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        int iDp = dp(18);
        linearLayout.setPadding(iDp, iDp, iDp, iDp);
        linearLayout.setBackgroundColor(-920078);
        Window window = getWindow();
        window.setStatusBarColor(-920078);
        window.setNavigationBarColor(-920078);
        window.getDecorView().setSystemUiVisibility(8208);
        addText(linearLayout, "Lock screen fix", 28, -15323353);
        addText(linearLayout, "Keep older notifications visible.", 14, -11378085);
        LinearLayout linearLayoutCard = card(linearLayout, -1839385);
        this.statusView = addText(linearLayoutCard, "Checking…", 23, -15377589);
        this.toggleButton = addButton(linearLayoutCard, "Enable", 10);
        addText(linearLayout, "Setup", 18, -15323353);
        LinearLayout linearLayoutCard2 = card(linearLayout, -1);
        addText(linearLayoutCard2, "Notification access", 18, -15323353);
        this.triggerView = addText(linearLayoutCard2, "Not connected", 14, -11378085);
        this.accessButton = addButton(linearLayoutCard2, "Manage notification access", 11);
        LinearLayout linearLayoutCard3 = card(linearLayout, -1);
        addText(linearLayoutCard3, "Shizuku", 18, -15323353);
        this.setupView = addText(linearLayoutCard3, "Not connected", 14, -11378085);
        this.connectButton = addButton(linearLayoutCard3, "Connect", 12);
        this.openButton = addButton(linearLayoutCard3, "Open Shizuku", 17);
        this.stopButton = addButton(linearLayoutCard3, "Disconnect", 14);
        LinearLayout linearLayoutCard4 = card(linearLayout, -1);
        addText(linearLayoutCard4, "Battery", 18, -15323353);
        this.batteryView = addText(linearLayoutCard4, "Checking…", 14, -11378085);
        this.batteryButton = addButton(linearLayoutCard4, "Allow unrestricted battery use", 15);
        addButton(linearLayoutCard4, "App settings", 16);
        addButton(linearLayout, "Setup help", 18);
        addButton(linearLayout, "Diagnostics", 13);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(linearLayout);
        setContentView(scrollView);
        refresh();
    }

    @Override // android.app.Activity
    public void onPause() {
        super.onPause();
        visible = null;
    }

    @Override // android.app.Activity
    public void onResume() {
        super.onResume();
        visible = this;
        Util.request(this, "ping");
        refresh();
    }

    public void refresh() {
        String str;
        int i;
        int i2;
        String str2;
        int i3;
        int i4 = LockListener.connected;
        boolean zBridgeReady = bridgeReady();
        boolean zEnabled = Util.enabled(this);
        this.statusView.setText(zEnabled ? (i4 == 0 || !zBridgeReady) ? "Setup required" : "Active" : "Paused");
        this.toggleButton.setText(zEnabled ? "Pause fix" : "Enable fix");
        this.triggerView.setText(i4 != 0 ? "Allowed" : "Permission required");
        if (zBridgeReady) {
            str = "Connected";
            i = 8;
            i2 = 0;
        } else {
            str = LockListener.bridgeStatus;
            if (str == null) {
                str = "Not connected";
            } else if (str.startsWith("Starting\n")) {
                str = "Starting service…";
            }
            i = 0;
            i2 = 8;
        }
        this.setupView.setText(str);
        this.connectButton.setVisibility(i);
        this.openButton.setVisibility(i);
        this.stopButton.setVisibility(i2);
        if (((PowerManager) getSystemService("power")).isIgnoringBatteryOptimizations("app.lockscreennotificationfix")) {
            str2 = "Unrestricted";
            i3 = 8;
        } else {
            str2 = "Optimisation enabled";
            i3 = 0;
        }
        this.batteryView.setText(str2);
        this.batteryButton.setVisibility(i3);
    }

    @Override // java.lang.Runnable
    public void run() {
        refresh();
    }
}
