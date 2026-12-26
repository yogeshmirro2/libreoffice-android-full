package org.libreoffice.desktop.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class AssetUnpacker {
    private static final String PREFS = "lo_full_prefs";
    private static final String KEY_EXTRACTED_VER = "assets_extracted_version";

    private AssetUnpacker() {}

    public static synchronized boolean ensureUnpacked(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int currentVer = BuildConfigVersion.getVersionCode(context);
        String dataDir = context.getApplicationInfo().dataDir;
        File sofficerc = new File(dataDir, "program/sofficerc");
        if (prefs.getInt(KEY_EXTRACTED_VER, -1) == currentVer && sofficerc.exists()) {
            return true;
        }
        CrashLogger.log("ASSETS", "Unpacking LibreOffice runtime assets to " + dataDir);
        boolean ok = copyTree(context.getAssets(), "unpack", dataDir);
        if (ok) {
            prefs.edit().putInt(KEY_EXTRACTED_VER, currentVer).apply();
            CrashLogger.log("ASSETS", "Assets unpacked successfully.");
        } else {
            CrashLogger.log("ASSETS", "Assets unpacking completed with errors!");
        }
        return ok;
    }

    private static boolean copyTree(AssetManager am, String assetPath, String targetPath) {
        try {
            String[] children = am.list(assetPath);
            if (children == null || children.length == 0) {
                return copyFile(am, assetPath, targetPath);
            }
            File dir = new File(targetPath);
            if (!dir.exists() && !dir.mkdirs()) {
                CrashLogger.log("ASSETS", "Failed to create dir: " + targetPath);
                return false;
            }
            boolean ok = true;
            for (String child : children) {
                ok &= copyTree(am, assetPath + "/" + child, targetPath + "/" + child);
            }
            return ok;
        } catch (IOException e) {
            CrashLogger.error("ASSETS", "Error listing asset: " + assetPath, e);
            return false;
        }
    }

    private static boolean copyFile(AssetManager am, String assetPath, String targetPath) {
        File outFile = new File(targetPath);
        File parent = outFile.getParentFile();
        if (parent != null && !parent.exists()) {
            //noinspection ResultOfMethodCallIgnored
            parent.mkdirs();
        }
        try (InputStream in = am.open(assetPath);
             OutputStream out = new FileOutputStream(outFile)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
            return true;
        } catch (IOException e) {
            CrashLogger.error("ASSETS", "Failed copying " + assetPath + " -> " + targetPath, e);
            return false;
        }
    }

    private static final class BuildConfigVersion {
        static int getVersionCode(Context ctx) {
            try {
                return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionCode;
            } catch (Exception e) {
                return 1;
            }
        }
    }
}
