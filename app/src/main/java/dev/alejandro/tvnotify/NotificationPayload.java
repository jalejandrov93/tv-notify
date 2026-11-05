package dev.alejandro.tvnotify;

import android.content.Intent;
import android.os.Bundle;

public final class NotificationPayload {
    public static final int COLOR_ERROR = 0xFFD71921;
    public static final int COLOR_INFO = 0xFFE8E8E8;
    public static final int COLOR_OK = 0xFF4A9E5C;
    public static final int COLOR_WARN = 0xFFD4A843;
    public static final String DEFAULT_LEVEL = "info";
    public static final int DEFAULT_SECONDS = 6;
    public static final String DEFAULT_TITLE = "Aviso";
    public static final int MAX_SECONDS = 30;
    public static final int MIN_SECONDS = 1;
    private final String app;
    private final String level;
    private final int levelColor;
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
        this.levelColor = getColorForLevel(strNormalizeLevel);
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

    public int getLevelColor() {
        return this.levelColor;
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

    /* JADX WARN: Code duplicated, block: B:23:0x0046  */
    public static int getColorForLevel(String str) {
        byte b;
        String strNormalizeLevel = normalizeLevel(str);
        int iHashCode = strNormalizeLevel.hashCode();
        if (iHashCode != 3548) {
            if (iHashCode != 3237038) {
                if (iHashCode != 3641990) {
                    if (iHashCode == 96784904 && strNormalizeLevel.equals("error")) {
                        b = 2;
                    } else {
                        b = -1;
                    }
                } else if (strNormalizeLevel.equals("warn")) {
                    b = 1;
                } else {
                    b = -1;
                }
            } else if (strNormalizeLevel.equals(DEFAULT_LEVEL)) {
                b = 3;
            } else {
                b = -1;
            }
        } else if (strNormalizeLevel.equals("ok")) {
            b = 0;
        } else {
            b = -1;
        }
        if (b == 0) {
            return COLOR_OK;
        }
        if (b != 1) {
            return b != 2 ? COLOR_INFO : COLOR_ERROR;
        }
        return COLOR_WARN;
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
