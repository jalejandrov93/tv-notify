package dev.alejandro.tvnotify;

import android.content.Intent;
import android.os.Bundle;

public final class NotificationPayload {
    public static final String DEFAULT_LEVEL = "info";
    public static final int DEFAULT_SECONDS = 6;
    public static final String DEFAULT_TITLE = "Aviso";
    public static final int MAX_SECONDS = 30;
    public static final int MIN_SECONDS = 1;
    private final String app;
    private final String level;
    private final int seconds;
    private final String text;
    private final String title;

    public static int clampSeconds(int i) {
        if (i <= 0) {
            return 6;
        }
        if (i < 1) {
            return 1;
        }
        if (i > 30) {
            return 30;
        }
        return i;
    }

    public NotificationPayload(String str, String str2, String str3, int i, String str4) {
        this.title = (str == null || str.trim().isEmpty()) ? DEFAULT_TITLE : str.trim();
        this.text = str2 != null ? str2.trim() : "";
        String strNormalizeLevel = normalizeLevel(str3);
        this.level = strNormalizeLevel;
        this.seconds = clampSeconds(i);
        this.app = (str4 == null || str4.trim().isEmpty()) ? null : str4.trim();
    }

    public String getTitle() {
        return this.title;
    }

    public String getText() {
        return this.text;
    }

    public String getLevel() {
        return this.level;
    }

    public int getSeconds() {
        return this.seconds;
    }

    public String getApp() {
        return this.app;
    }

    public static String normalizeLevel(String str) {
        if (str == null) {
            return DEFAULT_LEVEL;
        }
        String lowerCase = str.trim().toLowerCase();
        String str2 = "ok";
        if (!"ok".equals(lowerCase) && !"success".equals(lowerCase)) {
            str2 = "warn";
            if (!"warn".equals(lowerCase) && !"warning".equals(lowerCase)) {
                str2 = "error";
                if (!"error".equals(lowerCase) && !"err".equals(lowerCase)) {
                    return DEFAULT_LEVEL;
                }
            }
        }
        return str2;
    }

    public static NotificationPayload fromFields(String str, String str2, String str3, Integer num, String str4) {
        return new NotificationPayload(str, str2, str3, num == null ? DEFAULT_SECONDS : num.intValue(), str4);
    }

    public static NotificationPayload fromIntent(Intent intent) {
        if (intent == null) {
            return fromFields(null, null, null, null, null);
        }
        Bundle extras = intent.getExtras();
        if (extras == null) {
            return fromFields(null, null, null, null, null);
        }
        String stringExtra = getStringExtra(extras, "title", "android.intent.extra.TITLE");
        String stringExtra2 = getStringExtra(extras, "text", "message", "android.intent.extra.TEXT");
        String stringExtra3 = getStringExtra(extras, "level", "type");
        String stringExtra4 = getStringExtra(extras, "app", "source", "caption");
        int iIntValue = 6;
        try {
            if (extras.containsKey("seconds")) {
                Object obj = extras.get("seconds");
                if (obj instanceof Number) {
                    iIntValue = ((Number) obj).intValue();
                } else if (obj instanceof String) {
                    iIntValue = Integer.parseInt(((String) obj).trim());
                }
            } else if (extras.containsKey("duration")) {
                Object obj2 = extras.get("duration");
                if (obj2 instanceof Number) {
                    iIntValue = ((Number) obj2).intValue();
                } else if (obj2 instanceof String) {
                    iIntValue = Integer.parseInt(((String) obj2).trim());
                }
            }
        } catch (NumberFormatException unused) {
        }
        return fromFields(stringExtra, stringExtra2, stringExtra3, iIntValue, stringExtra4);
    }

    private static String getStringExtra(Bundle bundle, String... strArr) {
        Object obj;
        for (String str : strArr) {
            if (bundle.containsKey(str) && (obj = bundle.get(str)) != null) {
                return String.valueOf(obj);
            }
        }
        return null;
    }
}
