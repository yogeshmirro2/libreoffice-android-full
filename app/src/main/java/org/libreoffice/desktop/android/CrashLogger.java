package org.libreoffice.desktop.android;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Process;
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
    private static final int MAX_CRASH_LOG_TAIL_CHARS = 8000;
    private static File logFile;
    private static File logDir;
    private static Context appContext;
    private static volatile boolean handlingCrash = false;

    private CrashLogger() {}

    public static synchronized void install(Context context) {
        appContext = context.getApplicationContext();
        logDir = new File(appContext.getFilesDir(), "logs");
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
            if (handlingCrash) {
                if (defaultHandler != null) {
                    defaultHandler.uncaughtException(thread, throwable);
                }
                return;
            }
            handlingCrash = true;
            try {
                StringWriter sw = new StringWriter();
                throwable.printStackTrace(new PrintWriter(sw));
                String trace = sw.toString();
                String summary = throwable.getClass().getSimpleName()
                        + (throwable.getMessage() != null && !throwable.getMessage().isEmpty()
                        ? ": " + throwable.getMessage() : "")
                        + "\nThread: " + thread.getName();
                String entry = "=== UNCAUGHT EXCEPTION ===\n"
                        + "Device: " + Build.MANUFACTURER + " " + Build.MODEL
                        + " (Android " + Build.VERSION.RELEASE + ", API " + Build.VERSION.SDK_INT + ")\n"
                        + "Thread: " + thread.getName() + "\n"
                        + trace + "\n";
                log("CRASH", entry);

                String recentLog = readTail(MAX_CRASH_LOG_TAIL_CHARS);
                String details = trace + "\n--- Recent Session Log ---\n" + recentLog;

                if (appContext != null) {
                    Intent i = new Intent(appContext, CrashActivity.class);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    i.putExtra(CrashActivity.EXTRA_ERROR_TITLE, "App Crash Detected");
                    i.putExtra(CrashActivity.EXTRA_ERROR_SUMMARY, summary);
                    i.putExtra(CrashActivity.EXTRA_ERROR_DETAILS, details);
                    appContext.startActivity(i);
                }
            } catch (Throwable inner) {
                Log.e(TAG, "Failed launching CrashActivity", inner);
                if (defaultHandler != null) {
                    defaultHandler.uncaughtException(thread, throwable);
                }
                return;
            }
            try {
                Thread.sleep(300L);
            } catch (InterruptedException ignored) {
            }
            Process.killProcess(Process.myPid());
            System.exit(10);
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

    public static synchronized String readTail(int maxChars) {
        String all = readAll();
        if (all.length() <= maxChars) {
            return all;
        }
        return "...(truncated)...\n" + all.substring(all.length() - maxChars);
    }

    public static synchronized void clear() {
        if (logFile != null && logFile.exists()) {
            //noinspection ResultOfMethodCallIgnored
            logFile.delete();
        }
        log("LOG", "Logs cleared by user.");
    }
}
