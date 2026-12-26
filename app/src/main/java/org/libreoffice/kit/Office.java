package org.libreoffice.kit;

import java.nio.ByteBuffer;

public class Office {
    private final ByteBuffer handle;
    private MessageCallback messageCallback = null;

    public Office(ByteBuffer handle) {
        this.handle = handle;
        if (handle != null) {
            bindMessageCallback();
        }
    }

    private native void bindMessageCallback();
    private native ByteBuffer documentLoadNative(String url);

    public native String getError();
    public native void destroy();
    public native void destroyAndExit();
    public native void setDocumentPassword(String url, String password);
    public native void setOptionalFeatures(long features);

    public Document documentLoad(String url) {
        ByteBuffer docHandle = documentLoadNative(url);
        if (docHandle == null) {
            return null;
        }
        return new Document(docHandle);
    }

    public void setMessageCallback(MessageCallback callback) {
        this.messageCallback = callback;
    }

    // Invoked from native code via JNI
    private void messageRetrievedLOKit(int signalNumber, String payload) {
        MessageCallback cb = this.messageCallback;
        if (cb != null) {
            cb.messageRetrieved(signalNumber, payload);
        }
    }

    public interface MessageCallback {
        void messageRetrieved(int signalNumber, String payload);
    }
}
