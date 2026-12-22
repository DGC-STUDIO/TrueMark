package com.truemark.app;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/**
 * Saves certified lossless PNG images into Pictures/TrueMark/ so they appear in the Gallery
 * with the Owner Name included in the file name.
 */
public class ImageSaver {

    public static class SaveResult {
        public final Uri uri;
        public final String displayPath;

        public SaveResult(Uri uri, String displayPath) {
            this.uri = uri;
            this.displayPath = displayPath;
        }
    }

    public static SaveResult saveCertifiedPng(Context context, byte[] pngBytes, String fileName) throws IOException {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = context.getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/TrueMark");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);

            Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IOException("Could not create MediaStore entry.");
            }
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new IOException("Failed to open output stream.");
                out.write(pngBytes);
                out.flush();
            }

            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
            return new SaveResult(uri, "Pictures/TrueMark/" + fileName);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "TrueMark");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("Could not create directory: " + dir.getAbsolutePath());
            }
            File outFile = new File(dir, fileName);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
                fos.write(pngBytes);
                fos.flush();
            }
            MediaScannerConnection.scanFile(context, new String[]{outFile.getAbsolutePath()},
                    new String[]{"image/png"}, null);
            return new SaveResult(Uri.fromFile(outFile), "Pictures/TrueMark/" + fileName);
        }
    }
}
