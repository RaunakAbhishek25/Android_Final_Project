package com.reusex.app.utils;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Validates, compresses, and stores images locally on-device.
 */
public final class ImageUtils {

    private static final int MAX_DIMENSION = 1280;
    private static final int JPEG_QUALITY = 80;

    private ImageUtils() {}

    public static boolean isValidImageUri(Context context, Uri uri) {
        if (context == null || uri == null) return false;
        ContentResolver resolver = context.getContentResolver();
        String mime = resolver.getType(uri);
        if (mime != null && !mime.startsWith("image/")) {
            return false;
        }
        try (InputStream stream = resolver.openInputStream(uri)) {
            return stream != null;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Compresses and scales down an image URI to stay fast and under Storage limits.
     */
    public static byte[] compressImage(Context context, Uri uri) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;

        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) throw new IOException("Unable to open image stream");
            BitmapFactory.decodeStream(is, null, bounds);
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("Invalid image file");
        }

        int sampleSize = 1;
        int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
        while (maxSide / sampleSize > MAX_DIMENSION) {
            sampleSize *= 2;
        }

        BitmapFactory.Options decodeOpts = new BitmapFactory.Options();
        decodeOpts.inSampleSize = sampleSize;

        Bitmap bitmap;
        try (InputStream is = resolver.openInputStream(uri)) {
            if (is == null) throw new IOException("Unable to open image stream");
            bitmap = BitmapFactory.decodeStream(is, null, decodeOpts);
        }
        if (bitmap == null) {
            throw new IOException("Failed to decode image");
        }

        // Exact downscale if still larger than MAX_DIMENSION
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();
        if (width > MAX_DIMENSION || height > MAX_DIMENSION) {
            float ratio = Math.min((float) MAX_DIMENSION / width, (float) MAX_DIMENSION / height);
            Bitmap scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    Math.round(width * ratio),
                    Math.round(height * ratio),
                    true
            );
            if (scaled != bitmap) {
                bitmap.recycle();
                bitmap = scaled;
            }
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos);
        bitmap.recycle();
        byte[] result = baos.toByteArray();
        if (result.length > Constants.MAX_IMAGE_BYTES) {
            throw new IOException("Image exceeds 5 MB limit after compression");
        }
        return result;
    }

    /**
     * Compresses an image URI and persists it into app-private storage, returning its file:// URI string.
     */
    public static String saveCompressedImageLocally(Context context, Uri uri, String subDir, String fileName) throws IOException {
        byte[] bytes = compressImage(context, uri);
        File dir = new File(context.getFilesDir(), "media/" + subDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Unable to create local media directory");
        }
        File outFile = new File(dir, fileName);
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            fos.write(bytes);
        }
        return Uri.fromFile(outFile).toString();
    }
}
