package org.libreoffice.desktop.android;

import android.content.Context;
import android.os.Build;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class CrashLogger {
    private static final String TAG = "LOFullLog";
    private static final long MAX_LOG_BYTES = 512 * 1024;
    private static File logFile;
    private static File logDir;

    private CrashLogger() {}

    public static synchronized void install(Context context) {
        logDir = new File(context.getFilesDir(), "logs");
        if (!logDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            logDir.mkdirs();
        }
        logFile = new File(logDir, "session.log");
        if (logFile.exists() && logFile.length() > MAX_LOG_BYTES) {
            //noinspection ResultOfMethodCallIgnored
            logFile.delete();
        }

        final Thread.UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            StringWriter sw = new StringWriter();
            throwable.printStackTrace(new PrintWriter(sw));
            String entry = "=== UNCAUGHT EXCEPTION ===\n"
                    + "Device: " + Build.MANUFACTURER + " " + Build.MODEL
                    + " (Android " + Build.VERSION.RELEASE + ", API " + Build.VERSION.SDK_INT + ")\n"
                    + "Thread: " + thread.getName() + "\n"
                    + sw + "\n";
            log("CRASH", entry);
            if (defaultHandler != null) {
                defaultHandler.uncaughtException(thread, throwable);
            }
        });
    }

    public static synchronized void log(String tag, String message) {
        Log.i(TAG + "/" + tag, message);
        if (logFile == null) return;
        try (FileWriter fw = new FileWriter(logFile, true)) {
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date());
            fw.write("[" + ts + "] [" + tag + "] " + message + "\n");
        } catch (Exception ignored) {
        }
    }

    public static synchronized void error(String tag, String message, Throwable t) {
        Log.e(TAG + "/" + tag, message, t);
        StringBuilder sb = new StringBuilder(message);
        if (t != null) {
            StringWriter sw = new StringWriter();
            t.printStackTrace(new PrintWriter(sw));
            sb.append("\n").append(sw);
        }
        log(tag + ":ERR", sb.toString());
    }

    public static File getLogFile() {
        return logFile;
    }

    public static synchronized String readAll() {
        if (logFile == null || !logFile.exists()) {
            return "(No logs recorded yet.)";
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(logFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        } catch (Exception e) {
            return "Failed to read logs: " + e.getMessage();
        }
        return sb.length() == 0 ? "(Log is empty.)" : sb.toString();
    }

    public static synchronized void clear() {
        if (logFile != null && logFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            logFile.delete();
        }
        log("LOG", "Logs cleared by user.");
    }
}
