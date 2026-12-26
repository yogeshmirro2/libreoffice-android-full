package org.libreoffice.desktop.android;

import android.app.ActivityManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;

import java.io.File;
import java.util.Locale;

public class DiagnosticsActivity extends AppCompatActivity {
    private TextView tvLogs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diagnostics);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle("Diagnostics & Logs");
        }

        TextView tvInfo = findViewById(R.id.tv_device_info);
        tvLogs = findViewById(R.id.tv_logs);
        tvInfo.setText(buildDeviceInfo());
        reloadLogs();

        findViewById(R.id.btn_copy_logs).setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("LO Logs", buildDeviceInfo() + "\n\n" + CrashLogger.readAll()));
                Toast.makeText(this, "Logs copied to clipboard", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_share_logs).setOnClickListener(v -> shareLogs());
        findViewById(R.id.btn_clear_logs).setOnClickListener(v -> {
            CrashLogger.clear();
            reloadLogs();
        });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private void reloadLogs() {
        tvLogs.setText(CrashLogger.readAll());
    }

    private String buildDeviceInfo() {
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        if (am != null) am.getMemoryInfo(mi);
        String libDir = getApplicationInfo().nativeLibraryDir;
        File loLib = new File(libDir, "liblo-native-code.so");
        File sofficerc = new File(getApplicationInfo().dataDir, "program/sofficerc");
        return String.format(Locale.US,
                "Device: %s %s\nAndroid: %s (API %d)\nABIs: %s\nRAM: %d MB total / %d MB avail\n"
                        + "liblo-native-code.so: %s (%d MB)\nsofficerc unpacked: %s",
                Build.MANUFACTURER, Build.MODEL,
                Build.VERSION.RELEASE, Build.VERSION.SDK_INT,
                TextUtils.join(", ", Build.SUPPORTED_ABIS),
                mi.totalMem / (1024 * 1024), mi.availMem / (1024 * 1024),
                loLib.exists() ? "OK" : "MISSING",
                loLib.exists() ? loLib.length() / (1024 * 1024) : 0,
                sofficerc.exists() ? "OK" : "NOT YET");
    }

    private void shareLogs() {
        File f = CrashLogger.getLogFile();
        if (f == null || !f.exists()) {
            Toast.makeText(this, "No log file yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_STREAM, uri);
            i.putExtra(Intent.EXTRA_SUBJECT, "LibreOffice Android Full Logs");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(i, "Share Logs"));
        } catch (Exception e) {
            Toast.makeText(this, "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
}
