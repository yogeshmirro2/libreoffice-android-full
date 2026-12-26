package org.libreoffice.kit;

import java.nio.ByteBuffer;

public class Document {
    // Document types (verified from DEX)
    public static final int DOCTYPE_TEXT = 0;
    public static final int DOCTYPE_SPREADSHEET = 1;
    public static final int DOCTYPE_PRESENTATION = 2;
    public static final int DOCTYPE_DRAWING = 3;
    public static final int DOCTYPE_OTHER = 4;

    // Formatting flags
    public static final int BOLD = 0;
    public static final int ITALIC = 1;
    public static final int UNDERLINE = 2;
    public static final int STRIKEOUT = 3;
    public static final int ALIGN_LEFT = 4;
    public static final int ALIGN_CENTER = 5;
    public static final int ALIGN_RIGHT = 6;
    public static final int ALIGN_JUSTIFY = 7;
    public static final int NUMBERED_LIST = 8;
    public static final int BULLET_LIST = 9;

    // Part modes
    public static final int PART_MODE_SLIDE = 0;
    public static final int PART_MODE_NOTES = 1;

    // Callback signal IDs (verified from DEX)
    public static final int CALLBACK_INVALIDATE_TILES = 0;
    public static final int CALLBACK_INVALIDATE_VISIBLE_CURSOR = 1;
    public static final int CALLBACK_TEXT_SELECTION = 2;
    public static final int CALLBACK_TEXT_SELECTION_START = 3;
    public static final int CALLBACK_TEXT_SELECTION_END = 4;
    public static final int CALLBACK_CURSOR_VISIBLE = 5;
    public static final int CALLBACK_GRAPHIC_SELECTION = 6;
    public static final int CALLBACK_HYPERLINK_CLICKED = 7;
    public static final int CALLBACK_STATE_CHANGED = 8;
    public static final int CALLBACK_STATUS_INDICATOR_START = 9;
    public static final int CALLBACK_STATUS_INDICATOR_SET_VALUE = 10;
    public static final int CALLBACK_STATUS_INDICATOR_FINISH = 11;
    public static final int CALLBACK_SEARCH_NOT_FOUND = 12;
    public static final int CALLBACK_DOCUMENT_SIZE_CHANGED = 13;
    public static final int CALLBACK_SET_PART = 14;
    public static final int CALLBACK_SEARCH_RESULT_SELECTION = 15;
    public static final int CALLBACK_UNO_COMMAND_RESULT = 16;
    public static final int CALLBACK_CELL_CURSOR = 17;
    public static final int CALLBACK_MOUSE_POINTER = 18;
    public static final int CALLBACK_CELL_FORMULA = 19;
    public static final int CALLBACK_DOCUMENT_PASSWORD = 20;
    public static final int CALLBACK_DOCUMENT_PASSWORD_TO_MODIFY = 21;
    public static final int CALLBACK_ERROR = 22;
    public static final int CALLBACK_CONTEXT_MENU = 23;
    public static final int CALLBACK_INVALIDATE_VIEW_CURSOR = 24;
    public static final int CALLBACK_TEXT_VIEW_SELECTION = 25;
    public static final int CALLBACK_CELL_VIEW_CURSOR = 26;
    public static final int CALLBACK_GRAPHIC_VIEW_SELECTION = 27;
    public static final int CALLBACK_VIEW_CURSOR_VISIBLE = 28;
    public static final int CALLBACK_VIEW_LOCK = 29;
    public static final int CALLBACK_REDLINE_TABLE_SIZE_CHANGED = 30;
    public static final int CALLBACK_REDLINE_TABLE_ENTRY_MODIFIED = 31;
    public static final int CALLBACK_COMMENT = 32;
    public static final int CALLBACK_INVALIDATE_HEADER = 33;
    public static final int CALLBACK_CELL_ADDRESS = 34;
    public static final int CALLBACK_SC_FOLLOW_JUMP = 54;

    // Input events
    public static final int KEY_EVENT_PRESS = 0;
    public static final int KEY_EVENT_RELEASE = 1;
    public static final int KEYBOARD_MODIFIER_NONE = 0;
    public static final int KEYBOARD_MODIFIER_SHIFT = 4096;
    public static final int KEYBOARD_MODIFIER_MOD1 = 8192;
    public static final int KEYBOARD_MODIFIER_MOD2 = 16384;
    public static final int KEYBOARD_MODIFIER_MOD3 = 32768;

    public static final int MOUSE_EVENT_BUTTON_DOWN = 0;
    public static final int MOUSE_EVENT_BUTTON_UP = 1;
    public static final int MOUSE_EVENT_MOVE = 2;
    public static final int MOUSE_BUTTON_LEFT = 1;
    public static final int MOUSE_BUTTON_MIDDLE = 2;
    public static final int MOUSE_BUTTON_RIGHT = 4;

    // Selection modes
    public static final int SET_TEXT_SELECTION_START = 0;
    public static final int SET_TEXT_SELECTION_END = 1;
    public static final int SET_TEXT_SELECTION_RESET = 2;
    public static final int SET_GRAPHIC_SELECTION_START = 0;
    public static final int SET_GRAPHIC_SELECTION_END = 1;

    // Optional features
    public static final long LOK_FEATURE_DOCUMENT_PASSWORD = 1L;
    public static final long LOK_FEATURE_DOCUMENT_PASSWORD_TO_MODIFY = 2L;
    public static final long LOK_FEATURE_PART_IN_INVALIDATION_CALLBACK = 4L;
    public static final long LOK_FEATURE_NO_TILED_ANNOTATIONS = 8L;

    private final ByteBuffer handle;
    private MessageCallback messageCallback = null;

    public Document(ByteBuffer handle) {
        this.handle = handle;
        if (handle != null) {
            bindMessageCallback();
        }
    }

    private native void bindMessageCallback();
    private native int getDocumentTypeNative();
    private native void paintTileNative(ByteBuffer buffer, int canvasWidth, int canvasHeight,
                                        int tilePosX, int tilePosY, int tileWidth, int tileHeight);

    public int getDocumentType() {
        return getDocumentTypeNative();
    }

    public void paintTile(ByteBuffer buffer, int canvasWidth, int canvasHeight,
                          int tilePosX, int tilePosY, int tileWidth, int tileHeight) {
        if (buffer == null) return;
        paintTileNative(buffer, canvasWidth, canvasHeight, tilePosX, tilePosY, tileWidth, tileHeight);
    }

    public native void destroy();
    public native void setPart(int partIndex);
    public native int getPart();
    public native int getParts();
    public native String getPartName(int partIndex);
    public native String getPartPageRectangles();
    public native void setPartMode(int partMode);
    public native long getDocumentWidth();
    public native long getDocumentHeight();
    public native void initializeForRendering();
    public native void saveAs(String url, String format, String options);
    public native void postKeyEvent(int type, int charCode, int keyCode);
    public native void postMouseEvent(int type, int x, int y, int count, int buttons, int modifier);
    public native void postUnoCommand(String command, String arguments, boolean notifyWhenFinished);
    public native void setTextSelection(int type, int x, int y);
    public native String getTextSelection(String mimeType);
    public native boolean paste(String mimeType, String data);
    public native void setGraphicSelection(int type, int x, int y);
    public native void resetSelection();
    public native String getCommandValues(String command);
    public native void setClientZoom(int tilePixelWidth, int tilePixelHeight, int tileTwipWidth, int tileTwipHeight);

    public void setMessageCallback(MessageCallback callback) {
        this.messageCallback = callback;
    }

    // Invoked from native code via JNI
    private void messageRetrieved(int signalNumber, String payload) {
        MessageCallback cb = this.messageCallback;
        if (cb != null) {
            cb.messageRetrieved(signalNumber, payload);
        }
    }

    public interface MessageCallback {
        void messageRetrieved(int signalNumber, String payload);
    }
}
