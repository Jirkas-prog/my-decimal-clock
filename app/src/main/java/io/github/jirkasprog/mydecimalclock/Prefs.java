package io.github.jirkasprog.mydecimalclock;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

final class Prefs {
    static SharedPreferences get(Context c) {
        return c.getSharedPreferences("clock", Context.MODE_PRIVATE);
    }
    static boolean cs(Context c) {
        return get(c).getString("language", Locale.getDefault().getLanguage()).equals("cs");
    }
    static boolean tenHours(Context c) {
        return get(c).getBoolean("tenHours", false);
    }
    static boolean halfDay(Context c) {
        return get(c).getBoolean("halfDay", false);
    }
    private Prefs() {}
}
