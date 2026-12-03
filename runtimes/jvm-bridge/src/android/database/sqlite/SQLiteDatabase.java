package android.database.sqlite;

import android.content.ContentValues;
import android.database.Cursor;

public class SQLiteDatabase extends SQLiteClosable {
    public static final int OPEN_READWRITE = 0;
    public static final int OPEN_READONLY = 1;
    public static final int CREATE_IF_NECESSARY = 0x10000000;
    public static final int CONFLICT_REPLACE = 5;

    private boolean open = true;
    private String path = ":memory:";

    public SQLiteDatabase() {}

    public SQLiteDatabase(String path) {
        this.path = path;
    }

    public static SQLiteDatabase openOrCreateDatabase(String path, Object factory) {
        return new SQLiteDatabase(path);
    }

    public static SQLiteDatabase openDatabase(String path, Object factory, int flags) {
        return new SQLiteDatabase(path);
    }

    public void execSQL(String sql) {}
    public void execSQL(String sql, Object[] bindArgs) {}
    public long insert(String table, String nullColumnHack, ContentValues values) { return -1L; }
    public long insertWithOnConflict(String table, String nullColumnHack, ContentValues initialValues, int conflictAlgorithm) { return -1L; }
    public long replace(String table, String nullColumnHack, ContentValues initialValues) { return -1L; }
    public int update(String table, ContentValues values, String whereClause, String[] whereArgs) { return 0; }
    public int delete(String table, String whereClause, String[] whereArgs) { return 0; }
    public Cursor rawQuery(String sql, String[] selectionArgs) { return null; }
    public Cursor query(String table, String[] columns, String selection, String[] selectionArgs, String groupBy, String having, String orderBy) { return null; }
    public Cursor query(String table, String[] columns, String selection, String[] selectionArgs, String groupBy, String having, String orderBy, String limit) { return null; }
    public void beginTransaction() {}
    public void setTransactionSuccessful() {}
    public void endTransaction() {}
    public boolean isOpen() { return open; }
    public String getPath() { return path; }

    @Override
    protected void onAllReferencesReleased() {
        open = false;
    }
}
