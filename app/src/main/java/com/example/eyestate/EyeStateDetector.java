package com.example.eyestate;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Construct, call and close this detector on the same background thread. */
public final class EyeStateDetector implements AutoCloseable {
    // Outer corner, two upper lid points, inner corner, two lower lid points.
    private static final int[] LEFT = {263, 387, 385, 362, 380, 373};
    private static final int[] RIGHT = {33, 160, 158, 133, 153, 144};
    private static final double CLOSED_THRESHOLD = 0.20;
    private static final double OPEN_THRESHOLD = 0.23;

    public enum State { OPEN, CLOSED, UNKNOWN }
    public record Eye(State state, Double ear) {}
    public record FaceEyes(Rect bounds, Eye left, Eye right) {}

    private final FaceLandmarker landmarker;

    public EyeStateDetector(Context context) {
        BaseOptions base = BaseOptions.builder().setModelAssetPath("face_landmarker.task").build();
        FaceLandmarker.FaceLandmarkerOptions options = FaceLandmarker.FaceLandmarkerOptions.builder()
                .setBaseOptions(base).setRunningMode(RunningMode.IMAGE).setNumFaces(8).build();
        landmarker = FaceLandmarker.createFromOptions(context.getApplicationContext(), options);
    }

    public List<FaceEyes> detect(Bitmap bitmap) {
        int w = bitmap.getWidth();
        int h = bitmap.getHeight();
        // MPImage closes its backing bitmap. Keep the caller’s preview bitmap alive.
        Bitmap input = bitmap.copy(Bitmap.Config.ARGB_8888, false);
        MPImage image = new BitmapImageBuilder(input).build();
        try {
            List<FaceEyes> faces = new ArrayList<>();
            for (List<NormalizedLandmark> mesh : landmarker.detect(image).faceLandmarks()) {
                float minX = 1, minY = 1, maxX = 0, maxY = 0;
                for (NormalizedLandmark point : mesh) {
                    minX = Math.min(minX, point.x());
                    minY = Math.min(minY, point.y());
                    maxX = Math.max(maxX, point.x());
                    maxY = Math.max(maxY, point.y());
                }
                Rect bounds = new Rect(Math.round(minX * w), Math.round(minY * h),
                        Math.round(maxX * w), Math.round(maxY * h));
                faces.add(new FaceEyes(bounds, readEye(mesh, LEFT, w, h), readEye(mesh, RIGHT, w, h)));
            }
            Collections.sort(faces, (a, b) -> Integer.compare(a.bounds().centerX(), b.bounds().centerX()));
            return faces;
        } finally {
            image.close();
        }
    }

    private static Eye readEye(List<NormalizedLandmark> mesh, int[] ids, int w, int h) {
        for (int id : ids) {
            NormalizedLandmark point = mesh.get(id);
            if (point.x() < 0 || point.x() > 1 || point.y() < 0 || point.y() > 1) {
                return new Eye(State.UNKNOWN, null);
            }
        }
        double width = distance(mesh.get(ids[0]), mesh.get(ids[3]), w, h);
        if (width < 8) return new Eye(State.UNKNOWN, null);
        double gap1 = distance(mesh.get(ids[1]), mesh.get(ids[5]), w, h);
        double gap2 = distance(mesh.get(ids[2]), mesh.get(ids[4]), w, h);
        double ear = (gap1 + gap2) / (2 * width);
        if (!Double.isFinite(ear)) return new Eye(State.UNKNOWN, null);
        State state = State.UNKNOWN;
        if (ear <= CLOSED_THRESHOLD) state = State.CLOSED;
        if (ear >= OPEN_THRESHOLD) state = State.OPEN;
        return new Eye(state, ear);
    }

    private static double distance(NormalizedLandmark a, NormalizedLandmark b, int w, int h) {
        return Math.hypot((a.x() - b.x()) * w, (a.y() - b.y()) * h);
    }

    @Override
    public void close() {
        landmarker.close();
    }
}
