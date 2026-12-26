package org.libreoffice.kit;

import android.util.Log;
import java.nio.ByteBuffer;

public final class DirectBufferAllocator {
    private static final String LOGTAG = "LODirectBufAlloc";

    private DirectBufferAllocator() {}

    public static ByteBuffer allocate(int size) {
        if (size <= 0) {
            throw new IllegalArgumentException("Invalid allocation size: " + size);
        }
        try {
            return ByteBuffer.allocateDirect(size);
        } catch (OutOfMemoryError e) {
            Log.e(LOGTAG, "OOM allocating direct ByteBuffer of " + size + " bytes", e);
            System.gc();
            return ByteBuffer.allocateDirect(size);
        }
    }

    public static ByteBuffer guardedAllocate(int size) {
        try {
            return allocate(size);
        } catch (OutOfMemoryError e) {
            Log.e(LOGTAG, "guardedAllocate failed for " + size + " bytes", e);
            return null;
        }
    }

    public static ByteBuffer free(ByteBuffer buffer) {
        return null;
    }
}
