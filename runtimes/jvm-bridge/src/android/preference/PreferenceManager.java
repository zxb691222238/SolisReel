package android.preference;

import android.content.Context;
import android.content.SharedPreferences;

public class PreferenceManager {
    public static SharedPreferences getDefaultSharedPreferences(Context context) {
        if (context == null) {
            return new SharedPreferences.InMemory();
        }
        return context.getSharedPreferences(context.getPackageName() + "_preferences", 0);
    }
}
