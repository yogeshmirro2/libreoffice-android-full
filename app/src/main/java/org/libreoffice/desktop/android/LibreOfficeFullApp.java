package org.libreoffice.desktop.android;

import android.app.Application;

public class LibreOfficeFullApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        CrashLogger.install(this);
        CrashLogger.log("APP", "LibreOffice Android Full started (API "
                + android.os.Build.VERSION.SDK_INT + ", " + android.os.Build.SUPPORTED_ABIS[0] + ")");
    }
}
