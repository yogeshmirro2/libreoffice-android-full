package org.libreoffice.desktop.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Loads official LibreOffice desktop Colibre icons (cmd/32/*.png and others)
 * directly from assets/share/config/images_colibre.zip — 100% offline.
 */
public final class ColibreIcons {
    private static final String ZIP_ASSET = "share/config/images_colibre.zip";
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(160);
    private static ZipFile zipFile;
    private static boolean initAttempted = false;

    private ColibreIcons() {}

    private static synchronized ZipFile ensureZip(Context context) {
        if (zipFile != null) return zipFile;
        if (initAttempted) return null;
        initAttempted = true;
        try {
            File localZip = new File(context.getFilesDir(), "images_colibre.zip");
            if (!localZip.exists() || localZip.length() < 100_000) {
                try (InputStream in = context.getAssets().open(ZIP_ASSET);
                     FileOutputStream out = new FileOutputStream(localZip)) {
                    byte[] buf = new byte[32768];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                    }
                    out.flush();
                }
            }
            zipFile = new ZipFile(localZip);
            CrashLogger.log("ICONS", "Loaded Colibre icon pack: " + zipFile.size() + " icons.");
        } catch (Exception e) {
            CrashLogger.error("ICONS", "Failed opening images_colibre.zip", e);
            zipFile = null;
        }
        return zipFile;
    }

    /**
     * Load an icon from cmd/32/<name>.png (or any full zip entry path if it contains '/').
     */
    public static Drawable get(Context context, String iconName) {
        if (iconName == null || iconName.isEmpty()) return null;
        String entryPath = iconName.contains("/") ? iconName : "cmd/32/" + iconName + ".png";
        Bitmap cached = CACHE.get(entryPath);
        if (cached != null && !cached.isRecycled()) {
            return new BitmapDrawable(context.getResources(), cached);
        }
        ZipFile zf = ensureZip(context);
        if (zf == null) return null;
        try {
            ZipEntry entry = zf.getEntry(entryPath);
            if (entry == null) return null;
            try (InputStream in = zf.getInputStream(entry)) {
                Bitmap bmp = BitmapFactory.decodeStream(in);
                if (bmp != null) {
                    CACHE.put(entryPath, bmp);
                    return new BitmapDrawable(context.getResources(), bmp);
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
