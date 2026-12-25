package dev.alejandro.tvnotify;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

/** One notice as the phone keeps it. */
final class Notice {
    private static final long DAY_MS = 86_400_000L;
    private static final long MAX_DELAY_MS = 28L * DAY_MS;

    static final class Option {
        final String label;
        final String description;

        Option(String label, String description) {
            this.label = label;
            this.description = description;
        }
    }

    final String id;
    final String level;
    final String title;
    final String text;
    /** Folder of the work it belongs to, or empty. */
    final String project;
    final List<Option> options;
    final long sentAt;
    final long arrivedAt;
    final boolean opened;
    private final String mOptions; // label<TAB>description, one per line, as it travels

    private Notice(String id, String level, String title, String text, String project, String options, long sentAt, long arrivedAt, boolean opened) {
        this.id = id;
        this.level = NotificationPayload.normalizeLevel(level);
        this.title = title == null || title.trim().isEmpty() ? NotificationPayload.DEFAULT_TITLE : title.trim();
        this.text = text == null ? "" : text.trim();
        this.project = project == null ? "" : project.trim();
        this.sentAt = sentAt;
        this.arrivedAt = arrivedAt;
        this.opened = opened;
        mOptions = options == null ? "" : options;
        List<Option> list = new ArrayList<>();
        for (String line : mOptions.split("\n")) {
            String[] parts = line.split("\t", 2);
            if (!parts[0].trim().isEmpty()) list.add(new Option(parts[0].trim(), parts.length > 1 ? parts[1].trim() : ""));
        }
        this.options = Collections.unmodifiableList(list);
    }

    /** From the fields of an accepted envelope. */
    static Notice from(Map<String, Object> fields, long arrivedAt) {
        Object at = fields.get("at");
        Object arrived = fields.get("arrived");
        return new Notice(Envelope.text(fields, "id"), Envelope.text(fields, "level"), Envelope.text(fields, "title"), Envelope.text(fields, "text"),
                Envelope.text(fields, "project"), Envelope.text(fields, "options"), at instanceof Number ? ((Number) at).longValue() : arrivedAt,
                arrived instanceof Number ? ((Number) arrived).longValue() : arrivedAt, Boolean.TRUE.equals(fields.get("opened")));
    }

    /** From [toJson], or null when the line is damaged. */
    static Notice parse(String json) {
        Map<String, Object> fields = LanRequest.parse(json);
        return fields == null || Envelope.text(fields, "id") == null || fields.get("arrived") == null ? null : from(fields, 0L);
    }

    String toJson() {
        return "{\"id\":" + LanRequest.quote(id) + ",\"at\":" + sentAt + ",\"arrived\":" + arrivedAt + ",\"opened\":" + opened
                + ",\"level\":\"" + level + "\",\"title\":" + LanRequest.quote(title) + ",\"text\":" + LanRequest.quote(text)
                + ",\"project\":" + LanRequest.quote(project) + ",\"options\":" + LanRequest.quote(mOptions) + "}";
    }

    Notice asOpened() {
        return new Notice(id, level, title, text, project, mOptions, sentAt, arrivedAt, true);
    }

    /** When it happened: a PC with its clock ahead never puts a notice in the future. */
    long at() {
        return Math.min(sentAt, arrivedAt);
    }

    /** How long it took to arrive, or -1 when the two clocks disagree. */
    long delay() {
        long delay = arrivedAt - sentAt;
        return delay < 0 || delay > MAX_DELAY_MS ? -1 : delay;
    }

    /** Calendar days between [at] and [now]: 0 is today. */
    static int daysAgo(long at, long now, TimeZone zone) {
        return (int) (Math.floorDiv(now + zone.getOffset(now), DAY_MS) - Math.floorDiv(at + zone.getOffset(at), DAY_MS));
    }

    static String duration(long ms) {
        long seconds = Math.max(1, ms / 1000);
        if (seconds < 60) return seconds + "\u00A0s";
        if (seconds < 3600) return seconds / 60 + "\u00A0min";
        if (seconds < 86_400) return seconds / 3600 + "\u00A0h";
        long days = seconds / 86_400;
        return days == 1 ? "1\u00A0día" : days + "\u00A0días";
    }
}
