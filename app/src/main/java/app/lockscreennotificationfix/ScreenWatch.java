package app.lockscreennotificationfix;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.PowerManager;
import android.view.Display;

public class ScreenWatch implements android.hardware.display.DisplayManager.DisplayListener {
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

    @Override
    public void onDisplayAdded(int i) {
    }

    @Override
    public void onDisplayChanged(int i) {
        if (i == 0) {
            sample();
        }
    }

    @Override
    public void onDisplayRemoved(int i) {
    }

    public void sample() {
        try {
            Display display = this.displayManager == null ? null : this.displayManager.getDisplay(0);
            int state = display == null ? Display.STATE_UNKNOWN : display.getState();
            int i;
            if (state == Display.STATE_ON) {
                i = 1;
            } else if (state == Display.STATE_OFF || state == Display.STATE_DOZE
                    || state == Display.STATE_DOZE_SUSPEND || state == Display.STATE_ON_SUSPEND) {
                i = 0;
            } else {
                i = ((PowerManager) this.context.getSystemService("power")).isInteractive() ? 1 : 0;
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
        String label = "Event-driven: app screen broadcast (display callback unavailable)";
        try {
            this.displayManager = (DisplayManager) this.context.getSystemService("display");
            try {
                this.displayManager.registerDisplayListener(this, this.handler, 16L);
                label = "Event-driven: display power-state events + screen broadcast; no polling";
            } catch (Throwable unavailable) {
                this.displayManager.registerDisplayListener(this, this.handler);
                label = "Event-driven: general display events + screen broadcast; no polling";
            }
        } catch (Throwable unavailable) {
            // The notification listener's screen broadcast remains the fallback.
        }
        this.worker.setWatchLabel(label);
        sample();
    }
}
