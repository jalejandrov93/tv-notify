package dev.alejandro.tvnotify;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Pure request handling for the LAN HTTP endpoint. No Android Context is used so the
 * behaviour can be exercised by local JVM unit tests.
 */
public final class LanRequest {
    public static final int MAX_BODY_BYTES = 8192;
    public static final int PORT = 8765;
    public static final String PATH_HEALTH = "/health";
    public static final String PATH_NOTIFY = "/notify";

    private static final String BODY_BAD_JSON = "{\"ok\":false,\"error\":\"bad json\"}";
    private static final String BODY_NOT_FOUND = "{\"ok\":false,\"error\":\"not found\"}";
    private static final String BODY_OK = "{\"ok\":true}";
    // Lets a client that scans the subnet tell this app from any other web server on the same port.
    private static final String BODY_HEALTH = "{\"ok\":true,\"app\":\"tvnotify\"}";
    private static final String BODY_TEXT_REQUIRED = "{\"ok\":false,\"error\":\"text required\"}";
    private static final String BODY_TOO_LARGE = "{\"ok\":false,\"error\":\"too large\"}";

    private LanRequest() {
    }

    public static Result handle(String method, String path, String body) {
        String requestPath = path == null ? "" : path;
        int queryIndex = requestPath.indexOf('?');
        if (queryIndex >= 0) {
            requestPath = requestPath.substring(0, queryIndex);
        }
        String requestBody = body == null ? "" : body;
        if ("GET".equals(method) && PATH_HEALTH.equals(requestPath)) {
            return new Result(200, BODY_HEALTH, null, null, null, null, null);
        }
        if (!"POST".equals(method) || !PATH_NOTIFY.equals(requestPath)) {
            return new Result(404, BODY_NOT_FOUND, null, null, null, null, null);
        }
        if (requestBody.getBytes(StandardCharsets.UTF_8).length > MAX_BODY_BYTES) {
            return new Result(413, BODY_TOO_LARGE, null, null, null, null, null);
        }
        Map<String, Object> fields;
        try {
            fields = parseObject(requestBody);
        } catch (BadJsonException e) {
            return new Result(400, BODY_BAD_JSON, null, null, null, null, null);
        }
        String text = asString(fields.get("text"));
        if (text == null || text.trim().isEmpty()) {
            return new Result(400, BODY_TEXT_REQUIRED, null, null, null, null, null);
        }
        return new Result(200, BODY_OK, asString(fields.get("title")), text,
                asString(fields.get("level")), asInteger(fields.get("seconds")),
                asString(fields.get("app")));
    }

    /** The fields of a flat JSON object, or null when it is malformed. */
    static Map<String, Object> parse(String json) {
        try {
            return parseObject(json == null ? "" : json);
        } catch (BadJsonException e) {
            return null;
        }
    }

    /** [text] as a JSON string, quotes included. */
    static String quote(String text) {
        StringBuilder out = new StringBuilder("\"");
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < ' ') out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    private static String asString(Object obj) {
        if (obj == null) {
            return null;
        }
        return String.valueOf(obj);
    }

    private static Integer asInteger(Object obj) {
        if (obj instanceof Number) {
            return Integer.valueOf(((Number) obj).intValue());
        }
        if (obj instanceof String) {
            try {
                return Integer.valueOf(Integer.parseInt(((String) obj).trim()));
            } catch (NumberFormatException unused) {
                return null;
            }
        }
        return null;
    }

    /**
     * Parses a flat JSON object whose values are strings, numbers, booleans or null.
     * Nested objects and arrays are rejected as malformed.
     */
    private static Map<String, Object> parseObject(String str) throws BadJsonException {
        int[] pos = {0};
        Map<String, Object> fields = new HashMap<String, Object>();
        skipWhitespace(str, pos);
        expect(str, pos, '{');
        skipWhitespace(str, pos);
        if (peek(str, pos) == '}') {
            pos[0]++;
        } else {
            while (true) {
                skipWhitespace(str, pos);
                String key = readString(str, pos);
                skipWhitespace(str, pos);
                expect(str, pos, ':');
                skipWhitespace(str, pos);
                fields.put(key, readValue(str, pos));
                skipWhitespace(str, pos);
                char separator = next(str, pos);
                if (separator == '}') {
                    break;
                }
                if (separator != ',') {
                    throw new BadJsonException();
                }
            }
        }
        skipWhitespace(str, pos);
        if (pos[0] != str.length()) {
            throw new BadJsonException();
        }
        return fields;
    }

    private static Object readValue(String str, int[] pos) throws BadJsonException {
        char c = peek(str, pos);
        if (c == '"') {
            return readString(str, pos);
        }
        if (c == '{' || c == '[') {
            throw new BadJsonException();
        }
        if (str.startsWith("null", pos[0])) {
            pos[0] += 4;
            return null;
        }
        if (str.startsWith("true", pos[0])) {
            pos[0] += 4;
            return Boolean.TRUE;
        }
        if (str.startsWith("false", pos[0])) {
            pos[0] += 5;
            return Boolean.FALSE;
        }
        if (c == '-' || (c >= '0' && c <= '9')) {
            return readNumber(str, pos);
        }
        throw new BadJsonException();
    }

    private static Object readNumber(String str, int[] pos) throws BadJsonException {
        int start = pos[0];
        while (pos[0] < str.length()) {
            char c = str.charAt(pos[0]);
            if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') {
                pos[0]++;
            } else {
                break;
            }
        }
        String token = str.substring(start, pos[0]);
        if (token.isEmpty()) {
            throw new BadJsonException();
        }
        try {
            return Long.valueOf(token);
        } catch (NumberFormatException ignored) {
            try {
                return Double.valueOf(token);
            } catch (NumberFormatException unreadable) {
                throw new BadJsonException();
            }
        }
    }

    private static String readString(String str, int[] pos) throws BadJsonException {
        expect(str, pos, '"');
        StringBuilder sb = new StringBuilder();
        while (true) {
            char c = next(str, pos);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\') {
                char escape = next(str, pos);
                if (escape == '"' || escape == '\\' || escape == '/') {
                    sb.append(escape);
                } else if (escape == 'b') {
                    sb.append('\b');
                } else if (escape == 'f') {
                    sb.append('\f');
                } else if (escape == 'n') {
                    sb.append('\n');
                } else if (escape == 'r') {
                    sb.append('\r');
                } else if (escape == 't') {
                    sb.append('\t');
                } else if (escape == 'u') {
                    sb.append(readHex4(str, pos));
                } else {
                    throw new BadJsonException();
                }
            } else {
                if (c < ' ') {
                    throw new BadJsonException();
                }
                sb.append(c);
            }
        }
    }

    private static char readHex4(String str, int[] pos) throws BadJsonException {
        int value = 0;
        for (int i = 0; i < 4; i++) {
            if (pos[0] >= str.length()) {
                throw new BadJsonException();
            }
            int digit = Character.digit(str.charAt(pos[0]), 16);
            if (digit < 0) {
                throw new BadJsonException();
            }
            value = (value * 16) + digit;
            pos[0]++;
        }
        return (char) value;
    }

    private static void skipWhitespace(String str, int[] pos) {
        while (pos[0] < str.length()) {
            char c = str.charAt(pos[0]);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') {
                return;
            }
            pos[0]++;
        }
    }

    private static char peek(String str, int[] pos) throws BadJsonException {
        if (pos[0] >= str.length()) {
            throw new BadJsonException();
        }
        return str.charAt(pos[0]);
    }

    private static char next(String str, int[] pos) throws BadJsonException {
        char c = peek(str, pos);
        pos[0]++;
        return c;
    }

    private static void expect(String str, int[] pos, char expected) throws BadJsonException {
        if (next(str, pos) != expected) {
            throw new BadJsonException();
        }
    }

    private static final class BadJsonException extends Exception {
        private static final long serialVersionUID = 1L;
    }

    public static final class Result {
        private Map<String, Object> sealedFields;
        private final String app;
        private final String body;
        private final String level;
        private final Integer seconds;
        private final int status;
        private final String text;
        private final String title;

        private Result(int status, String body, String title, String text, String level,
                Integer seconds, String app) {
            this.status = status;
            this.body = body;
            this.title = title;
            this.text = text;
            this.level = level;
            this.seconds = seconds;
            this.app = app;
        }

        static Result of(int status, String body) {
            return new Result(status, body, null, null, null, null, null);
        }

        /** The same notice with another answer; a null-text result shows nothing. */
        Result answering(String newBody) {
            return new Result(status, newBody, title, text, level, seconds, app);
        }

        /** Marks the notice as sent by a paired sender, with all its fields. */
        Result sealed(Map<String, Object> fields) {
            sealedFields = fields;
            return this;
        }

        /** The fields of a new notice from a paired sender; null for anything else. */
        Map<String, Object> sealedFields() {
            return sealedFields;
        }

        static Result error(int status, String error) {
            return of(status, "{\"ok\":false,\"error\":" + quote(error) + "}");
        }

        public int getStatus() {
            return this.status;
        }

        public String getBody() {
            return this.body;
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

        public Integer getSeconds() {
            return this.seconds;
        }

        public String getApp() {
            return this.app;
        }

        /**
         * Builds the banner payload for a valid notify request, or null for every other result.
         */
        public NotificationPayload toPayload() {
            if (this.status != 200 || this.text == null) {
                return null;
            }
            return NotificationPayload.fromFields(this.title, this.text, this.level, this.seconds, this.app);
        }
    }
}
