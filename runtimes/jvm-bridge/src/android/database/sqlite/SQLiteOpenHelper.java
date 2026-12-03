package android.database.sqlite;

import android.content.Context;

public abstract class SQLiteOpenHelper implements AutoCloseable {
    private final SQLiteDatabase db;

    public SQLiteOpenHelper(Context context, String name, Object factory, int version) {
        this.db = new SQLiteDatabase(name == null ? ":memory:" : name);
    }

    public abstract void onCreate(SQLiteDatabase db);
    public abstract void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion);
    public void onDowngrade(SQLiteDatabase db, int oldVersion, int newVersion) {}
    public void onOpen(SQLiteDatabase db) {}

    public SQLiteDatabase getWritableDatabase() {
        return db;
    }

    public SQLiteDatabase getReadableDatabase() {
        return db;
    }

    @Override
    public void close() {
        db.close();
    }
}
