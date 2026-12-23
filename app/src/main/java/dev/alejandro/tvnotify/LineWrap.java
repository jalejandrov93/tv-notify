package dev.alejandro.tvnotify;

import java.util.ArrayList;
import java.util.List;

/** Greedy line breaking with an ellipsis, so every word can be placed and animated on its own. */
final class LineWrap {
    private static final String ELLIPSIS = "\u2026";

    interface Measure {
        float width(String text);
    }

    private LineWrap() {
    }

    static List<String> wrap(String text, float maxWidth, int maxLines, Measure measure) {
        List<String> lines = new ArrayList<>();
        String rest = text.trim().replaceAll("\\s+", " ");
        while (!rest.isEmpty()) {
            if (measure.width(rest) <= maxWidth) {
                lines.add(rest);
                break;
            }
            if (lines.size() == maxLines - 1) {
                lines.add(ellipsize(rest, maxWidth, measure));
                break;
            }
            int cut = fitting(rest, maxWidth, measure);
            int space = rest.charAt(cut) == ' ' ? cut : rest.lastIndexOf(' ', cut);
            if (space > 0) cut = space;
            lines.add(rest.substring(0, cut));
            rest = rest.substring(cut).trim();
        }
        return lines;
    }

    /** Length of the longest prefix that fits, at least one character. */
    private static int fitting(String text, float maxWidth, Measure measure) {
        int end = text.offsetByCodePoints(0, 1);
        while (end < text.length()) {
            int next = text.offsetByCodePoints(end, 1);
            if (measure.width(text.substring(0, next)) > maxWidth) break;
            end = next;
        }
        return end;
    }

    private static String ellipsize(String text, float maxWidth, Measure measure) {
        int end = fitting(text, maxWidth, measure);
        while (end > 0 && measure.width(text.substring(0, end).trim() + ELLIPSIS) > maxWidth) {
            end = text.offsetByCodePoints(end, -1);
        }
        return text.substring(0, end).trim() + ELLIPSIS;
    }
}
