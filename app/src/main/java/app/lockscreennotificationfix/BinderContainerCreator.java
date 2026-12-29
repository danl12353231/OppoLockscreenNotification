package app.lockscreennotificationfix;

import android.os.Parcel;
import android.os.Parcelable$Creator;
import moe.shizuku.api.BinderContainer;

/* loaded from: classes.dex */
public class BinderContainerCreator implements Parcelable$Creator {
    @Override // android.os.Parcelable$Creator
    public Object createFromParcel(Parcel parcel) {
        return new BinderContainer(parcel.readStrongBinder());
    }

    @Override // android.os.Parcelable$Creator
    public Object[] newArray(int i) {
        return new BinderContainer[i];
    }
}
