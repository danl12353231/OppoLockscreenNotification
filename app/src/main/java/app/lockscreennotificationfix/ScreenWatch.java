package app.lockscreennotificationfix;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.hardware.display.DisplayManager$DisplayListener;
import android.os.Handler;
import android.os.PowerManager;
import android.view.Display;

/* loaded from: classes.dex */
public class ScreenWatch implements DisplayManager$DisplayListener {
    private Context context;
    private DisplayManager displayManager;
    private Handler handler;
    private int screenState = -1;
    private RestoreWorker worker;

    public ScreenWatch(RestoreWorker restoreWorker, Context context, Handler handler) {
        this.worker = restoreWorker;
        this.context = context;
        this.handler = handler;
    }

    public void appOff() {
        this.screenState = 0;
    }

    public void appOn() {
        if (this.screenState != 1) {
            this.screenState = 1;
            this.worker.screenOn();
        }
    }

    @Override // android.hardware.display.DisplayManager$DisplayListener
    public void onDisplayAdded(int i) {
    }

    @Override // android.hardware.display.DisplayManager$DisplayListener
    public void onDisplayChanged(int i) {
        if (i == 0) {
            sample();
        }
    }

    @Override // android.hardware.display.DisplayManager$DisplayListener
    public void onDisplayRemoved(int i) {
    }

    /* JADX WARN: Removed duplicated region for block: B:16:0x001e A[Catch: all -> 0x004c, TryCatch #0 {all -> 0x004c, blocks: (B:2:0x0000, B:4:0x0004, B:6:0x000b, B:20:0x0032, B:23:0x003a, B:26:0x0044, B:16:0x001e), top: B:30:0x0000 }] */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
    */
    public void sample() {
        int i;
        Display display;
        try {
            DisplayManager displayManager = this.displayManager;
            if (displayManager == null || (display = displayManager.getDisplay(0)) == null) {
                i = ((PowerManager) this.context.getSystemService("power")).isInteractive() ? 1 : 0;
            } else {
                int state = display.getState();
                if (state != 2) {
                    if (state != 1 && state != 3 && state != 4 && state != 6) {
                    }
                }
            }
            int i2 = this.screenState;
            this.screenState = i;
            if (i != 0) {
                if (i2 != i) {
                    this.worker.screenOn();
                }
            } else if (i2 == 1) {
                this.worker.lockEvent("Shizuku display transition");
            }
        } catch (Throwable th) {
        }
    }

    public void start() {
        String str;
        try {
            this.displayManager = (DisplayManager) this.context.getSystemService("display");
            try {
                this.displayManager.registerDisplayListener(this, this.handler, 16L);
                str = "Event-driven: display power-state events + screen broadcast; no polling";
            } catch (Throwable th) {
                try {
                    this.displayManager.registerDisplayListener(this, this.handler);
                    str = "Event-driven: general display events + screen broadcast; no polling";
                } catch (Throwable th2) {
                    str = "Event-driven: app screen broadcast (display callback unavailable)";
                    this.worker.setWatchLabel(str);
                    sample();
                }
            }
        } catch (Throwable th3) {
        }
        this.worker.setWatchLabel(str);
        sample();
    }
}
