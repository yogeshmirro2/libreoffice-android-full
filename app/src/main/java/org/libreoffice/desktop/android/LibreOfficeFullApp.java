package org.libreoffice.desktop.android;

import android.app.Application;

public class LibreOfficeFullApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CrashLogger.install(this);
        String abi = (android.os.Build.SUPPORTED_ABIS != null && android.os.Build.SUPPORTED_ABIS.length > 0)
                ? android.os.Build.SUPPORTED_ABIS[0] : "unknown";
        CrashLogger.log("APP", "LibreOffice Android Full started (API "
                + android.os.Build.VERSION.SDK_INT + ", " + abi + ")");
    }
}
