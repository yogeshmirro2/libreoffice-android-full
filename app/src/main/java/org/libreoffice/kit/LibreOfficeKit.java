package org.libreoffice.kit;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.res.AssetManager;
import android.util.Log;

import java.nio.ByteBuffer;

public final class LibreOfficeKit {
    private static final String LOGTAG = "LibreOfficeKit";
    private static AssetManager mgr;
    static boolean initializeDone = false;

    private LibreOfficeKit() {}

    public static void initializeLibrary() {
        NativeLibLoader.load();
    }

    public static native void putenv(String string);
    public static native void redirectStdio(boolean state);
    private static native boolean initializeNative(String dataDir, String cacheDir, String apkFile, AssetManager assetManager);
    public static native ByteBuffer getLibreOfficeKitHandle();

    public static synchronized void init(Activity activity) {
        initContext(activity);
    }

    public static synchronized void initContext(Context context) {
        if (initializeDone) {
            return;
        }
        initializeLibrary();
        ApplicationInfo info = context.getApplicationInfo();
        String dataDir = info.dataDir;
        String cacheDir = context.getCacheDir().getAbsolutePath();
        String apkFile = info.sourceDir;
        mgr = context.getAssets();

        Log.i(LOGTAG, "Initializing LibreOfficeKit, dataDir=" + dataDir + ", cacheDir=" + cacheDir);
        boolean ok = initializeNative(dataDir, cacheDir, apkFile, mgr);
        Log.i(LOGTAG, "initializeNative returned " + ok);
        initializeDone = ok;
    }

    public static boolean isInitialized() {
        return initializeDone;
    }
}
