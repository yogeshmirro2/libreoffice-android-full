package org.libreoffice.desktop.android;

import android.app.Activity;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;
import org.libreoffice.kit.DirectBufferAllocator;
import org.libreoffice.kit.Document;
import org.libreoffice.kit.LibreOfficeKit;
import org.libreoffice.kit.Office;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Thread-safe single-worker wrapper around LibreOfficeKit.
 * Every native LOK call executes sequentially on the dedicated "LOKitWorker" thread.
 */
public final class LOEngine {
    public interface Listener {
        void onDocumentLoaded(int docType, long widthTwips, long heightTwips, int parts, int currentPart);
        void onDocumentLoadFailed(String error);
        void onPasswordRequired(String url, boolean forModify);
        void onCallback(int signal, String payload);
        void onDocumentClosed();
    }

    private static final Object OFFICE_LOCK = new Object();
    private static Office sharedOffice;
    private static boolean engineInitialized = false;
    private static volatile Listener activeOfficeListener;

    private volatile Thread workerThread;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(() -> {
            workerThread = Thread.currentThread();
            r.run();
        }, "LOKitWorker");
        t.setPriority(Thread.NORM_PRIORITY + 1);
        return t;
    });
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private Office office;
    private Document document;
    private volatile Listener listener;
    private String currentPath;
    private volatile boolean closed = false;

    public void setListener(Listener listener) {
        this.listener = listener;
        activeOfficeListener = listener;
    }

    public boolean isReady() {
        return document != null && !closed;
    }

    public void initAndLoad(final Activity activity, final String filePath, final String optionalPassword) {
        worker.execute(() -> {
            try {
                if (closed) return;
                activeOfficeListener = this.listener;

                if (filePath == null || filePath.trim().isEmpty()) {
                    notifyLoadFailed("Invalid document path (empty).");
                    return;
                }
                File f = new File(filePath);
                if (!f.exists() || !f.canRead()) {
                    notifyLoadFailed("Cannot read file:\n" + filePath
                            + "\nExists=" + f.exists() + ", Readable=" + f.canRead()
                            + ", Size=" + f.length());
                    return;
                }

                synchronized (OFFICE_LOCK) {
                    if (!engineInitialized || !LibreOfficeKit.isInitialized()) {
                        CrashLogger.log("ENGINE", "Step 1/6: Unpacking runtime assets...");
                        boolean unpacked = AssetUnpacker.ensureUnpacked(activity.getApplicationContext());
                        if (!unpacked) {
                            notifyLoadFailed("Failed to unpack LibreOffice runtime assets.\n"
                                    + "Check free internal storage (need ~100 MB) and try again.");
                            return;
                        }

                        CrashLogger.log("ENGINE", "Step 2/6: Loading native libraries...");
                        LibreOfficeKit.initializeLibrary();
                        try {
                            LibreOfficeKit.putenv("SAL_LOK_OPTIONS=compact_fonts");
                            LibreOfficeKit.putenv("SAL_LOG=+WARN");
                        } catch (Throwable envErr) {
                            CrashLogger.error("ENGINE", "putenv warning", envErr);
                        }

                        CrashLogger.log("ENGINE", "Step 3/6: Initializing LibreOfficeKit...");
                        LibreOfficeKit.init(activity);
                        if (!LibreOfficeKit.isInitialized()) {
                            notifyLoadFailed("LibreOfficeKit.initializeNative() returned false.\n"
                                    + "Check Diagnostics & Logs for details.");
                            return;
                        }
                        engineInitialized = true;
                    }

                    if (sharedOffice == null) {
                        CrashLogger.log("ENGINE", "Step 4/6: Acquiring LibreOfficeKit handle...");
                        ByteBuffer handle = LibreOfficeKit.getLibreOfficeKitHandle();
                        if (handle == null) {
                            notifyLoadFailed("LibreOfficeKit returned a null engine handle.");
                            return;
                        }
                        sharedOffice = new Office(handle);
                        sharedOffice.setOptionalFeatures(
                                Document.LOK_FEATURE_DOCUMENT_PASSWORD
                                        | Document.LOK_FEATURE_DOCUMENT_PASSWORD_TO_MODIFY
                        );
                        sharedOffice.setMessageCallback((signal, payload) -> {
                            final Listener cbListener = activeOfficeListener;
                            if (cbListener == null) return;
                            if (signal == Document.CALLBACK_DOCUMENT_PASSWORD
                                    || signal == Document.CALLBACK_DOCUMENT_PASSWORD_TO_MODIFY) {
                                boolean forModify = (signal == Document.CALLBACK_DOCUMENT_PASSWORD_TO_MODIFY);
                                mainHandler.post(() -> cbListener.onPasswordRequired(payload, forModify));
                            } else {
                                mainHandler.post(() -> cbListener.onCallback(signal, payload));
                            }
                        });
                    }
                    office = sharedOffice;
                }

                if (document != null) {
                    try { document.setMessageCallback(null); } catch (Throwable ignored) {}
                    try { document.destroy(); } catch (Throwable ignored) {}
                    document = null;
                }

                currentPath = f.getAbsolutePath();
                String fileUrl = f.toURI().toASCIIString();

                CrashLogger.log("ENGINE", "Step 5/6: Loading document: " + currentPath + " (" + f.length() + " bytes)");
                if (optionalPassword != null) {
                    office.setDocumentPassword(currentPath, optionalPassword);
                }

                document = office.documentLoad(currentPath);
                String firstErr = document == null ? office.getError() : "";
                if (document == null) {
                    CrashLogger.log("ENGINE", "documentLoad(path) returned null: " + firstErr + "; retrying with URI: " + fileUrl);
                    if (optionalPassword != null) {
                        office.setDocumentPassword(fileUrl, optionalPassword);
                    }
                    document = office.documentLoad(fileUrl);
                }
                if (document == null) {
                    String err2 = office.getError();
                    String combined = (err2 != null && !err2.isEmpty()) ? err2 : firstErr;
                    if (combined == null || combined.isEmpty()) {
                        combined = "Could not open document. File may be corrupted, password-protected, or unsupported.";
                    }
                    notifyLoadFailed(combined);
                    return;
                }

                final Listener docListener = this.listener;
                document.setMessageCallback((signal, payload) -> mainHandler.post(() -> {
                    Listener l = this.listener != null ? this.listener : docListener;
                    if (l != null && !closed) l.onCallback(signal, payload);
                }));

                CrashLogger.log("ENGINE", "Step 6/6: initializeForRendering()...");
                document.initializeForRendering();

                final int docType = document.getDocumentType();
                final long width = Math.max(1000L, document.getDocumentWidth());
                final long height = Math.max(1000L, document.getDocumentHeight());
                final int parts = Math.max(1, document.getParts());
                final int currentPart = Math.max(0, document.getPart());

                CrashLogger.log("ENGINE", "Loaded OK: type=" + docType
                        + " size=" + width + "x" + height + "tw parts=" + parts + " currentPart=" + currentPart);

                mainHandler.post(() -> {
                    if (listener != null && !closed) {
                        listener.onDocumentLoaded(docType, width, height, parts, currentPart);
                    }
                });
            } catch (Throwable t) {
                CrashLogger.error("ENGINE", "initAndLoad failed", t);
                notifyLoadFailed(t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        });
    }

    public void submitPasswordAndRetry(final String url, final String password, final boolean cancel) {
        worker.execute(() -> {
            if (office == null) return;
            try {
                office.setDocumentPassword(url, cancel ? null : password);
            } catch (Throwable t) {
                CrashLogger.error("ENGINE", "setDocumentPassword failed", t);
            }
        });
    }

    private void notifyLoadFailed(final String msg) {
        mainHandler.post(() -> {
            if (listener != null) listener.onDocumentLoadFailed(msg);
        });
    }

    public ByteBuffer paintTile(int pixelWidth, int pixelHeight,
                                int twipX, int twipY, int twipWidth, int twipHeight) {
        if (closed) return null;
        return runSync(() -> {
            if (document == null) return null;
            ByteBuffer buf = DirectBufferAllocator.guardedAllocate(pixelWidth * pixelHeight * 4);
            if (buf == null) return null;
            document.paintTile(buf, pixelWidth, pixelHeight, twipX, twipY, twipWidth, twipHeight);
            buf.rewind();
            return buf;
        }, 4500L);
    }

    public void postTask(Runnable r) {
        if (closed) return;
        worker.execute(() -> {
            try {
                r.run();
            } catch (Throwable t) {
                CrashLogger.error("ENGINE", "Task error", t);
            }
        });
    }

    public void setClientZoom(int tilePxW, int tilePxH, int tileTwW, int tileTwH) {
        postTask(() -> {
            if (document != null) {
                document.setClientZoom(tilePxW, tilePxH, Math.max(1, tileTwW), Math.max(1, tileTwH));
            }
        });
    }

    public void postUnoCommand(String command, String jsonArgs, boolean notifyWhenFinished) {
        postTask(() -> {
            if (document != null) {
                CrashLogger.log("UNO", command + (jsonArgs != null ? " " + jsonArgs : ""));
                document.postUnoCommand(command, jsonArgs == null ? "" : jsonArgs, notifyWhenFinished);
            }
        });
    }

    public void postUnoCommand(String command, JSONObject args) {
        postUnoCommand(command, args != null ? args.toString() : "", false);
    }

    public void postKeyEvent(int type, int charCode, int keyCode) {
        postTask(() -> {
            if (document != null) {
                document.postKeyEvent(type, charCode, keyCode);
            }
        });
    }

    public void postMouseEvent(int type, int twipX, int twipY, int count, int buttons, int modifier) {
        postTask(() -> {
            if (document != null) {
                document.postMouseEvent(type, twipX, twipY, count, buttons, modifier);
            }
        });
    }

    public void setTextSelection(int type, int twipX, int twipY) {
        postTask(() -> {
            if (document != null) document.setTextSelection(type, twipX, twipY);
        });
    }

    public void resetSelection() {
        postTask(() -> {
            if (document != null) document.resetSelection();
        });
    }

    public void paste(String mimeType, String data) {
        postTask(() -> {
            if (document != null) document.paste(mimeType, data);
        });
    }

    public String getTextSelectionSync(String mimeType) {
        return runSync(() -> document != null ? document.getTextSelection(mimeType) : null, 2000L);
    }

    public String getCommandValuesSync(String cmd) {
        return runSync(() -> document != null ? document.getCommandValues(cmd) : null, 2500L);
    }

    public void setPart(int partIndex) {
        postTask(() -> {
            if (document != null) {
                document.setPart(partIndex);
            }
        });
    }

    public void setPartMode(int mode) {
        postTask(() -> {
            if (document != null) {
                document.setPartMode(mode);
            }
        });
    }

    public long[] getDocumentSizeSync() {
        return runSync(() -> {
            if (document == null) return new long[]{1000, 1000};
            return new long[]{Math.max(1000, document.getDocumentWidth()), Math.max(1000, document.getDocumentHeight())};
        }, 2000L);
    }

    public int getPartSync() {
        Integer p = runSync(() -> document != null ? document.getPart() : 0, 1500L);
        return p != null ? p : 0;
    }

    public List<String> getPartNamesSync() {
        List<String> names = runSync(() -> {
            List<String> list = new ArrayList<>();
            if (document == null) return list;
            int n = document.getParts();
            for (int i = 0; i < n; i++) {
                String nm = document.getPartName(i);
                list.add((nm == null || nm.trim().isEmpty()) ? "Page " + (i + 1) : nm);
            }
            return list;
        }, 3000L);
        return names != null ? names : new ArrayList<>();
    }

    public String getPartPageRectanglesSync() {
        return runSync(() -> document != null ? document.getPartPageRectangles() : "", 2000L);
    }

    public boolean saveAsSync(String outPath, String format, String filterOptions) {
        Boolean ok = runSync(() -> {
            if (document == null) return false;
            File out = new File(outPath);
            String url = "file://" + out.getAbsolutePath();
            CrashLogger.log("SAVE", "saveAs(" + url + ", fmt=" + format + ", opts=" + filterOptions + ")");
            document.saveAs(url, format == null ? "" : format, filterOptions == null ? "" : filterOptions);
            boolean exists = out.exists() && out.length() > 0;
            String err = office != null ? office.getError() : "";
            if (!err.isEmpty()) {
                CrashLogger.log("SAVE", "saveAs engine note/err: " + err);
            }
            return exists;
        }, 30000L);
        return Boolean.TRUE.equals(ok);
    }

    public void closeDocument() {
        if (closed) return;
        closed = true;
        if (activeOfficeListener == this.listener) {
            activeOfficeListener = null;
        }
        worker.execute(() -> {
            try {
                if (document != null) {
                    document.setMessageCallback(null);
                    document.destroy();
                    document = null;
                }
            } catch (Throwable t) {
                CrashLogger.error("ENGINE", "destroy error", t);
            } finally {
                mainHandler.post(() -> {
                    if (listener != null) listener.onDocumentClosed();
                });
                worker.shutdown();
            }
        });
    }

    private <T> T runSync(Callable<T> task, long timeoutMs) {
        if (closed) return null;
        // Avoid single-thread self-deadlock if called from inside a worker task
        if (Thread.currentThread() == workerThread) {
            try {
                return task.call();
            } catch (Throwable t) {
                CrashLogger.error("ENGINE", "Inline runSync error", t);
                return null;
            }
        }
        try {
            Future<T> f = worker.submit(task);
            return f.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Throwable t) {
            CrashLogger.error("ENGINE", "runSync error/timeout (" + timeoutMs + "ms)", t);
            return null;
        }
    }

    public static JSONObject prop(String key, String type, Object value) {
        JSONObject root = new JSONObject();
        putProp(root, key, type, value);
        return root;
    }

    public static void putProp(JSONObject root, String key, String type, Object value) {
        try {
            JSONObject item = new JSONObject();
            item.put("type", type);
            item.put("value", value);
            root.put(key, item);
        } catch (JSONException ignored) {
        }
    }
}
