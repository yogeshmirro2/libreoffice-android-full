package org.libreoffice.desktop.android;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends AppCompatActivity {
    private RecentAdapter recentAdapter;
    private TextView emptyRecentView;

    private final ActivityResultLauncher<Intent> openDocLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri uri = result.getData().getData();
                    if (uri != null) {
                        try {
                            int takeFlags = result.getData().getFlags()
                                    & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                            if (takeFlags != 0) {
                                getContentResolver().takePersistableUriPermission(uri, takeFlags);
                            }
                        } catch (Exception ignored) {
                        }
                        openDocumentUri(uri);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        TextView subtitle = findViewById(R.id.tv_engine_status);
        subtitle.setText(String.format(Locale.US,
                "LibreOffice 26.8 Core • %s • Android %s (API %d) • Offline",
                Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "arm64-v8a",
                Build.VERSION.RELEASE, Build.VERSION.SDK_INT));

        findViewById(R.id.btn_open_file).setOnClickListener(v -> launchOpenPicker());
        findViewById(R.id.btn_diagnostics).setOnClickListener(v ->
                startActivity(new Intent(this, DiagnosticsActivity.class)));

        // Quick-create module buttons
        setupCreateGrid();

        // Recent files list
        emptyRecentView = findViewById(R.id.tv_empty_recent);
        RecyclerView rv = findViewById(R.id.rv_recent);
        rv.setLayoutManager(new LinearLayoutManager(this));
        recentAdapter = new RecentAdapter();
        rv.setAdapter(recentAdapter);

        // Pre-unpack runtime assets quietly in background on first launch so editor opens faster
        new Thread(() -> {
            AssetUnpacker.ensureUnpacked(getApplicationContext());
            ColibreIcons.get(getApplicationContext(), "bold");
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshRecents();
    }

    private void setupCreateGrid() {
        LinearLayout row1 = findViewById(R.id.create_row_1);
        LinearLayout row2 = findViewById(R.id.create_row_2);
        addCreateCard(row1, "Writer", "ODT / DOCX", "odt", 0xFF1E5AA8, "adddirect");
        addCreateCard(row1, "Calc", "ODS / XLSX", "ods", 0xFF1E7E34, "insertspreadsheet");
        addCreateCard(row1, "Impress", "ODP / PPTX", "odp", 0xFFD9531E, "insertslide");
        addCreateCard(row2, "Draw", "ODG Vector", "odg", 0xFFC59B00, "basicshapes.diamond");
        addCreateCard(row2, "Math", "ODF Formula", "odf", 0xFF6B4C9A, "insertmath");
        addCreateCard(row2, "Word", "New .DOCX", "docx", 0xFF2B579A, "saveas");
    }

    private void addCreateCard(LinearLayout parent, String title, String desc,
                               String ext, int color, String iconName) {
        View card = LayoutInflater.from(this).inflate(R.layout.item_create_card, parent, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int m = (int) (4 * getResources().getDisplayMetrics().density);
        lp.setMargins(m, m, m, m);
        card.setLayoutParams(lp);

        View badge = card.findViewById(R.id.card_color_bar);
        badge.setBackgroundColor(color);
        ImageView iv = card.findViewById(R.id.iv_card_icon);
        iv.setImageDrawable(ColibreIcons.get(this, iconName));
        if (iv.getDrawable() == null) {
            iv.setImageResource(android.R.drawable.ic_menu_edit);
        }
        ((TextView) card.findViewById(R.id.tv_card_title)).setText(title);
        ((TextView) card.findViewById(R.id.tv_card_desc)).setText(desc);

        card.setOnClickListener(v -> createNewDocument(ext, title));
        parent.addView(card);
    }

    private void createNewDocument(String ext, String label) {
        try {
            File f = FileHelper.copyTemplateToFiles(this, ext, "New_" + label);
            Uri uri = Uri.fromFile(f);
            String displayName = f.getName();
            if ("docx".equals(ext) || "xlsx".equals(ext) || "pptx".equals(ext)) {
                displayName = "New_" + label + "." + ext;
            }
            RecentFilesStore.add(this, uri.toString(), displayName, ext);
            Intent i = new Intent(this, EditorActivity.class);
            i.setData(uri);
            i.putExtra(EditorActivity.EXTRA_DISPLAY_NAME, displayName);
            i.putExtra(EditorActivity.EXTRA_TARGET_EXT, ext);
            i.putExtra(EditorActivity.EXTRA_IS_NEW, true);
            startActivity(i);
        } catch (Exception e) {
            CrashLogger.error("HOME", "Failed creating template " + ext, e);
            Toast.makeText(this, "Create failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void launchOpenPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        openDocLauncher.launch(intent);
    }

    private void openDocumentUri(Uri uri) {
        String name = FileHelper.getDisplayName(this, uri);
        String ext = FileHelper.guessExtension(this, uri, name);
        RecentFilesStore.add(this, uri.toString(), name, ext);
        Intent i = new Intent(this, EditorActivity.class);
        i.setData(uri);
        i.putExtra(EditorActivity.EXTRA_DISPLAY_NAME, name);
        i.putExtra(EditorActivity.EXTRA_TARGET_EXT, ext);
        startActivity(i);
    }

    private void refreshRecents() {
        List<RecentFilesStore.Entry> list = RecentFilesStore.list(this);
        recentAdapter.submit(list);
        emptyRecentView.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private final class RecentAdapter extends RecyclerView.Adapter<RecentAdapter.VH> {
        private final List<RecentFilesStore.Entry> data = new ArrayList<>();

        void submit(List<RecentFilesStore.Entry> items) {
            data.clear();
            data.addAll(items);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_recent_file, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            RecentFilesStore.Entry e = data.get(position);
            h.name.setText(e.name);
            String extUp = e.ext == null || e.ext.isEmpty() ? "DOC" : e.ext.toUpperCase(Locale.US);
            String date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(new Date(e.lastOpened));
            h.meta.setText(extUp + "  •  " + date);
            h.badge.setText(extUp.length() > 4 ? extUp.substring(0, 4) : extUp);
            h.badge.setBackgroundColor(colorForExt(e.ext));

            h.itemView.setOnClickListener(v -> {
                Uri uri = Uri.parse(e.uri);
                if ("file".equals(uri.getScheme()) && uri.getPath() != null && !new File(uri.getPath()).exists()) {
                    Toast.makeText(HomeActivity.this, "File no longer exists.", Toast.LENGTH_SHORT).show();
                    RecentFilesStore.remove(HomeActivity.this, e.uri);
                    refreshRecents();
                    return;
                }
                openDocumentUri(uri);
            });
            h.itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(HomeActivity.this)
                        .setTitle(e.name)
                        .setMessage("Remove from Recent Files?")
                        .setPositiveButton("Remove", (d, w) -> {
                            RecentFilesStore.remove(HomeActivity.this, e.uri);
                            refreshRecents();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return data.size();
        }

        private int colorForExt(String ext) {
            if (ext == null) return 0xFF455A64;
            switch (ext.toLowerCase(Locale.US)) {
                case "odt": case "ott": case "docx": case "doc": case "rtf": case "txt": return 0xFF1E5AA8;
                case "ods": case "ots": case "xlsx": case "xls": case "csv": return 0xFF1E7E34;
                case "odp": case "otp": case "pptx": case "ppt": return 0xFFD9531E;
                case "odg": case "svg": return 0xFFB08900;
                case "odf": return 0xFF6B4C9A;
                case "pdf": return 0xFFC62828;
                default: return 0xFF455A64;
            }
        }

        final class VH extends RecyclerView.ViewHolder {
            final TextView badge, name, meta;
            VH(View v) {
                super(v);
                badge = v.findViewById(R.id.tv_ext_badge);
                name = v.findViewById(R.id.tv_recent_name);
                meta = v.findViewById(R.id.tv_recent_meta);
            }
        }
    }
}
