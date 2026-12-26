package org.libreoffice.desktop.android;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Locale;

public final class FileHelper {
    private FileHelper() {}

    public static String getDisplayName(Context context, Uri uri) {
        if ("file".equals(uri.getScheme())) {
            String path = uri.getPath();
            if (path != null) return new File(path).getName();
        }
        try (Cursor c = context.getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) {
                    String n = c.getString(idx);
                    if (n != null && !n.trim().isEmpty()) return n;
                }
            }
        } catch (Exception ignored) {
        }
        String last = uri.getLastPathSegment();
        return last != null ? last : "Document";
    }

    public static String getExtension(String name) {
        if (name == null) return "";
        int dot = name.lastIndexOf('.');
        if (dot < 0 || dot == name.length() - 1) return "";
        return name.substring(dot + 1).toLowerCase(Locale.US);
    }

    public static String guessExtension(Context context, Uri uri, String displayName) {
        String ext = getExtension(displayName);
        if (!ext.isEmpty()) return ext;
        String mime = context.getContentResolver().getType(uri);
        if (mime != null) {
            switch (mime) {
                case "application/vnd.oasis.opendocument.text": return "odt";
                case "application/vnd.oasis.opendocument.spreadsheet": return "ods";
                case "application/vnd.oasis.opendocument.presentation": return "odp";
                case "application/vnd.oasis.opendocument.graphics": return "odg";
                case "application/vnd.oasis.opendocument.formula": return "odf";
                case "application/vnd.openxmlformats-officedocument.wordprocessingml.document": return "docx";
                case "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet": return "xlsx";
                case "application/vnd.openxmlformats-officedocument.presentationml.presentation": return "pptx";
                case "application/msword": return "doc";
                case "application/vnd.ms-excel": return "xls";
                case "application/vnd.ms-powerpoint": return "ppt";
                case "text/csv":
                case "text/comma-separated-values": return "csv";
                case "application/pdf": return "pdf";
                case "application/rtf":
                case "text/rtf": return "rtf";
                case "text/plain": return "txt";
                case "image/svg+xml": return "svg";
            }
            String guessed = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if (guessed != null && !guessed.isEmpty()) return guessed;
        }
        return "odt";
    }

    public static File copyUriToCache(Context context, Uri uri, String ext) throws IOException {
        File dir = new File(context.getCacheDir(), "docs");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        String safeExt = (ext == null || ext.isEmpty()) ? "odt" : ext;
        File outFile = File.createTempFile("doc_", "." + safeExt, dir);
        ContentResolver cr = context.getContentResolver();
        try (InputStream in = cr.openInputStream(uri);
             OutputStream out = new FileOutputStream(outFile)) {
            if (in == null) throw new IOException("Unable to open stream for " + uri);
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
        return outFile;
    }

    public static File copyTemplateToFiles(Context context, String ext, String baseName) throws IOException {
        String templateAsset = "templates/blank." + ext;
        // For docx/xlsx/pptx, start from matching ODF template and convert on save
        if ("docx".equals(ext)) templateAsset = "templates/blank.odt";
        else if ("xlsx".equals(ext)) templateAsset = "templates/blank.ods";
        else if ("pptx".equals(ext)) templateAsset = "templates/blank.odp";

        File dir = new File(context.getFilesDir(), "documents");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        String targetExt = ("docx".equals(ext) || "xlsx".equals(ext) || "pptx".equals(ext))
                ? templateAsset.substring(templateAsset.lastIndexOf('.') + 1)
                : ext;
        File outFile = new File(dir, baseName + "_" + System.currentTimeMillis() + "." + targetExt);
        try (InputStream in = context.getAssets().open(templateAsset);
             OutputStream out = new FileOutputStream(outFile)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
        return outFile;
    }

    public static void copyFileToUri(Context context, File src, Uri dest) throws IOException {
        try (InputStream in = new FileInputStream(src);
             OutputStream out = context.getContentResolver().openOutputStream(dest, "wt")) {
            if (out == null) throw new IOException("Unable to write to " + dest);
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
    }

    public static String mimeForExt(String ext) {
        if (ext == null) return "*/*";
        switch (ext.toLowerCase(Locale.US)) {
            case "odt": return "application/vnd.oasis.opendocument.text";
            case "docx": return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "doc": return "application/msword";
            case "rtf": return "application/rtf";
            case "txt": return "text/plain";
            case "ods": return "application/vnd.oasis.opendocument.spreadsheet";
            case "xlsx": return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "xls": return "application/vnd.ms-excel";
            case "csv": return "text/csv";
            case "odp": return "application/vnd.oasis.opendocument.presentation";
            case "pptx": return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
            case "ppt": return "application/vnd.ms-powerpoint";
            case "odg": return "application/vnd.oasis.opendocument.graphics";
            case "odf": return "application/vnd.oasis.opendocument.formula";
            case "pdf": return "application/pdf";
            case "svg": return "image/svg+xml";
            default: return "application/octet-stream";
        }
    }
}
