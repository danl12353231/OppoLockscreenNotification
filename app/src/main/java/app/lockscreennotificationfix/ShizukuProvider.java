package app.lockscreennotificationfix;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcelable;
import moe.shizuku.api.BinderContainer;

/* loaded from: classes.dex */
public class ShizukuProvider extends ContentProvider {
    @Override // android.content.ContentProvider
    public Bundle call(String str, String str2, Bundle bundle) {
        IBinder iBinder;
        int callingUid = Binder.getCallingUid();
        if ((callingUid != 2000 && callingUid != 0) || !"sendBinder".equals(str) || bundle == null) {
            return null;
        }
        bundle.setClassLoader(getContext().getClassLoader());
        Parcelable parcelable = bundle.getParcelable("moe.shizuku.privileged.api.intent.extra.BINDER");
        if (parcelable == null || (iBinder = ((BinderContainer) parcelable).binder) == null) {
            return null;
        }
        ShizukuClient.schedule(iBinder);
        return new Bundle();
    }

    @Override // android.content.ContentProvider
    public int delete(Uri uri, String str, String[] strArr) {
        return 0;
    }

    @Override // android.content.ContentProvider
    public String getType(Uri uri) {
        return null;
    }

    @Override // android.content.ContentProvider
    public Uri insert(Uri uri, ContentValues contentValues) {
        return null;
    }

    @Override // android.content.ContentProvider
    public boolean onCreate() {
        ShizukuClient.init(getContext());
        return true;
    }

    @Override // android.content.ContentProvider
    public Cursor query(Uri uri, String[] strArr, String str, String[] strArr2, String str2) {
        return null;
    }

    @Override // android.content.ContentProvider
    public int update(Uri uri, ContentValues contentValues, String str, String[] strArr) {
        return 0;
    }
}
