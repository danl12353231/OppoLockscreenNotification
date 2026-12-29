package app.lockscreennotificationfix;

/* loaded from: classes.dex */
public class UiRefresh implements Runnable {
    @Override // java.lang.Runnable
    public void run() {
        MainActivity mainActivity = MainActivity.visible;
        if (mainActivity != null) {
            mainActivity.refresh();
        }
    }
}
