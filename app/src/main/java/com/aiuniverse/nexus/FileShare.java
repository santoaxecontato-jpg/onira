package com.aiuniverse.nexus;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Hands one chosen file to one app through a temporary, unguessable address. Not exported. */
public final class FileShare extends ContentProvider {
    private static final Map<String,File> SHARED = new ConcurrentHashMap<>();
    static Uri share(File f) {
        if (SHARED.size() > 60) SHARED.clear();
        String id = UUID.randomUUID().toString(); SHARED.put(id, f);
        return new Uri.Builder().scheme("content").authority("com.aiuniverse.nexus.files").appendPath(id).appendPath(f.getName()).build();
    }
    static String mime(String name) {
        int dot = name.lastIndexOf('.');
        String t = dot < 0 ? null : MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(dot + 1).toLowerCase(Locale.ROOT));
        return t == null ? "application/octet-stream" : t;
    }
    private static File file(Uri u) { return u.getPathSegments().isEmpty() ? null : SHARED.get(u.getPathSegments().get(0)); }
    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { File f = file(u); return f == null ? null : mime(f.getName()); }
    @Override public ParcelFileDescriptor openFile(Uri u, String mode) throws FileNotFoundException {
        File f = file(u); if (f == null) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.parseMode(mode));
    }
    @Override public Cursor query(Uri u, String[] proj, String s, String[] a, String o) {
        File f = file(u); if (f == null) return null;
        String[] cols = proj == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : proj;
        Object[] row = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) row[i] = OpenableColumns.DISPLAY_NAME.equals(cols[i]) ? f.getName() : OpenableColumns.SIZE.equals(cols[i]) ? (Object) f.length() : null;
        MatrixCursor c = new MatrixCursor(cols, 1); c.addRow(row); return c;
    }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
