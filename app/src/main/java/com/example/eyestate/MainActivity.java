package com.example.eyestate;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.IOException;
import java.text.NumberFormat;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int PICK_PHOTO = 1;
    private static final String PHOTO_URI = "photoUri";
    private static final String LOG_TAG = "EyeState";

    private final ExecutorService photoReader = Executors.newSingleThreadExecutor();
    private EyeStateDetector detector;
    private Uri photoUri;
    private Button choosePhoto;
    private PhotoView preview;
    private View progress;
    private TextView status;
    private LinearLayout results;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.screen);
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }

        choosePhoto = findViewById(R.id.choose_photo);
        preview = findViewById(R.id.photo);
        progress = findViewById(R.id.progress);
        status = findViewById(R.id.status);
        results = findViewById(R.id.results);
        choosePhoto.setOnClickListener(view -> openPicker());

        String restoredUri = savedInstanceState == null ? null : savedInstanceState.getString(PHOTO_URI);
        if (restoredUri != null) {
            analyze(Uri.parse(restoredUri));
        }
    }

    private void openPicker() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("image/*");
        try {
            startActivityForResult(picker, PICK_PHOTO);
        } catch (ActivityNotFoundException e) {
            status.setText(R.string.no_photo_picker);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_PHOTO && resultCode == RESULT_OK && data != null && data.getData() != null) {
            analyze(data.getData());
        }
    }

    private void analyze(Uri uri) {
        photoUri = uri;
        results.removeAllViews();
        preview.showPhoto(null);
        preview.setVisibility(View.GONE);
        choosePhoto.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        status.setText(R.string.analyzing);

        photoReader.execute(() -> {
            Bitmap bitmap;
            try {
                bitmap = PhotoLoader.load(getContentResolver(), uri);
            } catch (IOException | SecurityException e) {
                Log.w(LOG_TAG, "Could not read selected photo", e);
                runOnUiThread(() -> finishAnalysis(R.string.photo_error));
                return;
            }

            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    preview.showPhoto(bitmap);
                    preview.setVisibility(View.VISIBLE);
                }
            });
            try {
                if (detector == null) {
                    detector = new EyeStateDetector(getApplicationContext());
                }
                List<EyeStateDetector.FaceEyes> faces = detector.detect(bitmap);
                runOnUiThread(() -> showResults(faces));
            } catch (RuntimeException e) {
                Log.w(LOG_TAG, "Face landmark detection failed", e);
                runOnUiThread(() -> finishAnalysis(R.string.detection_error));
            }
        });
    }

    private void showResults(List<EyeStateDetector.FaceEyes> faces) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (faces.isEmpty()) {
            finishAnalysis(R.string.no_face);
            return;
        }

        preview.showFaces(faces);
        LayoutInflater inflater = getLayoutInflater();
        for (int index = 0; index < faces.size(); index++) {
            EyeStateDetector.FaceEyes face = faces.get(index);
            View row = inflater.inflate(R.layout.face_result, results, false);
            TextView title = row.findViewById(R.id.face_title);
            title.setText(getString(R.string.face_number, index + 1));
            setEyeReading(row, R.id.left_eye, face.left());
            setEyeReading(row, R.id.right_eye, face.right());
            results.addView(row);
        }
        finishAnalysis(R.string.results_title);
    }

    private void setEyeReading(View row, int viewId, EyeStateDetector.Eye eye) {
        TextView label = row.findViewById(viewId);
        int stateText = switch (eye.state()) {
            case OPEN -> R.string.eye_open;
            case CLOSED -> R.string.eye_closed;
            case UNKNOWN -> R.string.eye_unknown;
        };
        if (eye.ear() == null) {
            label.setText(stateText);
        } else {
            NumberFormat number = NumberFormat.getNumberInstance();
            number.setMaximumFractionDigits(3);
            label.setText(getString(R.string.eye_with_score, getString(stateText), number.format(eye.ear())));
        }
    }

    private void finishAnalysis(int message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        progress.setVisibility(View.GONE);
        choosePhoto.setEnabled(true);
        status.setText(message);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (photoUri != null) {
            outState.putString(PHOTO_URI, photoUri.toString());
        }
    }

    @Override
    protected void onDestroy() {
        photoReader.execute(() -> {
            if (detector != null) detector.close();
        });
        photoReader.shutdown();
        super.onDestroy();
    }
}
