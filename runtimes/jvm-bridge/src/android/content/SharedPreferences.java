package android.content;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public interface SharedPreferences {
    Map<String, ?> getAll();
    String getString(String key, String defValue);
    Set<String> getStringSet(String key, Set<String> defValues);
    int getInt(String key, int defValue);
    long getLong(String key, long defValue);
    float getFloat(String key, float defValue);
    boolean getBoolean(String key, boolean defValue);
    boolean contains(String key);
    Editor edit();

    interface Editor {
        Editor putString(String key, String value);
        Editor putStringSet(String key, Set<String> values);
        Editor putInt(String key, int value);
        Editor putLong(String key, long value);
        Editor putFloat(String key, float value);
        Editor putBoolean(String key, boolean value);
        Editor remove(String key);
        Editor clear();
        boolean commit();
        void apply();
    }

    final class InMemory implements SharedPreferences {
        private final Map<String, Object> data = new ConcurrentHashMap<>();

        @Override public Map<String, ?> getAll() { return data; }
        @Override public String getString(String key, String defValue) { Object v = data.get(key); return v instanceof String ? (String) v : defValue; }
        @SuppressWarnings("unchecked")
        @Override public Set<String> getStringSet(String key, Set<String> defValues) { Object v = data.get(key); return v instanceof Set ? (Set<String>) v : defValues; }
        @Override public int getInt(String key, int defValue) { Object v = data.get(key); return v instanceof Number ? ((Number) v).intValue() : defValue; }
        @Override public long getLong(String key, long defValue) { Object v = data.get(key); return v instanceof Number ? ((Number) v).longValue() : defValue; }
        @Override public float getFloat(String key, float defValue) { Object v = data.get(key); return v instanceof Number ? ((Number) v).floatValue() : defValue; }
        @Override public boolean getBoolean(String key, boolean defValue) { Object v = data.get(key); return v instanceof Boolean ? (Boolean) v : defValue; }
        @Override public boolean contains(String key) { return data.containsKey(key); }

        @Override
        public Editor edit() {
            return new Editor() {
                @Override public Editor putString(String k, String v) { if (v == null) data.remove(k); else data.put(k, v); return this; }
                @Override public Editor putStringSet(String k, Set<String> v) { if (v == null) data.remove(k); else data.put(k, v); return this; }
                @Override public Editor putInt(String k, int v) { data.put(k, v); return this; }
                @Override public Editor putLong(String k, long v) { data.put(k, v); return this; }
                @Override public Editor putFloat(String k, float v) { data.put(k, v); return this; }
                @Override public Editor putBoolean(String k, boolean v) { data.put(k, v); return this; }
                @Override public Editor remove(String k) { data.remove(k); return this; }
                @Override public Editor clear() { data.clear(); return this; }
                @Override public boolean commit() { return true; }
                @Override public void apply() {}
            };
        }
    }
}
