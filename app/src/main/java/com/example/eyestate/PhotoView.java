package com.example.eyestate;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import java.text.NumberFormat;
import java.util.Collections;
import java.util.List;

public final class PhotoView extends View {
    private final Paint photoPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF photoBounds = new RectF();
    private final RectF bounds = new RectF();
    private final float density = getResources().getDisplayMetrics().density;
    private final NumberFormat numbers = NumberFormat.getIntegerInstance();
    private Bitmap photo;
    private List<EyeStateDetector.FaceEyes> faces = Collections.emptyList();

    public PhotoView(Context context, AttributeSet attributes) {
        super(context, attributes);
        setClipToOutline(true);
        markerPaint.setTypeface(Typeface.DEFAULT_BOLD);
        markerPaint.setTextSize(14 * density);
        markerPaint.setTextAlign(Paint.Align.CENTER);
    }

    void showPhoto(Bitmap bitmap) {
        photo = bitmap;
        showFaces(Collections.emptyList());
    }

    void showFaces(List<EyeStateDetector.FaceEyes> faces) {
        this.faces = faces;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (photo == null) {
            return;
        }

        float scale = Math.min((float) getWidth() / photo.getWidth(),
                (float) getHeight() / photo.getHeight());
        float width = photo.getWidth() * scale;
        float height = photo.getHeight() * scale;
        float left = (getWidth() - width) / 2;
        float top = (getHeight() - height) / 2;
        photoBounds.set(left, top, left + width, top + height);
        canvas.drawBitmap(photo, null, photoBounds, photoPaint);
        float radius = 12 * density;

        for (int index = 0; index < faces.size(); index++) {
            bounds.set(faces.get(index).bounds());
            bounds.set(left + bounds.left * scale, top + bounds.top * scale,
                    left + bounds.right * scale, top + bounds.bottom * scale);
            if (!bounds.intersect(photoBounds)) {
                continue;
            }

            markerPaint.setStyle(Paint.Style.STROKE);
            markerPaint.setStrokeWidth(2 * density);
            markerPaint.setColor(Color.WHITE);
            canvas.drawRoundRect(bounds, 6 * density, 6 * density, markerPaint);

            float x = Math.min(bounds.left + radius, getWidth() - radius);
            float y = Math.min(bounds.top + radius, getHeight() - radius);
            markerPaint.setStyle(Paint.Style.FILL);
            markerPaint.setColor(getContext().getColor(R.color.accent));
            canvas.drawCircle(x, y, radius, markerPaint);
            markerPaint.setColor(Color.WHITE);
            canvas.drawText(numbers.format(index + 1), x,
                    y - (markerPaint.ascent() + markerPaint.descent()) / 2, markerPaint);
        }
    }
}
