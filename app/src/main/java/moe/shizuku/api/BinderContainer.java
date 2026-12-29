package moe.shizuku.api;

import android.os.IBinder;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.Parcelable$Creator;
import app.lockscreennotificationfix.BinderContainerCreator;

/* loaded from: classes.dex */
public class BinderContainer implements Parcelable {
    public static final Parcelable$Creator CREATOR = new BinderContainerCreator();
    public IBinder binder;

    public BinderContainer(IBinder iBinder) {
        this.binder = iBinder;
    }

    @Override // android.os.Parcelable
    public int describeContents() {
        return 0;
    }

    @Override // android.os.Parcelable
    public void writeToParcel(Parcel parcel, int i) {
        parcel.writeStrongBinder(this.binder);
    }
}
