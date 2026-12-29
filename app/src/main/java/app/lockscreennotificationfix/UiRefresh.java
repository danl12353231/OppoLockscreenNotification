package app.lockscreennotificationfix;

public class UiRefresh implements Runnable {
    @Override
    public void run() {
        MainActivity mainActivity = MainActivity.visible;
        if (mainActivity != null) {
            mainActivity.refresh();
        }
    }
}

