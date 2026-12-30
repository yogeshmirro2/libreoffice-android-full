package org.libreoffice.desktop.android;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Displays uncaught errors/crashes in a dedicated process so the user sees the
 * exact error message and stack trace instead of the app silently closing.
 */
public class CrashActivity extends AppCompatActivity {
    public static final String EXTRA_ERROR_TITLE = "error_title";
    public static final String EXTRA_ERROR_SUMMARY = "error_summary";
    public static final String EXTRA_ERROR_DETAILS = "error_details";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crash);

        String title = getIntent().getStringExtra(EXTRA_ERROR_TITLE);
        String summary = getIntent().getStringExtra(EXTRA_ERROR_SUMMARY);
        String details = getIntent().getStringExtra(EXTRA_ERROR_DETAILS);

        if (title == null || title.isEmpty()) {
            title = "App Error Report";
        }
        if (summary == null || summary.isEmpty()) {
            summary = "An unexpected error occurred.";
        }
        if (details == null || details.isEmpty()) {
            details = CrashLogger.readAll();
        }

        String deviceHeader = "Device: " + Build.MANUFACTURER + " " + Build.MODEL
                + " (Android " + Build.VERSION.RELEASE + ", API " + Build.VERSION.SDK_INT + ")\n"
                + "ABIs: " + (Build.SUPPORTED_ABIS != null && Build.SUPPORTED_ABIS.length > 0
                ? android.text.TextUtils.join(", ", Build.SUPPORTED_ABIS) : "unknown") + "\n\n";

        final String fullReport = title + "\n" + summary + "\n\n" + deviceHeader + details;

        ((TextView) findViewById(R.id.tv_crash_title)).setText(title);
        ((TextView) findViewById(R.id.tv_crash_summary)).setText(summary);
        ((TextView) findViewById(R.id.tv_crash_details)).setText(deviceHeader + details);

        findViewById(R.id.btn_crash_copy).setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("LibreOffice Error", fullReport));
                Toast.makeText(this, "Error report copied", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_crash_share).setOnClickListener(v -> {
            try {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, "LibreOffice Android Full Error Report");
                i.putExtra(Intent.EXTRA_TEXT, fullReport);
                startActivity(Intent.createChooser(i, "Share Error Report"));
            } catch (Exception e) {
                Toast.makeText(this, "Share failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btn_crash_restart).setOnClickListener(v -> {
            Intent i = new Intent(this, HomeActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        });

        findViewById(R.id.btn_crash_close).setOnClickListener(v -> finishAffinity());
    }
}
