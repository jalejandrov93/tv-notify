package dev.alejandro.tvnotify;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class LanRequestTest {

    private static LanRequest.Result notify(String body) {
        return LanRequest.handle("POST", "/notify", body);
    }

    @Test
    public void validNotifyWithAllFields() {
        LanRequest.Result result = notify(
                "{\"title\":\"Build\",\"text\":\"Deploy done\",\"level\":\"warn\",\"seconds\":9,\"app\":\"CI\"}");

        assertEquals(200, result.getStatus());
        assertEquals("{\"ok\":true}", result.getBody());
        assertEquals("Build", result.getTitle());
        assertEquals("Deploy done", result.getText());
        assertEquals("warn", result.getLevel());
        assertEquals(Integer.valueOf(9), result.getSeconds());
        assertEquals("CI", result.getApp());

        NotificationPayload payload = result.toPayload();
        assertEquals("Build", payload.getTitle());
        assertEquals("Deploy done", payload.getText());
        assertEquals("warn", payload.getLevel());
        assertEquals(9, payload.getSeconds());
        assertEquals("CI", payload.getApp());
        assertEquals(NotificationPayload.COLOR_WARN, payload.getLevelColor());
    }

    @Test
    public void textOnlyAppliesDefaults() {
        LanRequest.Result result = notify("{\"text\":\"Hello TV\"}");

        assertEquals(200, result.getStatus());
        assertEquals("{\"ok\":true}", result.getBody());
        assertNull(result.getTitle());
        assertNull(result.getLevel());
        assertNull(result.getSeconds());
        assertNull(result.getApp());

        NotificationPayload payload = result.toPayload();
        assertEquals("Aviso", payload.getTitle());
        assertEquals("Hello TV", payload.getText());
        assertEquals("info", payload.getLevel());
        assertEquals(6, payload.getSeconds());
        assertNull(payload.getApp());
    }

    @Test
    public void blankTextIsRejected() {
        LanRequest.Result blank = notify("{\"title\":\"Build\",\"text\":\"   \"}");
        assertEquals(400, blank.getStatus());
        assertEquals("{\"ok\":false,\"error\":\"text required\"}", blank.getBody());
        assertNull(blank.toPayload());

        LanRequest.Result missing = notify("{\"title\":\"Build\"}");
        assertEquals(400, missing.getStatus());
        assertEquals("{\"ok\":false,\"error\":\"text required\"}", missing.getBody());
    }

    @Test
    public void malformedJsonIsRejected() {
        LanRequest.Result result = notify("{\"text\":");
        assertEquals(400, result.getStatus());
        assertEquals("{\"ok\":false,\"error\":\"bad json\"}", result.getBody());
        assertNull(result.toPayload());
    }

    @Test
    public void bodyLargerThanLimitIsRejected() {
        StringBuilder sb = new StringBuilder("{\"text\":\"");
        for (int i = 0; i < 8200; i++) {
            sb.append('a');
        }
        sb.append("\"}");

        LanRequest.Result result = notify(sb.toString());
        assertEquals(413, result.getStatus());
        assertEquals("{\"ok\":false,\"error\":\"too large\"}", result.getBody());
        assertNull(result.toPayload());
    }

    @Test
    public void healthCheckAlwaysSucceeds() {
        LanRequest.Result result = LanRequest.handle("GET", "/health", "");

        assertEquals(200, result.getStatus());
        assertEquals("{\"ok\":true,\"app\":\"tvnotify\"}", result.getBody());
        assertNull(result.toPayload());
    }

    @Test
    public void unknownMethodOrPathIsNotFound() {
        assertEquals(404, LanRequest.handle("GET", "/nope", "").getStatus());
        assertEquals(404, LanRequest.handle("POST", "/notify/extra", "").getStatus());
        assertEquals(404, LanRequest.handle("GET", "/notify", "").getStatus());

        LanRequest.Result result = LanRequest.handle("GET", "/nope", "");
        assertEquals("{\"ok\":false,\"error\":\"not found\"}", result.getBody());
    }

    @Test
    public void secondsAreClamped() {
        assertEquals(30, notify("{\"text\":\"x\",\"seconds\":45}").toPayload().getSeconds());
        assertEquals(1, notify("{\"text\":\"x\",\"seconds\":1}").toPayload().getSeconds());
        assertEquals(6, notify("{\"text\":\"x\",\"seconds\":0}").toPayload().getSeconds());
        assertEquals(6, notify("{\"text\":\"x\",\"seconds\":-10}").toPayload().getSeconds());
        assertEquals(6, notify("{\"text\":\"x\",\"seconds\":\"nope\"}").toPayload().getSeconds());
        assertEquals(12, notify("{\"text\":\"x\",\"seconds\":\"12\"}").toPayload().getSeconds());
    }

    @Test
    public void levelIsNormalizedLikeBroadcasts() {
        String[] levels = {"ok", "SUCCESS", "warning", "ERR", "verbose", " error "};
        for (String level : levels) {
            NotificationPayload payload = notify("{\"text\":\"x\",\"level\":\"" + level + "\"}").toPayload();
            assertEquals(NotificationPayload.normalizeLevel(level), payload.getLevel());
        }
        assertEquals("info", notify("{\"text\":\"x\"}").toPayload().getLevel());
    }
}
