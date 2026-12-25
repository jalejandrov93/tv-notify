package dev.alejandro.tvnotify;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Opens Claude, where the person answers. Notify never sends an answer itself. */
final class ClaudeApp {
    private static final String PACKAGE = "com.anthropic.claude";
    private static final Uri CODE = Uri.parse("https://claude.ai/code");

    private ClaudeApp() {
    }

    /** The list of Claude Code sessions in the app; if it does not take that link, the app; without it, the browser. False if nothing opened. */
    static boolean open(Context c) {
        return start(c, new Intent(Intent.ACTION_VIEW, CODE).setPackage(PACKAGE))
                || start(c, c.getPackageManager().getLaunchIntentForPackage(PACKAGE))
                || start(c, new Intent(Intent.ACTION_VIEW, CODE));
    }

    private static boolean start(Context c, Intent intent) {
        if (intent == null) return false;
        try {
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
