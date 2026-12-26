package org.libreoffice.desktop.android;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class SlideshowActivity extends AppCompatActivity {
    public static final String EXTRA_SLIDES_DIR = "slides_dir";
    private final List<File> slideFiles = new ArrayList<>();
    private int index = 0;
    private ImageView imageView;
    private TextView indicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_slideshow);

        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        imageView = findViewById(R.id.iv_slide);
        indicator = findViewById(R.id.tv_slide_indicator);

        String dirPath = getIntent().getStringExtra(EXTRA_SLIDES_DIR);
        if (dirPath != null) {
            File[] files = new File(dirPath).listFiles((d, n) -> n.endsWith(".png"));
            if (files != null) {
                Arrays.sort(files, Comparator.comparing(File::getName));
                slideFiles.addAll(Arrays.asList(files));
            }
        }

        findViewById(R.id.btn_slide_close).setOnClickListener(v -> finish());
        imageView.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_UP) {
                if (e.getX() < v.getWidth() * 0.35f) prevSlide();
                else nextSlide();
                return true;
            }
            return true;
        });

        showSlide(0);
    }

    private void prevSlide() {
        if (index > 0) showSlide(index - 1);
    }

    private void nextSlide() {
        if (index + 1 < slideFiles.size()) showSlide(index + 1);
        else finish();
    }

    private void showSlide(int i) {
        if (slideFiles.isEmpty()) {
            indicator.setText("No slides rendered");
            return;
        }
        index = Math.max(0, Math.min(slideFiles.size() - 1, i));
        Bitmap bmp = BitmapFactory.decodeFile(slideFiles.get(index).getAbsolutePath());
        imageView.setImageBitmap(bmp);
        indicator.setText(String.format(Locale.US, "%d / %d", index + 1, slideFiles.size()));
    }
}
