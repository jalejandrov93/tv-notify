package dev.alejandro.tvnotify;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class LanServerTest {
    private final BlockingQueue<NotificationPayload> mReceived = new LinkedBlockingQueue<>();
    private LanServer mServer;

    @After public void stop() {
        if (mServer != null) mServer.stop();
    }

    private int start(int deadlineMs) throws Exception {
        int port = freePort();
        mServer = new LanServer(port, deadlineMs, 50, LanRequest::handle, mReceived::add, null);
        mServer.start();
        await(LanServer.State.LISTENING);
        return port;
    }

    private void await(LanServer.State state) throws InterruptedException {
        for (int i = 0; i < 200 && mServer.state() != state; i++) Thread.sleep(10);
        assertEquals(state, mServer.state());
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private static Socket open(int port) throws IOException {
        Socket socket = new Socket(InetAddress.getLoopbackAddress(), port);
        socket.setSoTimeout(4_000);
        return socket;
    }

    private static String post(int port, String body) throws IOException {
        try (Socket socket = open(port)) {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            socket.getOutputStream().write(("POST /notify HTTP/1.1\r\nContent-Length: " + bytes.length + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            socket.getOutputStream().write(bytes);
            StringBuilder answer = new StringBuilder();
            for (int b; (b = socket.getInputStream().read()) != -1; ) answer.append((char) b);
            return answer.toString();
        }
    }

    @Test public void deliversANoticeAndAnswersAsBefore() throws Exception {
        String answer = post(start(2_000), "{\"title\":\"Hola\",\"text\":\"Ñandú\",\"level\":\"ok\"}");
        assertTrue(answer, answer.startsWith("HTTP/1.1 200 OK\r\n"));
        assertTrue(answer, answer.endsWith("{\"ok\":true}"));
        assertEquals("Ñandú", mReceived.poll(1, TimeUnit.SECONDS).getText());
    }

    @Test public void aSilentClientDoesNotHoldUpTheNext() throws Exception {
        int port = start(3_000);
        try (Socket silent = open(port)) {
            long before = System.nanoTime();
            assertTrue(post(port, "{\"text\":\"x\"}").contains("200 OK"));
            assertTrue((System.nanoTime() - before) / 1_000_000 < 1_000);
        }
    }

    @Test public void aClientThatDripsBytesIsCutAtTheDeadline() throws Exception {
        int port = start(400);
        try (Socket slow = open(port)) {
            long before = System.nanoTime();
            boolean cut = false;
            while (!cut && (System.nanoTime() - before) / 1_000_000 < 3_000) {
                try {
                    slow.getOutputStream().write('G');
                    slow.getOutputStream().flush();
                } catch (IOException closed) {
                    cut = true;
                }
                Thread.sleep(50);
            }
            assertTrue(cut);
        }
    }

    @Test public void stoppingClosesOpenConnectionsAtOnce() throws Exception {
        int port = start(10_000);
        try (Socket silent = open(port)) {
            silent.getOutputStream().write('G');
            Thread.sleep(200);
            mServer.stop();
            silent.setSoTimeout(1_500);
            try {
                assertEquals(-1, silent.getInputStream().read());
            } catch (java.net.SocketTimeoutException stillOpen) {
                throw new AssertionError("the connection is still open", stillOpen);
            } catch (IOException reset) {
                // closed with a reset: also closed
            }
        }
    }

    @Test public void aBusyPortIsReportedAndRetried() throws Exception {
        ServerSocket other = new ServerSocket(0);
        int port = other.getLocalPort();
        mServer = new LanServer(port, 2_000, 50, LanRequest::handle, mReceived::add, null);
        mServer.start();
        await(LanServer.State.PORT_BUSY);
        other.close();
        await(LanServer.State.LISTENING);
        assertTrue(post(port, "{\"text\":\"x\"}").contains("200 OK"));
    }
}
