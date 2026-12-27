package com.nooralsalah.app;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Locale;

public final class AppLanguage {
    private AppLanguage() { }

    public static boolean isArabic(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("NoorSettings", Context.MODE_PRIVATE);
        String choice = prefs.getString("app_language", "auto");
        if ("ar".equals(choice)) return true;
        if ("en".equals(choice)) return false;
        return Locale.getDefault().getLanguage().toLowerCase(Locale.ROOT).startsWith("ar");
    }

    public static String text(Context context, String arabic, String english) {
        return isArabic(context) ? arabic : english;
    }
}
