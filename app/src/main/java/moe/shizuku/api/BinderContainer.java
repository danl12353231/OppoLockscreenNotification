package moe.shizuku.api;

import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;
import app.lockscreennotificationfix.BinderContainerCreator;

public class BinderContainer implements Parcelable {
    public static final android.os.Parcelable.Creator CREATOR = new BinderContainerCreator();
    public IBinder binder;

    public BinderContainer(IBinder iBinder) {
        this.binder = iBinder;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel parcel, int i) {
        parcel.writeStrongBinder(this.binder);
    }
}

