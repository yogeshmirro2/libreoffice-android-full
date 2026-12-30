package org.libreoffice.desktop.android;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.NumberPicker;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import org.json.JSONException;
import org.json.JSONObject;
import org.libreoffice.kit.Document;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class EditorActivity extends AppCompatActivity implements LOEngine.Listener {
    public static final String EXTRA_DISPLAY_NAME = "display_name";
    public static final String EXTRA_TARGET_EXT = "target_ext";
    public static final String EXTRA_IS_NEW = "is_new";

    private static final String[] FONT_FAMILIES = {
            "Liberation Sans", "Liberation Serif", "Liberation Mono",
            "Liberation Sans Narrow", "Caladea", "Carlito",
            "OpenSymbol", "Arial", "Times New Roman", "Courier New",
            "Georgia", "Verdana", "Roboto", "Noto Sans", "DejaVu Sans"
    };

    private static final String[] FONT_SIZES = {
            "6", "7", "8", "9", "10", "10.5", "11", "12", "14", "16",
            "18", "20", "22", "24", "28", "32", "36", "40", "48", "56", "64", "72", "96"
    };

    private static final int[] PALETTE_COLORS = {
            0xFF000000, 0xFF424242, 0xFF757575, 0xFFBDBDBD, 0xFFFFFFFF,
            0xFFC62828, 0xFFE53935, 0xFFEF5350, 0xFFFFCDD2, 0xFFD84315,
            0xFFEF6C00, 0xFFFB8C00, 0xFFFDD835, 0xFFFFF59D, 0xFF558B2F,
            0xFF2E7D32, 0xFF43A047, 0xFFA5D6A7, 0xFF00838F, 0xFF0277BD,
            0xFF1565C0, 0xFF1E88E5, 0xFF90CAF9, 0xFF4527A0, 0xFF6A1B9A,
            0xFFAD1457, 0xFFF48FB1, 0xFF5D4037, 0xFF37474F, 0xFF000000
    };

    private static final String[] SPECIAL_SYMBOLS = {
            "₹", "€", "£", "¥", "$", "¢", "©", "®", "™", "§", "¶", "°", "±",
            "×", "÷", "≈", "≠", "≤", "≥", "∞", "√", "∑", "∏", "∫", "π", "α",
            "β", "γ", "δ", "θ", "λ", "μ", "Ω", "→", "←", "↑", "↓", "↔", "⇒",
            "•", "◦", "▪", "★", "☆", "✓", "✗", "…", "—", "–", "“", "”", "‘", "’"
    };

    private LOEngine engine;
    private TileCanvasView canvasView;
    private ProgressBar loadingBar;
    private TextView tvTitle, tvZoom, tvStatus, tvCellAddress;
    private EditText etFormula;
    private LinearLayout ribbonTabsContainer, ribbonActionsContainer, formulaBar, partsBar, quickKeyBar;
    private HorizontalScrollView ribbonScroll;

    private Uri sourceUri;
    private File workingFile;
    private String displayName = "Document";
    private String targetExt = "odt";
    private int docType = Document.DOCTYPE_TEXT;
    private int currentPart = 0;
    private int partCount = 1;
    private boolean isDirty = false;
    private boolean isEditable = true;
    private String activeTab = "Home";
    private String pendingSaveFormat = "odt";
    private String pendingPasswordUrl = null;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final ActivityResultLauncher<Intent> insertImageLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri imgUri = result.getData().getData();
                    if (imgUri != null) insertImageFromUri(imgUri);
                }
            });

    private final ActivityResultLauncher<Intent> saveAsLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri destUri = result.getData().getData();
                    if (destUri != null) exportToUri(destUri, pendingSaveFormat);
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_editor);

        sourceUri = getIntent().getData();
        displayName = getIntent().getStringExtra(EXTRA_DISPLAY_NAME);
        targetExt = getIntent().getStringExtra(EXTRA_TARGET_EXT);
        if (sourceUri == null) {
            Toast.makeText(this, "No document specified.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (displayName == null || displayName.isEmpty()) {
            displayName = FileHelper.getDisplayName(this, sourceUri);
        }
        if (targetExt == null || targetExt.isEmpty()) {
            targetExt = FileHelper.guessExtension(this, sourceUri, displayName);
        }

        bindViews();
        setupTopBar();
        setupFormulaBar();
        setupQuickKeyBar();
        setupBackHandler();

        engine = new LOEngine();
        engine.setListener(this);
        canvasView.attachEngine(engine, new TileCanvasView.CanvasListener() {
            @Override public void onUserInteraction() {}
            @Override public void onZoomChanged(float zoom) {
                tvZoom.setText(Math.round(zoom * 100f) + "%");
            }
            @Override public void onTextInputActivity() { markDirty(true); }
        });

        prepareAndLoadDocument(null);
    }

    private void bindViews() {
        canvasView = findViewById(R.id.tile_canvas);
        loadingBar = findViewById(R.id.pb_loading);
        tvTitle = findViewById(R.id.tv_doc_title);
        tvZoom = findViewById(R.id.tv_zoom);
        tvStatus = findViewById(R.id.tv_status);
        tvCellAddress = findViewById(R.id.tv_cell_address);
        etFormula = findViewById(R.id.et_formula);
        ribbonTabsContainer = findViewById(R.id.ribbon_tabs);
        ribbonActionsContainer = findViewById(R.id.ribbon_actions);
        ribbonScroll = findViewById(R.id.ribbon_scroll);
        formulaBar = findViewById(R.id.formula_bar);
        partsBar = findViewById(R.id.parts_bar);
        quickKeyBar = findViewById(R.id.quick_key_bar);
        updateTitle();
    }

    private void setupTopBar() {
        findViewById(R.id.btn_back).setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        setColibreBtn(findViewById(R.id.btn_undo), "undo", "Undo", v -> uno(".uno:Undo"));
        setColibreBtn(findViewById(R.id.btn_redo), "redo", "Redo", v -> uno(".uno:Redo"));
        setColibreBtn(findViewById(R.id.btn_save), "save", "Save", v -> saveCurrentDocument());
        setColibreBtn(findViewById(R.id.btn_export_pdf), "exportdirecttopdf", "PDF", v -> launchSaveAs("pdf"));

        findViewById(R.id.btn_more).setOnClickListener(this::showMoreMenu);
        tvZoom.setOnClickListener(v -> canvasView.fitWidth());
        findViewById(R.id.btn_zoom_in).setOnClickListener(v -> canvasView.zoomBy(1.25f));
        findViewById(R.id.btn_zoom_out).setOnClickListener(v -> canvasView.zoomBy(0.8f));
        findViewById(R.id.btn_toggle_keys).setOnClickListener(v -> {
            quickKeyBar.setVisibility(quickKeyBar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        });
    }

    private void setColibreBtn(ImageButton btn, String icon, String desc, View.OnClickListener listener) {
        Drawable d = ColibreIcons.get(this, icon);
        if (d != null) btn.setImageDrawable(d);
        btn.setContentDescription(desc);
        btn.setOnClickListener(listener);
    }

    private void setupFormulaBar() {
        findViewById(R.id.btn_formula_apply).setOnClickListener(v -> {
            String txt = etFormula.getText().toString();
            if (!txt.isEmpty()) {
                canvasView.sendTextString(txt);
                canvasView.sendSpecialKey(KeyEvent.KEYCODE_ENTER, 0);
            }
        });
    }

    private void setupQuickKeyBar() {
        String[][] keys = {
                {"Esc", "ESC"}, {"Tab", "TAB"}, {"←", "LEFT"}, {"↓", "DOWN"},
                {"↑", "UP"}, {"→", "RIGHT"}, {"Ctrl+A", "CA"}, {"Ctrl+C", "CC"},
                {"Ctrl+V", "CV"}, {"Ctrl+X", "CX"}, {"Ctrl+Z", "CZ"}, {"Ctrl+Y", "CY"},
                {"⌫", "BS"}, {"↵", "ENT"}, {"⌨", "KB"}
        };
        float d = getResources().getDisplayMetrics().density;
        for (String[] k : keys) {
            Button b = new Button(this);
            b.setText(k[0]);
            b.setAllCaps(false);
            b.setTextSize(11f);
            b.setTextColor(0xFF1F2937);
            b.setBackgroundResource(R.drawable.bg_quick_key);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding((int) (10 * d), (int) (4 * d), (int) (10 * d), (int) (4 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, (int) (32 * d));
            lp.setMargins((int) (2 * d), 0, (int) (2 * d), 0);
            b.setLayoutParams(lp);
            final String code = k[1];
            b.setOnClickListener(v -> handleQuickKey(code));
            quickKeyBar.addView(b);
        }
    }

    private void handleQuickKey(String code) {
        switch (code) {
            case "ESC": canvasView.sendSpecialKey(KeyEvent.KEYCODE_ESCAPE, 0); break;
            case "TAB": canvasView.sendSpecialKey(KeyEvent.KEYCODE_TAB, 0); break;
            case "LEFT": canvasView.sendSpecialKey(KeyEvent.KEYCODE_DPAD_LEFT, 0); break;
            case "DOWN": canvasView.sendSpecialKey(KeyEvent.KEYCODE_DPAD_DOWN, 0); break;
            case "UP": canvasView.sendSpecialKey(KeyEvent.KEYCODE_DPAD_UP, 0); break;
            case "RIGHT": canvasView.sendSpecialKey(KeyEvent.KEYCODE_DPAD_RIGHT, 0); break;
            case "BS": canvasView.sendSpecialKey(KeyEvent.KEYCODE_DEL, 0); break;
            case "ENT": canvasView.sendSpecialKey(KeyEvent.KEYCODE_ENTER, 0); break;
            case "CA": uno(".uno:SelectAll"); break;
            case "CC": copySelectionToClipboard(); break;
            case "CX": copySelectionToClipboard(); uno(".uno:Cut"); break;
            case "CV": pasteFromClipboard(); break;
            case "CZ": uno(".uno:Undo"); break;
            case "CY": uno(".uno:Redo"); break;
            case "KB": canvasView.showSoftKeyboard(); break;
        }
    }

    private void setupBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (isDirty) {
                    new AlertDialog.Builder(EditorActivity.this)
                            .setTitle("Unsaved Changes")
                            .setMessage("Save \"" + displayName + "\" before closing?")
                            .setPositiveButton("Save", (d, w) -> {
                                saveCurrentDocument();
                                finish();
                            })
                            .setNeutralButton("Discard", (d, w) -> finish())
                            .setNegativeButton("Cancel", null)
                            .show();
                } else {
                    finish();
                }
            }
        });
    }

    private void prepareAndLoadDocument(final String password) {
        loadingBar.setVisibility(View.VISIBLE);
        tvStatus.setText("Loading LibreOffice engine...");
        new Thread(() -> {
            try {
                if (workingFile == null) {
                    if ("file".equals(sourceUri.getScheme()) && sourceUri.getPath() != null) {
                        File src = new File(sourceUri.getPath());
                        if (!src.canRead()) {
                            throw new SecurityException("Cannot read file (permission denied?): " + src.getAbsolutePath());
                        }
                        workingFile = src;
                    } else {
                        workingFile = FileHelper.copyUriToCache(EditorActivity.this, sourceUri, targetExt);
                    }
                }
                engine.initAndLoad(EditorActivity.this, workingFile.getAbsolutePath(), password);
            } catch (Throwable e) {
                CrashLogger.error("EDITOR", "Failed preparing document", e);
                final String msg = e.getClass().getSimpleName() + ": " + e.getMessage();
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    tvStatus.setText("Error: " + msg);
                    if (isFinishing() || isDestroyed()) return;
                    new AlertDialog.Builder(EditorActivity.this)
                            .setTitle("Failed to Open")
                            .setMessage(msg + "\n\nFile: " + displayName)
                            .setPositiveButton("Logs", (d, w) -> {
                                startActivity(new Intent(EditorActivity.this, DiagnosticsActivity.class));
                                finish();
                            })
                            .setNeutralButton("Copy", (d, w) -> {
                                ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                                if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("LO Error", msg));
                                Toast.makeText(EditorActivity.this, "Error copied", Toast.LENGTH_SHORT).show();
                                finish();
                            })
                            .setNegativeButton("Close", (d, w) -> finish())
                            .show();
                });
            }
        }).start();
    }

    // --- LOEngine.Listener ---
    @Override
    public void onDocumentLoaded(int docType, long widthTwips, long heightTwips, int parts, int currentPart) {
        if (isFinishing() || isDestroyed()) return;
        this.docType = docType;
        this.partCount = parts;
        this.currentPart = currentPart;
        loadingBar.setVisibility(View.GONE);
        canvasView.setDocumentSize(widthTwips, heightTwips, true);

        boolean isCalc = (docType == Document.DOCTYPE_SPREADSHEET);
        boolean isSlides = (docType == Document.DOCTYPE_PRESENTATION || docType == Document.DOCTYPE_DRAWING);
        formulaBar.setVisibility(isCalc ? View.VISIBLE : View.GONE);

        String modName = moduleName(docType);
        tvStatus.setText(modName + " • Ready (" + parts + (isCalc ? " sheet" : isSlides ? " slide" : " part") + (parts > 1 ? "s" : "") + ")");
        buildRibbonTabs();
        refreshPartsBar();
    }

    @Override
    public void onDocumentLoadFailed(String error) {
        loadingBar.setVisibility(View.GONE);
        tvStatus.setText("Load failed");
        if (isFinishing() || isDestroyed()) return;
        final String safeErr = (error == null || error.isEmpty()) ? "Unknown error opening document." : error;
        new AlertDialog.Builder(this)
                .setTitle("Cannot Open Document")
                .setMessage(safeErr + "\n\nCheck Diagnostics & Logs for details.")
                .setPositiveButton("Logs", (d, w) -> {
                    startActivity(new Intent(this, DiagnosticsActivity.class));
                    finish();
                })
                .setNeutralButton("Copy", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("LO Error", safeErr));
                    Toast.makeText(this, "Error copied", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .setNegativeButton("Close", (d, w) -> finish())
                .show();
    }

    @Override
    public void onPasswordRequired(String url, boolean forModify) {
        if (isFinishing() || isDestroyed()) return;
        pendingPasswordUrl = url;
        loadingBar.setVisibility(View.GONE);
        EditText et = new EditText(this);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setHint("Document password");
        new AlertDialog.Builder(this)
                .setTitle(forModify ? "Password to Modify" : "Password Required")
                .setView(et)
                .setCancelable(false)
                .setPositiveButton("Unlock", (d, w) -> {
                    loadingBar.setVisibility(View.VISIBLE);
                    engine.submitPasswordAndRetry(pendingPasswordUrl, et.getText().toString(), false);
                })
                .setNegativeButton("Cancel", (d, w) -> {
                    engine.submitPasswordAndRetry(pendingPasswordUrl, null, true);
                    finish();
                })
                .show();
    }

    @Override
    public void onCallback(int signal, String payload) {
        switch (signal) {
            case Document.CALLBACK_INVALIDATE_TILES:
                canvasView.invalidateRegion(parseRect(payload));
                break;
            case Document.CALLBACK_INVALIDATE_VISIBLE_CURSOR:
                canvasView.setCursorRect(parseRect(payload));
                break;
            case Document.CALLBACK_CURSOR_VISIBLE:
                canvasView.setCursorVisible("true".equalsIgnoreCase(payload));
                break;
            case Document.CALLBACK_TEXT_SELECTION:
                canvasView.setSelectionRects(parseRectList(payload));
                break;
            case Document.CALLBACK_CELL_CURSOR:
                canvasView.setCellCursor(parseRect(payload));
                break;
            case Document.CALLBACK_GRAPHIC_SELECTION:
                canvasView.setGraphicSelection(parseRect(payload));
                break;
            case Document.CALLBACK_CELL_ADDRESS:
                if (payload != null) tvCellAddress.setText(payload);
                break;
            case Document.CALLBACK_CELL_FORMULA:
                if (payload != null && !etFormula.hasFocus()) etFormula.setText(payload);
                break;
            case Document.CALLBACK_DOCUMENT_SIZE_CHANGED:
                engine.postTask(() -> {
                    long[] sz = engine.getDocumentSizeSync();
                    mainHandler.post(() -> canvasView.setDocumentSize(sz[0], sz[1], false));
                });
                break;
            case Document.CALLBACK_SET_PART:
                try {
                    currentPart = Integer.parseInt(payload.trim());
                } catch (Exception ignored) {}
                refreshPartsBar();
                canvasView.invalidateAllTiles();
                break;
            case Document.CALLBACK_SEARCH_NOT_FOUND:
                Toast.makeText(this, "Not found: " + payload, Toast.LENGTH_SHORT).show();
                break;
            case Document.CALLBACK_HYPERLINK_CLICKED:
                if (payload != null && (payload.startsWith("http://") || payload.startsWith("https://"))) {
                    new AlertDialog.Builder(this)
                            .setTitle("Hyperlink")
                            .setMessage(payload)
                            .setPositiveButton("Open", (d, w) -> {
                                try {
                                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(payload)));
                                } catch (Exception ignored) {}
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                }
                break;
            case Document.CALLBACK_UNO_COMMAND_RESULT:
                CrashLogger.log("UNO_RES", String.valueOf(payload));
                break;
            case Document.CALLBACK_ERROR:
                CrashLogger.log("ENGINE_ERR", String.valueOf(payload));
                Toast.makeText(this, "Engine notice: " + payload, Toast.LENGTH_SHORT).show();
                break;
            case Document.CALLBACK_STATUS_INDICATOR_START:
                loadingBar.setVisibility(View.VISIBLE);
                break;
            case Document.CALLBACK_STATUS_INDICATOR_FINISH:
                loadingBar.setVisibility(View.GONE);
                break;
        }
    }

    @Override
    public void onDocumentClosed() {}

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (engine != null) engine.closeDocument();
    }

    // --- Ribbon Tabs ---
    private void buildRibbonTabs() {
        ribbonTabsContainer.removeAllViews();
        List<String> tabs = new ArrayList<>();
        tabs.add("Home");
        tabs.add("Insert");
        if (docType == Document.DOCTYPE_SPREADSHEET) tabs.add("Calc");
        if (docType == Document.DOCTYPE_PRESENTATION || docType == Document.DOCTYPE_DRAWING) tabs.add("Slides");
        tabs.add("Layout");
        tabs.add("Table");
        tabs.add("Review");
        tabs.add("View");

        float d = getResources().getDisplayMetrics().density;
        for (String t : tabs) {
            TextView tv = new TextView(this);
            tv.setText(t);
            tv.setTextSize(13f);
            tv.setGravity(Gravity.CENTER);
            tv.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
            boolean selected = t.equals(activeTab);
            tv.setTextColor(selected ? 0xFF1565C0 : 0xFF4B5563);
            tv.setBackgroundResource(selected ? R.drawable.bg_ribbon_tab_active : R.drawable.bg_ribbon_tab);
            tv.setOnClickListener(v -> {
                activeTab = t;
                buildRibbonTabs();
                populateRibbonActions(t);
                ribbonScroll.scrollTo(0, 0);
            });
            ribbonTabsContainer.addView(tv);
        }
        populateRibbonActions(activeTab);
    }

    private void populateRibbonActions(String tab) {
        ribbonActionsContainer.removeAllViews();
        switch (tab) {
            case "Home":
                addBtn("bold", "Bold", () -> uno(".uno:Bold"));
                addBtn("italic", "Italic", () -> uno(".uno:Italic"));
                addBtn("underline", "Under", () -> uno(".uno:Underline"));
                addBtn("strikeout", "Strike", () -> uno(".uno:Strikeout"));
                addBtn("superscript", "Super", () -> uno(".uno:SuperScript"));
                addBtn("subscript", "Sub", () -> uno(".uno:SubScript"));
                addBtn("fontdialog", "Font", this::showFontFamilyDialog);
                addBtn("grow", "Size", this::showFontSizeDialog);
                addBtn("grow", "A+", () -> uno(".uno:Grow"));
                addBtn("shrink", "A-", () -> uno(".uno:Shrink"));
                addBtn("color", "Color", () -> showColorDialog(false));
                addBtn("backcolor", "Highlight", () -> showColorDialog(true));
                addBtn("resetattributes", "Clear", () -> uno(".uno:ResetAttributes"));
                addBtn("formatpaintbrush", "Brush", () -> uno(".uno:FormatPaintbrush"));
                addBtn("alignleft", "Left", () -> uno(".uno:LeftPara"));
                addBtn("alignhorizontalcenter", "Center", () -> uno(".uno:CenterPara"));
                addBtn("alignright", "Right", () -> uno(".uno:RightPara"));
                addBtn("alignblock", "Justify", () -> uno(".uno:JustifyPara"));
                addBtn("defaultbullet", "Bullets", () -> uno(".uno:DefaultBullet"));
                addBtn("defaultnumbering", "Number", () -> uno(".uno:DefaultNumbering"));
                addBtn("incrementindent", "Indent+", () -> uno(".uno:IncrementIndent"));
                addBtn("decrementindent", "Indent-", () -> uno(".uno:DecrementIndent"));
                addBtn("spacepara15", "Spacing", this::showLineSpacingDialog);
                addBtn("cut", "Cut", () -> { copySelectionToClipboard(); uno(".uno:Cut"); });
                addBtn("copy", "Copy", this::copySelectionToClipboard);
                addBtn("paste", "Paste", this::pasteFromClipboard);
                addBtn("pasteunformatted", "Paste Txt", () -> uno(".uno:PasteUnformatted"));
                addBtn("selectall", "Sel All", () -> uno(".uno:SelectAll"));
                addBtn("searchdialog", "Find", this::showFindReplaceDialog);
                break;

            case "Insert":
                addBtn("inserttable", "Table", this::showInsertTableDialog);
                addBtn("insertgraphic", "Image", this::launchInsertImage);
                addBtn("insertpagebreak", "Pg Break", () -> uno(".uno:InsertPagebreak"));
                addBtn("inserthyperlink", "Link", this::showHyperlinkDialog);
                addBtn("showannotations", "Comment", this::showInsertCommentDialog);
                addBtn("insertheader", "Header", () -> uno(".uno:InsertPageHeader"));
                addBtn("insertfooter", "Footer", () -> uno(".uno:InsertPageFooter"));
                addBtn("insertpagenumberfield", "Page #", () -> uno(".uno:InsertPageNumberField"));
                addBtn("datefield", "Date", () -> uno(".uno:InsertDateField"));
                addBtn("insertfootnote", "Footnote", () -> uno(".uno:InsertFootnote"));
                addBtn("insertsymbol", "Symbol", this::showSymbolDialog);
                addBtn("drawchart", "Chart", () -> uno(".uno:InsertObjectChart"));
                addBtn("rect", "Shapes", this::showShapesDialog);
                addBtn("text", "Text Box", () -> uno(".uno:DrawText"));
                addBtn("fontworkgalleryfloater", "WordArt", () -> uno(".uno:FontworkGalleryFloater"));
                addBtn("insertmath", "Formula", () -> uno(".uno:InsertObjectStarMath"));
                break;

            case "Calc":
                addBtn("insertspreadsheet", "+Sheet", () -> { uno(".uno:Insert"); mainHandler.postDelayed(this::refreshPartsBar, 500); });
                addBtn("remove", "-Sheet", () -> { uno(".uno:Remove"); mainHandler.postDelayed(this::refreshPartsBar, 500); });
                addBtn("insertrowsafter", "+Row", () -> uno(".uno:InsertRowsAfter"));
                addBtn("insertcolumnsafter", "+Col", () -> uno(".uno:InsertColumnsAfter"));
                addBtn("deleterows", "-Row", () -> uno(".uno:DeleteRows"));
                addBtn("deletecolumns", "-Col", () -> uno(".uno:DeleteColumns"));
                addBtn("togglemergecells", "Merge", () -> uno(".uno:ToggleMergeCells"));
                addBtn("wraptext", "Wrap", () -> uno(".uno:WrapText"));
                addBtn("freezepanes", "Freeze", () -> uno(".uno:FreezePanes"));
                addBtn("sortascending", "Sort A-Z", () -> uno(".uno:SortAscending"));
                addBtn("sortdescending", "Sort Z-A", () -> uno(".uno:SortDescending"));
                addBtn("datafilterautofilter", "Filter", () -> uno(".uno:DataFilterAutoFilter"));
                addBtn("numberformatcurrency", "Currency", () -> uno(".uno:NumberFormatCurrency"));
                addBtn("numberformatpercent", "Percent", () -> uno(".uno:NumberFormatPercent"));
                addBtn("numberformatdecimal", "Decimal", () -> uno(".uno:NumberFormatDecimal"));
                addBtn("numberformatincdecimals", ".0+", () -> uno(".uno:NumberFormatIncDecimals"));
                addBtn("numberformatdecdecimals", ".0-", () -> uno(".uno:NumberFormatDecDecimals"));
                addBtn("numberformatdate", "Date Fmt", () -> uno(".uno:NumberFormatDate"));
                addBtn("autosum", "AutoSum", () -> uno(".uno:AutoSum"));
                addBtn("toggleformula", "Formulas", () -> uno(".uno:ToggleFormula"));
                addBtn("togglesheetgrid", "Gridlines", () -> uno(".uno:ToggleSheetGrid"));
                addBtn("aligntop", "Top", () -> uno(".uno:AlignTop"));
                addBtn("alignverticalcenter", "Middle", () -> uno(".uno:AlignVCenter"));
                addBtn("alignbottom", "Bottom", () -> uno(".uno:AlignBottom"));
                break;

            case "Slides":
                addBtn("presentation", "Present", this::startSlideshow);
                addBtn("insertslide", "New Slide", () -> { uno(".uno:InsertPage"); mainHandler.postDelayed(this::refreshPartsBar, 500); });
                addBtn("duplicateslide", "Duplicate", () -> { uno(".uno:DuplicatePage"); mainHandler.postDelayed(this::refreshPartsBar, 500); });
                addBtn("deleteslide", "Delete", () -> { uno(".uno:DeletePage"); mainHandler.postDelayed(this::refreshPartsBar, 500); });
                addBtn("hideslide", "Hide", () -> uno(".uno:HideSlide"));
                addBtn("text", "Text Box", () -> uno(".uno:DrawText"));
                addBtn("rect", "Shapes", this::showShapesDialog);
                addBtn("insertgraphic", "Image", this::launchInsertImage);
                addBtn("bringtofront", "Front", () -> uno(".uno:BringToFront"));
                addBtn("sendtoback", "Back", () -> uno(".uno:SendToBack"));
                addBtn("group", "Group", () -> uno(".uno:FormatGroup"));
                addBtn("ungroup", "Ungroup", () -> uno(".uno:FormatUngroup"));
                addBtn("rotateleft", "Rot L", () -> uno(".uno:RotateLeft"));
                addBtn("rotateright", "Rot R", () -> uno(".uno:RotateRight"));
                break;

            case "Layout":
                addBtn("pagedialog", "Styles", this::showStylesDialog);
                addBtn("pagemargin", "Margins", this::showPageMarginNotice);
                addBtn("pagecolumntype", "Cols", () -> uno(".uno:InsertColumnBreak"));
                addBtn("spacepara1", "Line 1.0", () -> uno(".uno:SpacePara1"));
                addBtn("spacepara15", "Line 1.5", () -> uno(".uno:SpacePara15"));
                addBtn("spacepara2", "Line 2.0", () -> uno(".uno:SpacePara2"));
                addBtn("paraspaceincrease", "Para +", () -> uno(".uno:ParaspaceIncrease"));
                addBtn("paraspacedecrease", "Para -", () -> uno(".uno:ParaspaceDecrease"));
                addBtn("paralefttoright", "LTR", () -> uno(".uno:ParaLeftToRight"));
                addBtn("pararighttoleft", "RTL", () -> uno(".uno:ParaRightToLeft"));
                addBtn("ruler", "Ruler", () -> uno(".uno:Ruler"));
                addBtn("controlcodes", "Marks", () -> uno(".uno:ControlCodes"));
                addBtn("printlayout", "Print View", () -> uno(".uno:PrintLayout"));
                addBtn("browseview", "Web View", () -> uno(".uno:BrowseView"));
                break;

            case "Table":
                addBtn("inserttable", "New Tbl", this::showInsertTableDialog);
                addBtn("insertrowsbefore", "Row ↑", () -> uno(".uno:InsertRowsBefore"));
                addBtn("insertrowsafter", "Row ↓", () -> uno(".uno:InsertRowsAfter"));
                addBtn("insertcolumnsbefore", "Col ←", () -> uno(".uno:InsertColumnsBefore"));
                addBtn("insertcolumnsafter", "Col →", () -> uno(".uno:InsertColumnsAfter"));
                addBtn("deleterows", "Del Row", () -> uno(".uno:DeleteRows"));
                addBtn("deletecolumns", "Del Col", () -> uno(".uno:DeleteColumns"));
                addBtn("deletetable", "Del Tbl", () -> uno(".uno:DeleteTable"));
                addBtn("togglemergecells", "Merge", () -> uno(".uno:MergeCells"));
                addBtn("splitcell", "Split", () -> uno(".uno:SplitCell"));
                addBtn("distributerows", "Eq Rows", () -> uno(".uno:DistributeRows"));
                addBtn("distributecolumns", "Eq Cols", () -> uno(".uno:DistributeColumns"));
                addBtn("selecttable", "Select", () -> uno(".uno:SelectTable"));
                addBtn("aligntop", "Top", () -> uno(".uno:CellVertTop"));
                addBtn("alignverticalcenter", "Mid", () -> uno(".uno:CellVertCenter"));
                addBtn("alignbottom", "Bot", () -> uno(".uno:CellVertBottom"));
                break;

            case "Review":
                addBtn("trackchanges", "Track", () -> uno(".uno:TrackChanges"));
                addBtn("showtrackedchanges", "Show Chg", () -> uno(".uno:ShowTrackedChanges"));
                addBtn("accepttrackedchange", "Accept", () -> uno(".uno:AcceptTrackedChange"));
                addBtn("rejecttrackedchange", "Reject", () -> uno(".uno:RejectTrackedChange"));
                addBtn("acceptalltrackedchanges", "Accept All", () -> uno(".uno:AcceptAllTrackedChanges"));
                addBtn("rejectalltrackedchanges", "Reject All", () -> uno(".uno:RejectAllTrackedChanges"));
                addBtn("nexttrackedchange", "Next Chg", () -> uno(".uno:NextTrackedChange"));
                addBtn("previoustrackedchange", "Prev Chg", () -> uno(".uno:PreviousTrackedChange"));
                addBtn("showannotations", "Add Note", this::showInsertCommentDialog);
                addBtn("nextannotation", "Next Note", () -> uno(".uno:NextAnnotation"));
                addBtn("previousannotation", "Prev Note", () -> uno(".uno:PreviousAnnotation"));
                addBtn("deleteannotation", "Del Note", () -> uno(".uno:DeleteAnnotation"));
                addBtn("spellonline", "AutoSpell", () -> uno(".uno:SpellOnline"));
                addBtn("searchdialog", "Find", this::showFindReplaceDialog);
                break;

            case "View":
                addBtn("zoomin", "Zoom +", () -> canvasView.zoomBy(1.25f));
                addBtn("zoomout", "Zoom -", () -> canvasView.zoomBy(0.8f));
                addBtn("zoomoptimal", "Fit Width", () -> canvasView.fitWidth());
                addBtn("zoom100percent", "100%", () -> canvasView.setZoomLevel(1.0f));
                addBtn("controlcodes", "Marks", () -> uno(".uno:ControlCodes"));
                addBtn("ruler", "Ruler", () -> uno(".uno:Ruler"));
                addBtn("togglesheetgrid", "Bounds", () -> uno(".uno:ViewBounds"));
                addBtn("editdoc", isEditable ? "Read Only" : "Edit Mode", () -> {
                    isEditable = !isEditable;
                    canvasView.setEditable(isEditable);
                    populateRibbonActions("View");
                    Toast.makeText(this, isEditable ? "Edit mode ON" : "Read-only mode", Toast.LENGTH_SHORT).show();
                });
                addBtn("reload", "Refresh", () -> canvasView.invalidateAllTiles());
                addBtn("advancedmode", "All UNO", this::showUnoExplorerDialog);
                addBtn("print", "Print", this::printDocument);
                addBtn("exportdirecttopdf", "PDF", () -> launchSaveAs("pdf"));
                break;
        }
    }

    private void addBtn(String icon, String label, Runnable action) {
        View v = LayoutInflater.from(this).inflate(R.layout.item_ribbon_action, ribbonActionsContainer, false);
        ImageView iv = v.findViewById(R.id.iv_action_icon);
        Drawable d = ColibreIcons.get(this, icon);
        if (d != null) iv.setImageDrawable(d);
        else iv.setImageResource(android.R.drawable.ic_menu_manage);
        ((TextView) v.findViewById(R.id.tv_action_label)).setText(label);
        v.setOnClickListener(view -> {
            if (!engine.isReady()) return;
            action.run();
        });
        ribbonActionsContainer.addView(v);
    }

    private void refreshPartsBar() {
        if (!engine.isReady()) return;
        engine.postTask(() -> {
            List<String> names = engine.getPartNamesSync();
            int cur = engine.getPartSync();
            mainHandler.post(() -> {
                partCount = names.size();
                currentPart = cur;
                if (names.size() <= 1 && docType != Document.DOCTYPE_SPREADSHEET
                        && docType != Document.DOCTYPE_PRESENTATION) {
                    partsBar.setVisibility(View.GONE);
                    return;
                }
                partsBar.setVisibility(View.VISIBLE);
                partsBar.removeAllViews();
                float d = getResources().getDisplayMetrics().density;
                for (int i = 0; i < names.size(); i++) {
                    final int idx = i;
                    TextView tv = new TextView(this);
                    tv.setText(names.get(i));
                    tv.setTextSize(12f);
                    tv.setPadding((int) (12 * d), (int) (5 * d), (int) (12 * d), (int) (5 * d));
                    boolean active = (i == currentPart);
                    tv.setTextColor(active ? Color.WHITE : 0xFF374151);
                    tv.setBackgroundResource(active ? R.drawable.bg_part_active : R.drawable.bg_part_idle);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.setMargins((int) (3 * d), 0, (int) (3 * d), 0);
                    tv.setLayoutParams(lp);
                    tv.setOnClickListener(v -> {
                        engine.setPart(idx);
                        currentPart = idx;
                        refreshPartsBar();
                    });
                    partsBar.addView(tv);
                }
            });
        });
    }

    // --- Dialogs ---
    private void showFontFamilyDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Font Family")
                .setItems(FONT_FAMILIES, (d, which) -> {
                    uno(".uno:CharFontName", LOEngine.prop("CharFontName.FamilyName", "string", FONT_FAMILIES[which]));
                    markDirty(true);
                })
                .show();
    }

    private void showFontSizeDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Font Size (pt)")
                .setItems(FONT_SIZES, (d, which) -> {
                    uno(".uno:FontHeight", LOEngine.prop("FontHeight.Height", "float", Float.parseFloat(FONT_SIZES[which])));
                    markDirty(true);
                })
                .show();
    }

    private void showColorDialog(boolean background) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(background ? (docType == Document.DOCTYPE_SPREADSHEET ? "Cell Fill Color" : "Highlight Color") : "Text Color")
                .setView(root)
                .setNeutralButton("Automatic / None", (d, w) -> {
                    if (background) {
                        if (docType == Document.DOCTYPE_SPREADSHEET)
                            uno(".uno:BackgroundColor", LOEngine.prop("BackgroundColor", "long", -1));
                        else
                            uno(".uno:CharBackColor", LOEngine.prop("CharBackColor", "long", -1));
                    } else {
                        uno(".uno:Color", LOEngine.prop("Color", "long", -1));
                    }
                    markDirty(true);
                })
                .setNegativeButton("Cancel", null)
                .create();

        int cols = 5;
        LinearLayout row = null;
        for (int i = 0; i < PALETTE_COLORS.length; i++) {
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                root.addView(row);
            }
            View swatch = new View(this);
            int c = PALETTE_COLORS[i];
            swatch.setBackgroundColor(c);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, (int) (42 * getResources().getDisplayMetrics().density), 1f);
            lp.setMargins(6, 6, 6, 6);
            swatch.setLayoutParams(lp);
            swatch.setOnClickListener(v -> {
                int rgbOnly = 0x00FFFFFF & c; // LOK expects RGB without alpha
                if (background) {
                    if (docType == Document.DOCTYPE_SPREADSHEET)
                        uno(".uno:BackgroundColor", LOEngine.prop("BackgroundColor", "long", rgbOnly));
                    else
                        uno(".uno:CharBackColor", LOEngine.prop("CharBackColor", "long", rgbOnly));
                } else {
                    uno(".uno:Color", LOEngine.prop("Color", "long", rgbOnly));
                }
                markDirty(true);
                dialog.dismiss();
            });
            row.addView(swatch);
        }
        dialog.show();
    }

    private void showLineSpacingDialog() {
        String[] labels = {"Single (1.0)", "1.15×", "1.5×", "Double (2.0)"};
        new AlertDialog.Builder(this)
                .setTitle("Line Spacing")
                .setItems(labels, (d, which) -> {
                    if (which == 0) uno(".uno:SpacePara1");
                    else if (which == 1) {
                        JSONObject args = new JSONObject();
                        LOEngine.putProp(args, "LineSpacing.Mode", "short", 0);
                        LOEngine.putProp(args, "LineSpacing.Height", "short", 115);
                        uno(".uno:LineSpacing", args);
                    } else if (which == 2) uno(".uno:SpacePara15");
                    else uno(".uno:SpacePara2");
                })
                .show();
    }

    private void showStylesDialog() {
        String[] names = {"Default Body", "Title", "Subtitle", "Heading 1", "Heading 2", "Heading 3", "Quotations"};
        String[] vals = {"Standard", "Title", "Subtitle", "Heading 1", "Heading 2", "Heading 3", "Quotations"};
        new AlertDialog.Builder(this)
                .setTitle("Paragraph Styles")
                .setItems(names, (d, which) -> {
                    JSONObject args = new JSONObject();
                    LOEngine.putProp(args, "Style", "string", vals[which]);
                    LOEngine.putProp(args, "FamilyName", "string", "ParagraphStyles");
                    uno(".uno:StyleApply", args);
                    markDirty(true);
                })
                .show();
    }

    private void showInsertTableDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setGravity(Gravity.CENTER);
        layout.setPadding(32, 24, 32, 16);

        NumberPicker rows = new NumberPicker(this);
        rows.setMinValue(1); rows.setMaxValue(50); rows.setValue(3);
        NumberPicker cols = new NumberPicker(this);
        cols.setMinValue(1); cols.setMaxValue(20); cols.setValue(3);

        TextView lblR = new TextView(this); lblR.setText("Rows  ");
        TextView lblC = new TextView(this); lblC.setText("  Cols  ");
        layout.addView(lblR); layout.addView(rows); layout.addView(lblC); layout.addView(cols);

        new AlertDialog.Builder(this)
                .setTitle("Insert Table")
                .setView(layout)
                .setPositiveButton("Insert", (d, w) -> {
                    JSONObject args = new JSONObject();
                    LOEngine.putProp(args, "Rows", "long", rows.getValue());
                    LOEngine.putProp(args, "Columns", "long", cols.getValue());
                    uno(".uno:InsertTable", args);
                    markDirty(true);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void launchInsertImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        insertImageLauncher.launch(i);
    }

    private void insertImageFromUri(Uri uri) {
        new Thread(() -> {
            try {
                String ext = FileHelper.guessExtension(this, uri, FileHelper.getDisplayName(this, uri));
                if (ext.isEmpty()) ext = "png";
                File imgFile = FileHelper.copyUriToCache(this, uri, ext);
                JSONObject args = LOEngine.prop("FileName", "string", "file://" + imgFile.getAbsolutePath());
                uno(".uno:InsertGraphic", args);
                markDirty(true);
                mainHandler.postDelayed(() -> canvasView.invalidateAllTiles(), 400);
            } catch (Exception e) {
                CrashLogger.error("EDITOR", "Insert image failed", e);
                mainHandler.post(() -> Toast.makeText(this, "Image error: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    private void showHyperlinkDialog() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(40, 20, 40, 10);
        EditText etText = new EditText(this); etText.setHint("Display text (optional)");
        EditText etUrl = new EditText(this); etUrl.setHint("https://example.com");
        ll.addView(etText); ll.addView(etUrl);

        new AlertDialog.Builder(this)
                .setTitle("Insert Hyperlink")
                .setView(ll)
                .setPositiveButton("Insert", (d, w) -> {
                    String url = etUrl.getText().toString().trim();
                    if (url.isEmpty()) return;
                    String text = etText.getText().toString().trim();
                    JSONObject args = new JSONObject();
                    LOEngine.putProp(args, "Hyperlink.Text", "string", text.isEmpty() ? url : text);
                    LOEngine.putProp(args, "Hyperlink.URL", "string", url);
                    uno(".uno:SetHyperlink", args);
                    markDirty(true);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showInsertCommentDialog() {
        EditText et = new EditText(this);
        et.setHint("Enter comment text...");
        et.setMinLines(3);
        new AlertDialog.Builder(this)
                .setTitle("Insert Comment")
                .setView(et)
                .setPositiveButton("Add", (d, w) -> {
                    String text = et.getText().toString().trim();
                    if (!text.isEmpty()) {
                        uno(".uno:InsertAnnotation", LOEngine.prop("Text", "string", text));
                        markDirty(true);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showSymbolDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Insert Special Symbol")
                .setItems(SPECIAL_SYMBOLS, (d, which) -> {
                    canvasView.sendTextString(SPECIAL_SYMBOLS[which]);
                    markDirty(true);
                })
                .show();
    }

    private void showShapesDialog() {
        String[] labels = {"Rectangle", "Ellipse / Circle", "Line", "Diamond", "Triangle", "Right Arrow", "5-Point Star", "Text Box"};
        String[] cmds = {
                ".uno:Rect", ".uno:Ellipse", ".uno:Line",
                ".uno:BasicShapes.diamond", ".uno:BasicShapes.isosceles-triangle",
                ".uno:ArrowShapes.right-arrow", ".uno:StarShapes.star5", ".uno:DrawText"
        };
        new AlertDialog.Builder(this)
                .setTitle("Insert Shape")
                .setItems(labels, (d, which) -> {
                    uno(cmds[which]);
                    markDirty(true);
                })
                .show();
    }

    private void showFindReplaceDialog() {
        LinearLayout ll = new LinearLayout(this);
        ll.setOrientation(LinearLayout.VERTICAL);
        ll.setPadding(40, 20, 40, 10);
        EditText etFind = new EditText(this); etFind.setHint("Find text...");
        EditText etReplace = new EditText(this); etReplace.setHint("Replace with...");
        ll.addView(etFind); ll.addView(etReplace);

        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("Find & Replace")
                .setView(ll)
                .setPositiveButton("Find Next", null)
                .setNeutralButton("Replace All", null)
                .setNegativeButton("Close", null)
                .show();

        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String q = etFind.getText().toString();
            if (q.isEmpty()) return;
            JSONObject args = new JSONObject();
            LOEngine.putProp(args, "SearchItem.SearchString", "string", q);
            LOEngine.putProp(args, "SearchItem.Backward", "boolean", false);
            LOEngine.putProp(args, "SearchItem.Command", "long", 0);
            uno(".uno:ExecuteSearch", args);
        });
        d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            String q = etFind.getText().toString();
            if (q.isEmpty()) return;
            JSONObject args = new JSONObject();
            LOEngine.putProp(args, "SearchItem.SearchString", "string", q);
            LOEngine.putProp(args, "SearchItem.ReplaceString", "string", etReplace.getText().toString());
            LOEngine.putProp(args, "SearchItem.Command", "long", 3); // Replace All
            uno(".uno:ExecuteSearch", args);
            markDirty(true);
        });
    }

    private void showPageMarginNotice() {
        String[] options = {"Portrait A4 (Default)", "Landscape A4", "Zoom Fit Width", "Open UNO Explorer"};
        new AlertDialog.Builder(this)
                .setTitle("Page Setup")
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        uno(".uno:AttributePageSize", LOEngine.prop("AttributePageSize.Height", "long", 29700));
                        uno(".uno:AttributePageSize", LOEngine.prop("AttributePageSize.Width", "long", 21000));
                    } else if (which == 1) {
                        uno(".uno:AttributePageSize", LOEngine.prop("AttributePageSize.Height", "long", 21000));
                        uno(".uno:AttributePageSize", LOEngine.prop("AttributePageSize.Width", "long", 29700));
                    } else if (which == 2) canvasView.fitWidth();
                    else showUnoExplorerDialog();
                })
                .show();
    }

    private void showUnoExplorerDialog() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 16, 24, 8);

        EditText etSearch = new EditText(this);
        etSearch.setHint("Search 140+ UNO commands or type custom (.uno:...)");
        root.addView(etSearch);

        EditText etArgs = new EditText(this);
        etArgs.setHint("Optional JSON args (e.g. {\"Rows\":{\"type\":\"long\",\"value\":3}})");
        etArgs.setTextSize(12f);
        root.addView(etArgs);

        Button btnRunCustom = new Button(this);
        btnRunCustom.setText("Run Typed Command");
        root.addView(btnRunCustom);

        ListView lv = new ListView(this);
        root.addView(lv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (320 * getResources().getDisplayMetrics().density)));

        final List<UnoCommandCatalog.Item> all = UnoCommandCatalog.getAll();
        final List<UnoCommandCatalog.Item> filtered = new ArrayList<>(all);
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_2, android.R.id.text1, new ArrayList<>()) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View v = LayoutInflater.from(getContext()).inflate(android.R.layout.simple_list_item_2, parent, false);
                UnoCommandCatalog.Item it = filtered.get(position);
                ((TextView) v.findViewById(android.R.id.text1)).setText("[" + it.category + "] " + it.label);
                ((TextView) v.findViewById(android.R.id.text2)).setText(it.command);
                return v;
            }
            @Override public int getCount() { return filtered.size(); }
        };
        lv.setAdapter(adapter);

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String q = s.toString().trim().toLowerCase(Locale.US);
                filtered.clear();
                for (UnoCommandCatalog.Item it : all) {
                    if (q.isEmpty() || it.label.toLowerCase(Locale.US).contains(q)
                            || it.command.toLowerCase(Locale.US).contains(q)
                            || it.category.toLowerCase(Locale.US).contains(q)) {
                        filtered.add(it);
                    }
                }
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Desktop UNO Commands")
                .setView(root)
                .setNegativeButton("Close", null)
                .show();

        btnRunCustom.setOnClickListener(v -> {
            String cmd = etSearch.getText().toString().trim();
            if (cmd.isEmpty()) return;
            if (!cmd.startsWith(".uno:")) cmd = ".uno:" + cmd;
            engine.postUnoCommand(cmd, etArgs.getText().toString().trim(), true);
            Toast.makeText(this, "Sent " + cmd, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });

        lv.setOnItemClickListener((parent, view, position, id) -> {
            UnoCommandCatalog.Item it = filtered.get(position);
            String customArgs = etArgs.getText().toString().trim();
            engine.postUnoCommand(it.command, customArgs.isEmpty() ? it.defaultArgs : customArgs, true);
            Toast.makeText(this, "Executed " + it.label, Toast.LENGTH_SHORT).show();
            dialog.dismiss();
        });
    }

    private void showMoreMenu(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Save As (DOCX/XLSX/PPTX/PDF...)");
        pm.getMenu().add(0, 2, 1, "Print Document");
        pm.getMenu().add(0, 3, 2, "Share Copy");
        pm.getMenu().add(0, 4, 3, "Find & Replace");
        pm.getMenu().add(0, 5, 4, "Start Slideshow");
        pm.getMenu().add(0, 6, 5, "All Desktop UNO Commands");
        pm.getMenu().add(0, 7, 6, isEditable ? "Switch to Read-Only" : "Switch to Edit Mode");
        pm.getMenu().add(0, 8, 7, "Show Keyboard");
        pm.getMenu().add(0, 9, 8, "Diagnostics & Logs");
        pm.setOnMenuItemClickListener(this::onMoreItem);
        pm.show();
    }

    private boolean onMoreItem(MenuItem item) {
        switch (item.getItemId()) {
            case 1: showSaveAsFormatDialog(); return true;
            case 2: printDocument(); return true;
            case 3: shareDocument(); return true;
            case 4: showFindReplaceDialog(); return true;
            case 5: startSlideshow(); return true;
            case 6: showUnoExplorerDialog(); return true;
            case 7:
                isEditable = !isEditable;
                canvasView.setEditable(isEditable);
                Toast.makeText(this, isEditable ? "Edit mode ON" : "Read-only mode", Toast.LENGTH_SHORT).show();
                return true;
            case 8: canvasView.showSoftKeyboard(); return true;
            case 9: startActivity(new Intent(this, DiagnosticsActivity.class)); return true;
        }
        return false;
    }

    private void showSaveAsFormatDialog() {
        String[] formats;
        if (docType == Document.DOCTYPE_SPREADSHEET) formats = new String[]{"ods", "xlsx", "csv", "pdf"};
        else if (docType == Document.DOCTYPE_PRESENTATION) formats = new String[]{"odp", "pptx", "pdf"};
        else if (docType == Document.DOCTYPE_DRAWING) formats = new String[]{"odg", "pdf", "svg"};
        else formats = new String[]{"odt", "docx", "pdf", "rtf", "txt"};

        String[] labels = new String[formats.length];
        for (int i = 0; i < formats.length; i++) labels[i] = formats[i].toUpperCase(Locale.US);

        new AlertDialog.Builder(this)
                .setTitle("Save / Export As")
                .setItems(labels, (d, which) -> launchSaveAs(formats[which]))
                .show();
    }

    private void launchSaveAs(String format) {
        pendingSaveFormat = format;
        String base = displayName;
        int dot = base.lastIndexOf('.');
        if (dot > 0) base = base.substring(0, dot);
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(FileHelper.mimeForExt(format));
        i.putExtra(Intent.EXTRA_TITLE, base + "." + format);
        saveAsLauncher.launch(i);
    }

    private void saveCurrentDocument() {
        if (!engine.isReady()) return;
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                File tmp = new File(getCacheDir(), "save_" + System.currentTimeMillis() + "." + targetExt);
                boolean ok = engine.saveAsSync(tmp.getAbsolutePath(), targetExt, "");
                if (!ok) {
                    // Fallback to native ODF format
                    String odf = odfExtFor(docType);
                    tmp = new File(getCacheDir(), "save_" + System.currentTimeMillis() + "." + odf);
                    ok = engine.saveAsSync(tmp.getAbsolutePath(), odf, "");
                }
                if (ok) {
                    boolean wroteBack = false;
                    if ("file".equals(sourceUri.getScheme()) && sourceUri.getPath() != null) {
                        FileHelper.copyFileToUri(this, tmp, sourceUri);
                        wroteBack = true;
                    } else {
                        try {
                            FileHelper.copyFileToUri(this, tmp, sourceUri);
                            wroteBack = true;
                        } catch (Exception ignored) {
                        }
                    }
                    final boolean finalWrote = wroteBack;
                    mainHandler.post(() -> {
                        loadingBar.setVisibility(View.GONE);
                        if (finalWrote) {
                            markDirty(false);
                            Toast.makeText(this, "Saved!", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(this, "Choose where to save...", Toast.LENGTH_SHORT).show();
                            launchSaveAs(targetExt);
                        }
                    });
                } else {
                    mainHandler.post(() -> {
                        loadingBar.setVisibility(View.GONE);
                        Toast.makeText(this, "Save failed — try Save As.", Toast.LENGTH_LONG).show();
                    });
                }
            } catch (Exception e) {
                CrashLogger.error("SAVE", "Save failed", e);
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Save error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void exportToUri(Uri destUri, String format) {
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                File tmp = new File(getCacheDir(), "export_" + System.currentTimeMillis() + "." + format);
                boolean ok = engine.saveAsSync(tmp.getAbsolutePath(), format, "");
                if (!ok) throw new IllegalStateException("LibreOffice could not export ." + format);
                FileHelper.copyFileToUri(this, tmp, destUri);
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    if (format.equalsIgnoreCase(targetExt)) markDirty(false);
                    Toast.makeText(this, "Exported ." + format.toUpperCase(Locale.US) + "!", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                CrashLogger.error("EXPORT", "Export failed", e);
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Export error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void printDocument() {
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                File pdf = new File(getCacheDir(), "print_job.pdf");
                boolean ok = engine.saveAsSync(pdf.getAbsolutePath(), "pdf", "");
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    if (!ok) {
                        Toast.makeText(this, "Could not prepare PDF for printing.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                    if (pm != null) {
                        pm.print(displayName, new PdfPrintAdapter(this, pdf.getAbsolutePath(), displayName),
                                new PrintAttributes.Builder().build());
                    }
                });
            } catch (Exception e) {
                mainHandler.post(() -> loadingBar.setVisibility(View.GONE));
            }
        }).start();
    }

    private void shareDocument() {
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                String fmt = targetExt.isEmpty() ? odfExtFor(docType) : targetExt;
                File out = new File(getCacheDir(), "share_" + System.currentTimeMillis() + "." + fmt);
                boolean ok = engine.saveAsSync(out.getAbsolutePath(), fmt, "");
                if (!ok) throw new IllegalStateException("Export failed");
                Uri shareUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", out);
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType(FileHelper.mimeForExt(fmt));
                    i.putExtra(Intent.EXTRA_STREAM, shareUri);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(i, "Share Document"));
                });
            } catch (Exception e) {
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void startSlideshow() {
        if (docType != Document.DOCTYPE_PRESENTATION && docType != Document.DOCTYPE_DRAWING) {
            Toast.makeText(this, "Slideshow works for Impress / Draw files.", Toast.LENGTH_SHORT).show();
            return;
        }
        loadingBar.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                File dir = new File(getCacheDir(), "slideshow");
                if (dir.exists()) {
                    File[] old = dir.listFiles();
                    if (old != null) for (File f : old) //noinspection ResultOfMethodCallIgnored
                        f.delete();
                } else {
                    //noinspection ResultOfMethodCallIgnored
                    dir.mkdirs();
                }
                List<String> names = engine.getPartNamesSync();
                int count = Math.max(1, names.size());
                int prevPart = engine.getPartSync();
                for (int i = 0; i < count; i++) {
                    final int idx = i;
                    engine.setPart(idx);
                    Thread.sleep(60);
                    long[] sz = engine.getDocumentSizeSync();
                    if (sz == null || sz.length < 2 || sz[0] <= 0 || sz[1] <= 0) {
                        sz = new long[]{12240, 15840};
                    }
                    int w = 1280;
                    int h = Math.max(100, (int) (w * (sz[1] / (float) sz[0])));
                    ByteBuffer buf = engine.paintTile(w, h, 0, 0, (int) sz[0], (int) sz[1]);
                    if (buf != null) {
                        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                        buf.rewind();
                        bmp.copyPixelsFromBuffer(buf);
                        File f = new File(dir, String.format(Locale.US, "slide_%03d.png", i));
                        try (FileOutputStream fos = new FileOutputStream(f)) {
                            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
                        }
                        bmp.recycle();
                    }
                }
                engine.setPart(prevPart);
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    Intent i = new Intent(this, SlideshowActivity.class);
                    i.putExtra(SlideshowActivity.EXTRA_SLIDES_DIR, dir.getAbsolutePath());
                    startActivity(i);
                });
            } catch (Exception e) {
                CrashLogger.error("SLIDESHOW", "Failed rendering slides", e);
                mainHandler.post(() -> {
                    loadingBar.setVisibility(View.GONE);
                    Toast.makeText(this, "Slideshow error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
            }
        }).start();
    }

    private void copySelectionToClipboard() {
        engine.postTask(() -> {
            String text = engine.getTextSelectionSync("text/plain;charset=utf-8");
            if (text != null && !text.isEmpty()) {
                mainHandler.post(() -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("LibreOffice", text));
                    Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    private void pasteFromClipboard() {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence txt = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
            if (txt != null && txt.length() > 0) {
                engine.paste("text/plain;charset=utf-8", txt.toString());
                markDirty(true);
                return;
            }
        }
        uno(".uno:Paste");
    }

    private void uno(String cmd) {
        engine.postUnoCommand(cmd, "", false);
    }

    private void uno(String cmd, JSONObject args) {
        engine.postUnoCommand(cmd, args);
    }

    private void markDirty(boolean dirty) {
        if (isDirty != dirty) {
            isDirty = dirty;
            mainHandler.post(this::updateTitle);
        }
    }

    private void updateTitle() {
        tvTitle.setText((isDirty ? "• " : "") + displayName);
    }

    private static String moduleName(int type) {
        switch (type) {
            case Document.DOCTYPE_TEXT: return "Writer";
            case Document.DOCTYPE_SPREADSHEET: return "Calc";
            case Document.DOCTYPE_PRESENTATION: return "Impress";
            case Document.DOCTYPE_DRAWING: return "Draw";
            default: return "Office";
        }
    }

    private static String odfExtFor(int type) {
        switch (type) {
            case Document.DOCTYPE_SPREADSHEET: return "ods";
            case Document.DOCTYPE_PRESENTATION: return "odp";
            case Document.DOCTYPE_DRAWING: return "odg";
            default: return "odt";
        }
    }

    private static RectF parseRect(String payload) {
        if (payload == null || payload.isEmpty() || "EMPTY".equalsIgnoreCase(payload.trim())) {
            return null;
        }
        try {
            String[] p = payload.split(",");
            if (p.length < 4) return null;
            float x = Float.parseFloat(p[0].trim());
            float y = Float.parseFloat(p[1].trim());
            float w = Float.parseFloat(p[2].trim());
            float h = Float.parseFloat(p[3].trim());
            return new RectF(x, y, x + w, y + h);
        } catch (Exception e) {
            return null;
        }
    }

    private static List<RectF> parseRectList(String payload) {
        List<RectF> list = new ArrayList<>();
        if (payload == null || payload.isEmpty() || "EMPTY".equalsIgnoreCase(payload.trim())) {
            return list;
        }
        for (String part : payload.split(";")) {
            RectF r = parseRect(part);
            if (r != null) list.add(r);
        }
        return list;
    }
}
