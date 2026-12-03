package android.database.sqlite;

import java.io.Closeable;

public abstract class SQLiteClosable implements Closeable {
    private int mReferenceCount = 1;

    protected abstract void onAllReferencesReleased();

    public void acquireReference() {
        synchronized (this) {
            mReferenceCount++;
        }
    }

    public void releaseReference() {
        boolean refCountIsZero;
        synchronized (this) {
            refCountIsZero = --mReferenceCount == 0;
        }
        if (refCountIsZero) {
            onAllReferencesReleased();
        }
    }

    @Override
    public void close() {
        releaseReference();
    }
}
