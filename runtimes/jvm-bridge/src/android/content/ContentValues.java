package android.content;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public final class ContentValues {
    private final HashMap<String, Object> mValues = new HashMap<>();

    public ContentValues() {}
    public ContentValues(int size) {}
    public ContentValues(ContentValues from) {
        if (from != null) mValues.putAll(from.mValues);
    }

    public void put(String key, String value) { mValues.put(key, value); }
    public void put(String key, Byte value) { mValues.put(key, value); }
    public void put(String key, Short value) { mValues.put(key, value); }
    public void put(String key, Integer value) { mValues.put(key, value); }
    public void put(String key, Long value) { mValues.put(key, value); }
    public void put(String key, Float value) { mValues.put(key, value); }
    public void put(String key, Double value) { mValues.put(key, value); }
    public void put(String key, Boolean value) { mValues.put(key, value); }
    public void put(String key, byte[] value) { mValues.put(key, value); }
    public void putNull(String key) { mValues.put(key, null); }
    public Object get(String key) { return mValues.get(key); }
    public String getAsString(String key) { Object v = mValues.get(key); return v == null ? null : String.valueOf(v); }
    public Integer getAsInteger(String key) { Object v = mValues.get(key); return v instanceof Number ? ((Number) v).intValue() : null; }
    public Long getAsLong(String key) { Object v = mValues.get(key); return v instanceof Number ? ((Number) v).longValue() : null; }
    public boolean containsKey(String key) { return mValues.containsKey(key); }
    public void remove(String key) { mValues.remove(key); }
    public void clear() { mValues.clear(); }
    public int size() { return mValues.size(); }
    public Set<Map.Entry<String, Object>> valueSet() { return mValues.entrySet(); }
    public Set<String> keySet() { return mValues.keySet(); }
}
