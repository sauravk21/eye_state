package com.example.eyestate;

import android.content.ContentResolver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.IOException;
import java.io.InputStream;

final class PhotoLoader {
    private static final int MAX_IMAGE_EDGE = 2048;

    private PhotoLoader() {}

    static Bitmap load(ContentResolver resolver, Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream stream = resolver.openInputStream(uri)) {
            BitmapFactory.decodeStream(stream, null, options);
        }
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            throw new IOException("Image dimensions unavailable");
        }

        int longestEdge = Math.max(options.outWidth, options.outHeight);
        options.inSampleSize = 1;
        while (longestEdge / options.inSampleSize > MAX_IMAGE_EDGE) {
            options.inSampleSize *= 2;
        }

        options.inJustDecodeBounds = false;
        Bitmap bitmap;
        try (InputStream stream = resolver.openInputStream(uri)) {
            bitmap = BitmapFactory.decodeStream(stream, null, options);
        }
        if (bitmap == null) {
            throw new IOException("Image could not be decoded");
        }
        if (options.outMimeType == null || !ExifInterface.isSupportedMimeType(options.outMimeType)) {
            return bitmap;
        }

        try (InputStream stream = resolver.openInputStream(uri)) {
            if (stream == null) {
                return bitmap;
            }
            ExifInterface exif = new ExifInterface(stream);
            Matrix orientation = new Matrix();
            if (exif.isFlipped()) {
                orientation.setScale(-1f, 1f);
            }
            orientation.postRotate(exif.getRotationDegrees());
            if (!orientation.isIdentity()) {
                Bitmap oriented = Bitmap.createBitmap(bitmap, 0, 0,
                        bitmap.getWidth(), bitmap.getHeight(), orientation, true);
                if (oriented != bitmap) {
                    bitmap.recycle();
                }
                return oriented;
            }
        } catch (IOException ignored) {
            // Some decodable images have malformed or missing orientation metadata.
        }
        return bitmap;
    }
}
