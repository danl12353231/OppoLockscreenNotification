package app.lockscreennotificationfix;

import android.os.Parcel;
import moe.shizuku.api.BinderContainer;

public class BinderContainerCreator implements android.os.Parcelable.Creator {
    @Override
    public Object createFromParcel(Parcel parcel) {
        return new BinderContainer(parcel.readStrongBinder());
    }

    @Override
    public Object[] newArray(int i) {
        return new BinderContainer[i];
    }
}

