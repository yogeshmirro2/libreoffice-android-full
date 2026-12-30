package org.libreoffice.desktop.android;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.AttributeSet;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.OverScroller;

import org.libreoffice.kit.Document;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Hardware-accelerated tiled canvas view for LibreOfficeKit documents.
 * Uses ARGB_8888 Bitmap tiles rendered on LOEngine's dedicated worker thread
 * with a bounded LRU cache tailored for Android 7 devices (e.g. Redmi Note 4).
 */
public class TileCanvasView extends View {
    private static final int TILE_PX = 512;
    private static final int MAX_CACHE_BYTES = 20 * 1024 * 1024; // 20 MB safe cap
    private static final float TWIPS_PER_INCH = 1440f;

    public interface CanvasListener {
        void onUserInteraction();
        void onZoomChanged(float zoom);
        void onTextInputActivity();
    }

    private LOEngine engine;
    private CanvasListener canvasListener;
    private long docWidthTwips = 12240;
    private long docHeightTwips = 15840;
    private float baseDpi = 160f;
    private float zoom = 1.0f;
    private float minZoom = 0.25f;
    private float maxZoom = 4.0f;
    private float panX = 0f;
    private float panY = 0f;
    private boolean editable = true;
    private int tileVersion = 1;

    private final LruCache<String, Bitmap> tileCache;
    private final Set<String> pendingTiles = Collections.synchronizedSet(new HashSet<>());
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private final Paint bitmapPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint pageBgPaint = new Paint();
    private final Paint borderPaint = new Paint();
    private final Paint cursorPaint = new Paint();
    private final Paint selectionPaint = new Paint();
    private final Paint cellPaint = new Paint();
    private final Paint graphicPaint = new Paint();

    private RectF cursorTwips = null;
    private boolean cursorVisible = false;
    private boolean blinkOn = true;
    private final List<RectF> selectionTwips = new ArrayList<>();
    private RectF cellCursorTwips = null;
    private RectF graphicSelectionTwips = null;
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    private ScaleGestureDetector scaleDetector;
    private GestureDetector gestureDetector;
    private OverScroller scroller;
    private boolean isScaling = false;
    private float lastTapDocX = 0f;
    private float lastTapDocY = 0f;

    private final Runnable blinkRunnable = new Runnable() {
        @Override
        public void run() {
            if (cursorVisible && editable && cursorTwips != null) {
                blinkOn = !blinkOn;
                invalidate();
            }
            uiHandler.postDelayed(this, 530);
        }
    };

    public TileCanvasView(Context context) {
        this(context, null);
    }

    public TileCanvasView(Context context, AttributeSet attrs) {
        super(context, attrs);
        baseDpi = context.getResources().getDisplayMetrics().xdpi;
        if (baseDpi < 120f || baseDpi > 640f) {
            baseDpi = context.getResources().getDisplayMetrics().densityDpi;
        }

        tileCache = new LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };

        pageBgPaint.setColor(Color.WHITE);
        borderPaint.setColor(Color.rgb(180, 188, 198));
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(2f);

        cursorPaint.setColor(Color.rgb(21, 101, 192));
        cursorPaint.setStrokeWidth(3f);

        selectionPaint.setColor(Color.argb(85, 33, 150, 243));
        selectionPaint.setStyle(Paint.Style.FILL);

        cellPaint.setColor(Color.rgb(24, 128, 56));
        cellPaint.setStyle(Paint.Style.STROKE);
        cellPaint.setStrokeWidth(4f);

        graphicPaint.setColor(Color.rgb(25, 118, 210));
        graphicPaint.setStyle(Paint.Style.STROKE);
        graphicPaint.setStrokeWidth(3f);

        setFocusable(true);
        setFocusableInTouchMode(true);

        scroller = new OverScroller(context);
        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScaleBegin(ScaleGestureDetector detector) {
                isScaling = true;
                scroller.forceFinished(true);
                return true;
            }

            @Override
            public boolean onScale(ScaleGestureDetector detector) {
                float factor = detector.getScaleFactor();
                float oldZoom = zoom;
                float newZoom = Math.max(minZoom, Math.min(maxZoom, zoom * factor));
                if (Math.abs(newZoom - oldZoom) < 0.0005f) return true;

                float fx = detector.getFocusX();
                float fy = detector.getFocusY();
                float docPxX = (panX + fx) / oldZoom;
                float docPxY = (panY + fy) / oldZoom;

                zoom = newZoom;
                panX = docPxX * zoom - fx;
                panY = docPxY * zoom - fy;
                clampPan();
                invalidate();
                return true;
            }

            @Override
            public void onScaleEnd(ScaleGestureDetector detector) {
                isScaling = false;
                invalidateAllTiles();
                notifyZoom();
            }
        });

        gestureDetector = new GestureDetector(context, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                scroller.forceFinished(true);
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (isScaling) return false;
                panX += dx;
                panY += dy;
                clampPan();
                invalidate();
                return true;
            }

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (isScaling) return false;
                int maxX = Math.max(0, (int) (getDocWidthPx() - getWidth()));
                int maxY = Math.max(0, (int) (getDocHeightPx() - getHeight()));
                scroller.fling((int) panX, (int) panY, (int) -vx, (int) -vy, 0, maxX, 0, maxY);
                postInvalidateOnAnimation();
                return true;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (engine == null || !engine.isReady()) return false;
                float tx = viewXToTwips(e.getX());
                float ty = viewYToTwips(e.getY());
                lastTapDocX = tx;
                lastTapDocY = ty;
                if (canvasListener != null) canvasListener.onUserInteraction();
                if (editable) {
                    int tw = (int) twipsPerTile();
                    engine.setClientZoom(TILE_PX, TILE_PX, tw, tw);
                    engine.postMouseEvent(Document.MOUSE_EVENT_BUTTON_DOWN, (int) tx, (int) ty, 1,
                            Document.MOUSE_BUTTON_LEFT, Document.KEYBOARD_MODIFIER_NONE);
                    engine.postMouseEvent(Document.MOUSE_EVENT_BUTTON_UP, (int) tx, (int) ty, 1,
                            Document.MOUSE_BUTTON_LEFT, Document.KEYBOARD_MODIFIER_NONE);
                    showSoftKeyboard();
                }
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (engine == null || !engine.isReady()) return false;
                float targetZoom = (zoom < getFitWidthZoom() * 1.4f) ? getFitWidthZoom() * 2.0f : getFitWidthZoom();
                targetZoom = Math.max(minZoom, Math.min(maxZoom, targetZoom));
                float docPxX = (panX + e.getX()) / zoom;
                float docPxY = (panY + e.getY()) / zoom;
                zoom = targetZoom;
                panX = docPxX * zoom - e.getX();
                panY = docPxY * zoom - e.getY();
                clampPan();
                invalidateAllTiles();
                notifyZoom();
                return true;
            }

            @Override
            public void onLongPress(MotionEvent e) {
                if (engine == null || !engine.isReady() || !editable) return;
                float tx = viewXToTwips(e.getX());
                float ty = viewYToTwips(e.getY());
                engine.postMouseEvent(Document.MOUSE_EVENT_BUTTON_DOWN, (int) tx, (int) ty, 2,
                        Document.MOUSE_BUTTON_LEFT, Document.KEYBOARD_MODIFIER_NONE);
                engine.postMouseEvent(Document.MOUSE_EVENT_BUTTON_UP, (int) tx, (int) ty, 2,
                        Document.MOUSE_BUTTON_LEFT, Document.KEYBOARD_MODIFIER_NONE);
            }
        });
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        uiHandler.postDelayed(blinkRunnable, 530);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        uiHandler.removeCallbacks(blinkRunnable);
        tileCache.evictAll();
    }

    public void attachEngine(LOEngine engine, CanvasListener listener) {
        this.engine = engine;
        this.canvasListener = listener;
    }

    public void setEditable(boolean editable) {
        this.editable = editable;
        invalidate();
    }

    public boolean isEditable() {
        return editable;
    }

    public float getZoom() {
        return zoom;
    }

    public float getLastTapDocX() { return lastTapDocX; }
    public float getLastTapDocY() { return lastTapDocY; }

    public void setDocumentSize(long widthTwips, long heightTwips, boolean fitNow) {
        this.docWidthTwips = Math.max(1000L, widthTwips);
        this.docHeightTwips = Math.max(1000L, heightTwips);
        if (fitNow) {
            post(() -> {
                fitWidth();
                invalidateAllTiles();
            });
        } else {
            clampPan();
            invalidate();
        }
    }

    public float getFitWidthZoom() {
        float w = getWidth();
        if (w <= 0) return 1.0f;
        float baseDocW = twipsToBasePx(docWidthTwips);
        if (baseDocW <= 0) return 1.0f;
        return Math.max(0.25f, Math.min(2.5f, (w - 24f) / baseDocW));
    }

    public void fitWidth() {
        zoom = getFitWidthZoom();
        panX = -(getWidth() - getDocWidthPx()) / 2f;
        panY = -12f;
        clampPan();
        invalidateAllTiles();
        notifyZoom();
    }

    public void setZoomLevel(float newZoom) {
        float clamped = Math.max(minZoom, Math.min(maxZoom, newZoom));
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float docPxX = (panX + cx) / zoom;
        float docPxY = (panY + cy) / zoom;
        zoom = clamped;
        panX = docPxX * zoom - cx;
        panY = docPxY * zoom - cy;
        clampPan();
        invalidateAllTiles();
        notifyZoom();
    }

    public void zoomBy(float factor) {
        setZoomLevel(zoom * factor);
    }

    private void notifyZoom() {
        if (canvasListener != null) {
            canvasListener.onZoomChanged(zoom);
        }
    }

    public void scrollToTop() {
        panY = -12f;
        clampPan();
        invalidate();
    }

    public void invalidateAllTiles() {
        tileVersion++;
        tileCache.evictAll();
        pendingTiles.clear();
        if (engine != null && engine.isReady()) {
            int tw = (int) twipsPerTile();
            engine.setClientZoom(TILE_PX, TILE_PX, tw, tw);
        }
        invalidate();
    }

    public void invalidateRegion(RectF twipsRect) {
        if (twipsRect == null) {
            invalidateAllTiles();
            return;
        }
        // Bump version only for simplicity and crisp correctness on small edits
        invalidateAllTiles();
    }

    public void setCursorRect(RectF twipsRect) {
        this.cursorTwips = twipsRect;
        this.blinkOn = true;
        if (twipsRect != null && cursorVisible) {
            ensureRectVisible(twipsRect);
        }
        invalidate();
    }

    public void setCursorVisible(boolean visible) {
        this.cursorVisible = visible;
        invalidate();
    }

    public void setSelectionRects(List<RectF> rects) {
        selectionTwips.clear();
        if (rects != null) selectionTwips.addAll(rects);
        invalidate();
    }

    public void setCellCursor(RectF rect) {
        this.cellCursorTwips = rect;
        invalidate();
    }

    public void setGraphicSelection(RectF rect) {
        this.graphicSelectionTwips = rect;
        invalidate();
    }

    private void ensureRectVisible(RectF tw) {
        float vx1 = twipsToViewX(tw.left);
        float vx2 = twipsToViewX(tw.right);
        float vy1 = twipsToViewY(tw.top);
        float vy2 = twipsToViewY(tw.bottom);
        float pad = 48f;
        boolean changed = false;
        if (vx1 < pad) { panX -= (pad - vx1); changed = true; }
        else if (vx2 > getWidth() - pad) { panX += (vx2 - (getWidth() - pad)); changed = true; }
        if (vy1 < pad) { panY -= (pad - vy1); changed = true; }
        else if (vy2 > getHeight() - pad) { panY += (vy2 - (getHeight() - pad)); changed = true; }
        if (changed) clampPan();
    }

    private float twipsToBasePx(float tw) {
        return (tw / TWIPS_PER_INCH) * baseDpi;
    }

    private float getDocWidthPx() {
        return twipsToBasePx(docWidthTwips) * zoom;
    }

    private float getDocHeightPx() {
        return twipsToBasePx(docHeightTwips) * zoom;
    }

    private float twipsPerTile() {
        return (TILE_PX / (baseDpi * zoom)) * TWIPS_PER_INCH;
    }

    private float twipsToViewX(float tw) {
        return twipsToBasePx(tw) * zoom - panX;
    }

    private float twipsToViewY(float tw) {
        return twipsToBasePx(tw) * zoom - panY;
    }

    private float viewXToTwips(float vx) {
        return ((vx + panX) / (baseDpi * zoom)) * TWIPS_PER_INCH;
    }

    private float viewYToTwips(float vy) {
        return ((vy + panY) / (baseDpi * zoom)) * TWIPS_PER_INCH;
    }

    private void clampPan() {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float dw = getDocWidthPx();
        float dh = getDocHeightPx();
        if (dw + 24f <= w) {
            panX = -(w - dw) / 2f;
        } else {
            panX = Math.max(-16f, Math.min(dw - w + 16f, panX));
        }
        if (dh + 24f <= h) {
            panY = -12f;
        } else {
            panY = Math.max(-16f, Math.min(dh - h + 64f, panY));
        }
    }

    @Override
    public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            panX = scroller.getCurrX();
            panY = scroller.getCurrY();
            clampPan();
            postInvalidateOnAnimation();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.rgb(225, 229, 235));

        if (engine == null || !engine.isReady()) return;

        float docLeft = -panX;
        float docTop = -panY;
        float docRight = docLeft + getDocWidthPx();
        float docBottom = docTop + getDocHeightPx();

        // Paper background + crisp border
        canvas.drawRect(docLeft, docTop, docRight, docBottom, pageBgPaint);
        canvas.drawRect(docLeft, docTop, docRight, docBottom, borderPaint);

        int maxCols = Math.max(1, (int) Math.ceil(getDocWidthPx() / TILE_PX));
        int maxRows = Math.max(1, (int) Math.ceil(getDocHeightPx() / TILE_PX));

        int startCol = Math.max(0, (int) Math.floor(Math.max(0, panX) / TILE_PX));
        int endCol = Math.min(maxCols - 1, (int) Math.floor((panX + getWidth()) / TILE_PX));
        int startRow = Math.max(0, (int) Math.floor(Math.max(0, panY) / TILE_PX));
        int endRow = Math.min(maxRows - 1, (int) Math.floor((panY + getHeight()) / TILE_PX));

        final int version = tileVersion;
        final float renderZoom = zoom;
        final float tpt = twipsPerTile();

        for (int row = startRow; row <= endRow; row++) {
            for (int col = startCol; col <= endCol; col++) {
                float tileLeft = col * TILE_PX - panX;
                float tileTop = row * TILE_PX - panY;
                String key = version + ":" + Math.round(renderZoom * 100) + ":" + col + ":" + row;
                Bitmap bmp = tileCache.get(key);
                if (bmp != null && !bmp.isRecycled()) {
                    float drawW = Math.min(TILE_PX, Math.max(1f, docRight - tileLeft));
                    float drawH = Math.min(TILE_PX, Math.max(1f, docBottom - tileTop));
                    srcRect.set(0, 0, Math.round(drawW), Math.round(drawH));
                    dstRect.set(tileLeft, tileTop, tileLeft + drawW, tileTop + drawH);
                    canvas.drawBitmap(bmp, srcRect, dstRect, bitmapPaint);
                } else if (!isScaling && pendingTiles.size() < 12 && pendingTiles.add(key)) {
                    final int fCol = col, fRow = row;
                    final int twX = Math.round(fCol * tpt);
                    final int twY = Math.round(fRow * tpt);
                    final int twSize = Math.max(1, Math.round(tpt));
                    engine.postTask(() -> {
                        try {
                            if (version != tileVersion) return;
                            ByteBuffer buf = engine.paintTile(TILE_PX, TILE_PX, twX, twY, twSize, twSize);
                            if (buf == null || version != tileVersion) return;
                            buf.rewind();
                            int expected = TILE_PX * TILE_PX * 4;
                            if (buf.remaining() < expected) {
                                CrashLogger.log("TILE", "Short tile buffer: " + buf.remaining() + " < " + expected);
                                return;
                            }
                            Bitmap tile = Bitmap.createBitmap(TILE_PX, TILE_PX, Bitmap.Config.ARGB_8888);
                            tile.copyPixelsFromBuffer(buf);
                            tileCache.put(key, tile);
                            uiHandler.post(TileCanvasView.this::invalidate);
                        } catch (OutOfMemoryError oom) {
                            CrashLogger.error("TILE", "OOM rendering tile; trimming cache", oom);
                            tileCache.trimToSize(Math.max(0, tileCache.size() / 2));
                            System.gc();
                        } catch (Throwable t) {
                            CrashLogger.error("TILE", "Tile render error", t);
                        } finally {
                            pendingTiles.remove(key);
                        }
                    });
                }
            }
        }

        // Draw selection rectangles
        for (RectF r : selectionTwips) {
            canvas.drawRect(twipsToViewX(r.left), twipsToViewY(r.top),
                    twipsToViewX(r.right), twipsToViewY(r.bottom), selectionPaint);
        }

        // Draw Calc cell cursor
        if (cellCursorTwips != null && !cellCursorTwips.isEmpty()) {
            canvas.drawRect(twipsToViewX(cellCursorTwips.left), twipsToViewY(cellCursorTwips.top),
                    twipsToViewX(cellCursorTwips.right), twipsToViewY(cellCursorTwips.bottom), cellPaint);
        }

        // Draw graphic selection box
        if (graphicSelectionTwips != null && !graphicSelectionTwips.isEmpty()) {
            canvas.drawRect(twipsToViewX(graphicSelectionTwips.left), twipsToViewY(graphicSelectionTwips.top),
                    twipsToViewX(graphicSelectionTwips.right), twipsToViewY(graphicSelectionTwips.bottom), graphicPaint);
        }

        // Draw blinking caret
        if (editable && cursorVisible && blinkOn && cursorTwips != null && !cursorTwips.isEmpty()) {
            float cx = twipsToViewX(cursorTwips.left);
            float cy1 = twipsToViewY(cursorTwips.top);
            float cy2 = twipsToViewY(cursorTwips.bottom);
            if (cy2 - cy1 < 12f) cy2 = cy1 + 18f;
            canvas.drawLine(cx, cy1, cx, cy2, cursorPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean handled = scaleDetector.onTouchEvent(event);
        handled = gestureDetector.onTouchEvent(event) || handled;
        return handled || super.onTouchEvent(event);
    }

    public void showSoftKeyboard() {
        requestFocus();
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(this, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    public void sendTextString(CharSequence text) {
        if (engine == null || !engine.isReady() || text == null) return;
        for (int i = 0; i < text.length(); i++) {
            int cp = Character.codePointAt(text, i);
            if (Character.isSupplementaryCodePoint(cp)) i++;
            if (cp == '\n') {
                sendSpecialKey(KeyEvent.KEYCODE_ENTER, 0);
            } else if (cp == '\t') {
                sendSpecialKey(KeyEvent.KEYCODE_TAB, 0);
            } else {
                engine.postKeyEvent(Document.KEY_EVENT_PRESS, cp, 0);
                engine.postKeyEvent(Document.KEY_EVENT_RELEASE, cp, 0);
            }
        }
        if (canvasListener != null) canvasListener.onTextInputActivity();
    }

    public void sendSpecialKey(int androidKeyCode, int lokModifiers) {
        if (engine == null || !engine.isReady()) return;
        int lokKey = mapKeyCode(androidKeyCode);
        int charCode = 0;
        if (androidKeyCode == KeyEvent.KEYCODE_ENTER) charCode = '\r';
        else if (androidKeyCode == KeyEvent.KEYCODE_TAB) charCode = '\t';
        else if (androidKeyCode == KeyEvent.KEYCODE_SPACE) charCode = ' ';
        else if (androidKeyCode == KeyEvent.KEYCODE_DEL) charCode = 0;
        engine.postKeyEvent(Document.KEY_EVENT_PRESS, charCode, lokKey | lokModifiers);
        engine.postKeyEvent(Document.KEY_EVENT_RELEASE, charCode, lokKey | lokModifiers);
        if (canvasListener != null) canvasListener.onTextInputActivity();
    }

    private static int mapKeyCode(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DEL: return 1283;         // KEY_BACKSPACE
            case KeyEvent.KEYCODE_FORWARD_DEL: return 1286; // KEY_DELETE
            case KeyEvent.KEYCODE_ENTER: return 1280;       // KEY_RETURN
            case KeyEvent.KEYCODE_TAB: return 1282;         // KEY_TAB
            case KeyEvent.KEYCODE_ESCAPE: return 1281;      // KEY_ESCAPE
            case KeyEvent.KEYCODE_SPACE: return 1284;       // KEY_SPACE
            case KeyEvent.KEYCODE_DPAD_UP: return 1025;     // KEY_UP
            case KeyEvent.KEYCODE_DPAD_DOWN: return 1024;   // KEY_DOWN
            case KeyEvent.KEYCODE_DPAD_LEFT: return 1026;   // KEY_LEFT
            case KeyEvent.KEYCODE_DPAD_RIGHT: return 1027;  // KEY_RIGHT
            case KeyEvent.KEYCODE_MOVE_HOME: return 1028;   // KEY_HOME
            case KeyEvent.KEYCODE_MOVE_END: return 1029;    // KEY_END
            case KeyEvent.KEYCODE_PAGE_UP: return 1030;     // KEY_PAGEUP
            case KeyEvent.KEYCODE_PAGE_DOWN: return 1031;   // KEY_PAGEDOWN
            default:
                if (keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z) {
                    return 512 + (keyCode - KeyEvent.KEYCODE_A);
                }
                return 0;
        }
    }

    @Override
    public boolean onCheckIsTextEditor() {
        return editable;
    }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo outAttrs) {
        outAttrs.inputType = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_UNSPECIFIED;
        return new BaseInputConnection(this, false) {
            @Override
            public boolean commitText(CharSequence text, int newCursorPosition) {
                sendTextString(text);
                return true;
            }

            @Override
            public boolean deleteSurroundingText(int beforeLength, int afterLength) {
                for (int i = 0; i < beforeLength; i++) {
                    sendSpecialKey(KeyEvent.KEYCODE_DEL, 0);
                }
                for (int i = 0; i < afterLength; i++) {
                    sendSpecialKey(KeyEvent.KEYCODE_FORWARD_DEL, 0);
                }
                return true;
            }

            @Override
            public boolean sendKeyEvent(KeyEvent event) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    int kc = event.getKeyCode();
                    int uni = event.getUnicodeChar();
                    if (kc == KeyEvent.KEYCODE_DEL || kc == KeyEvent.KEYCODE_FORWARD_DEL
                            || kc == KeyEvent.KEYCODE_ENTER || kc == KeyEvent.KEYCODE_TAB
                            || kc == KeyEvent.KEYCODE_DPAD_UP || kc == KeyEvent.KEYCODE_DPAD_DOWN
                            || kc == KeyEvent.KEYCODE_DPAD_LEFT || kc == KeyEvent.KEYCODE_DPAD_RIGHT
                            || kc == KeyEvent.KEYCODE_ESCAPE) {
                        sendSpecialKey(kc, event.isCtrlPressed() ? Document.KEYBOARD_MODIFIER_MOD1 : 0);
                        return true;
                    } else if (uni != 0 && !event.isCtrlPressed()) {
                        engine.postKeyEvent(Document.KEY_EVENT_PRESS, uni, 0);
                        engine.postKeyEvent(Document.KEY_EVENT_RELEASE, uni, 0);
                        return true;
                    } else if (event.isCtrlPressed()) {
                        sendSpecialKey(kc, Document.KEYBOARD_MODIFIER_MOD1
                                | (event.isShiftPressed() ? Document.KEYBOARD_MODIFIER_SHIFT : 0));
                        return true;
                    }
                }
                return super.sendKeyEvent(event);
            }
        };
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (editable && engine != null && engine.isReady()) {
            if (event.isCtrlPressed()) {
                sendSpecialKey(keyCode, Document.KEYBOARD_MODIFIER_MOD1
                        | (event.isShiftPressed() ? Document.KEYBOARD_MODIFIER_SHIFT : 0));
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DEL || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_TAB || keyCode == KeyEvent.KEYCODE_DPAD_UP
                    || keyCode == KeyEvent.KEYCODE_DPAD_DOWN || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                    || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                sendSpecialKey(keyCode, 0);
                return true;
            }
            int uni = event.getUnicodeChar();
            if (uni != 0) {
                engine.postKeyEvent(Document.KEY_EVENT_PRESS, uni, 0);
                engine.postKeyEvent(Document.KEY_EVENT_RELEASE, uni, 0);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }
}
