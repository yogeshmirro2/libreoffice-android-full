package org.libreoffice.kit;

import android.util.Log;

final class NativeLibLoader {
    private static final String LOGTAG = "LONativeLibLoader";
    private static boolean done = false;

    private NativeLibLoader() {}

    // Load dependencies strictly in topological order before liblo-native-code.so
    private static final String[] LIBRARIES = new String[]{
            "c++_shared",
            "nspr4",
            "plc4",
            "plds4",
            "nssutil3",
            "sqlite3",
            "freebl3",
            "softokn3",
            "nss3",
            "nssdbm3",
            "nssckbi",
            "smime3",
            "ssl3",
            "lo-native-code"
    };

    static synchronized void load() {
        if (done) {
            return;
        }
        for (String lib : LIBRARIES) {
            try {
                System.loadLibrary(lib);
            } catch (UnsatisfiedLinkError e) {
                Log.e(LOGTAG, "Failed to load native library lib" + lib + ".so: " + e.getMessage());
                throw e;
            }
        }
        done = true;
        Log.i(LOGTAG, "All " + LIBRARIES.length + " LibreOffice native libraries loaded successfully.");
    }
}
