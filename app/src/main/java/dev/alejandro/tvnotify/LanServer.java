package dev.alejandro.tvnotify;

import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Tiny HTTP/1.1 server for the LAN. A few workers answer at the same time and every connection has a total time limit,
 * so a slow client cannot hold up the rest. While the port is taken it keeps trying, with growing waits.
 */
final class LanServer {
    enum State { STOPPED, LISTENING, PORT_BUSY }

    interface Handler {
        LanRequest.Result handle(String method, String path, String body);
    }

    interface Receiver {
        void onNotice(NotificationPayload payload);
    }

    interface StateListener {
        void onState(State state);
    }

    private static final int MAX_HEADER_BYTES = 16384;
    private static final int MAX_HEADER_LINE_BYTES = 4096;
    private static final int WORKERS = 4;
    private static final int WAITING = 8;
    private static final long MAX_RETRY_MS = 60_000L;

    private final int mPort;
    private final int mDeadlineMs;
    private final long mRetryMs;
    private final Handler mHandler;
    private final Receiver mReceiver;
    private final StateListener mListener;
    private final ThreadPoolExecutor mWorkers =
            new ThreadPoolExecutor(WORKERS, WORKERS, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(WAITING));
    private final ScheduledExecutorService mDeadlines = Executors.newSingleThreadScheduledExecutor();
    private final Set<Socket> mOpen = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private volatile State mState = State.STOPPED;
    private volatile boolean mRunning;
    private volatile ServerSocket mSocket;
    private Thread mThread;

    /** The listener may be null; it is called from the server's own thread. */
    LanServer(int port, int deadlineMs, long retryMs, Handler handler, Receiver receiver, StateListener listener) {
        mPort = port;
        mDeadlineMs = deadlineMs;
        mRetryMs = retryMs;
        mHandler = handler;
        mReceiver = receiver;
        mListener = listener;
        mWorkers.allowCoreThreadTimeOut(true);
    }

    State state() {
        return mState;
    }

    void start() {
        mRunning = true;
        mThread = new Thread(this::run, "notify-lan");
        mThread.start();
    }

    /** Final: a stopped server cannot start again. */
    void stop() {
        mRunning = false;
        closeQuietly(mSocket);
        if (mThread != null) mThread.interrupt();
        mWorkers.shutdownNow();
        mDeadlines.shutdownNow();
        for (Socket socket : mOpen) closeQuietly(socket); // interrupting a worker does not end its read
    }

    private void run() {
        long wait = mRetryMs;
        while (mRunning) {
            try (ServerSocket server = new ServerSocket()) {
                mSocket = server;
                server.setReuseAddress(true);
                server.bind(new InetSocketAddress(mPort));
                wait = mRetryMs;
                setState(State.LISTENING);
                while (mRunning) accept(server.accept());
            } catch (IOException e) {
                if (!mRunning) break;
                setState(State.PORT_BUSY);
                try {
                    Thread.sleep(wait);
                } catch (InterruptedException stopped) {
                    break;
                }
                wait = Math.min(MAX_RETRY_MS, wait * 2);
            }
        }
        setState(State.STOPPED);
    }

    private void setState(State state) {
        if (mState == state) return;
        mState = state;
        if (mListener != null) mListener.onState(state);
    }

    private void accept(Socket socket) {
        mOpen.add(socket); // before the pools: once they are shut down they refuse it, and it closes below
        try {
            ScheduledFuture<?> deadline = mDeadlines.schedule(() -> closeQuietly(socket), mDeadlineMs, TimeUnit.MILLISECONDS);
            mWorkers.execute(() -> {
                try {
                    handleConnection(socket);
                } catch (IOException dropped) {
                    // The client left or ran out of time; it already sees the closed connection.
                } finally {
                    deadline.cancel(false);
                    release(socket);
                }
            });
        } catch (RejectedExecutionException full) {
            release(socket);
        }
    }

    private void release(Socket socket) {
        mOpen.remove(socket);
        closeQuietly(socket);
    }

    private void handleConnection(Socket socket) throws IOException {
        InputStream in = socket.getInputStream();
        String requestLine = readLine(in);
        if (requestLine == null || requestLine.isEmpty()) {
            return;
        }
        String[] parts = requestLine.split(" ");
        String method = parts.length > 0 ? parts[0] : "";
        String path = parts.length > 1 ? parts[1] : "";

        int contentLength = 0;
        int headerBytes = 0;
        String line;
        while (headerBytes < MAX_HEADER_BYTES && (line = readLine(in)) != null && !line.isEmpty()) {
            headerBytes += line.length() + 2;
            int colon = line.indexOf(':');
            if (colon > 0 && "content-length".equalsIgnoreCase(line.substring(0, colon).trim())) {
                try {
                    contentLength = Integer.parseInt(line.substring(colon + 1).trim());
                } catch (NumberFormatException unused) {
                    contentLength = 0;
                }
            }
        }

        LanRequest.Result result = mHandler.handle(method, path, readBody(in, contentLength));
        NotificationPayload payload = result.toPayload();
        if (payload != null) mReceiver.onNotice(payload);
        writeResponse(socket, result);
    }

    private static String readBody(InputStream in, int contentLength) throws IOException {
        if (contentLength <= 0) {
            return "";
        }
        int limit = Math.min(contentLength, LanRequest.MAX_BODY_BYTES + 1);
        byte[] buffer = new byte[limit];
        int read = 0;
        while (read < limit) {
            int count = in.read(buffer, read, limit - read);
            if (count < 0) {
                break;
            }
            read += count;
        }
        return new String(buffer, 0, read, StandardCharsets.UTF_8);
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                buffer.write(b);
            }
            if (buffer.size() > MAX_HEADER_LINE_BYTES) {
                throw new IOException("Header line too long");
            }
        }
        if (b == -1 && buffer.size() == 0) {
            return null;
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private static void writeResponse(Socket socket, LanRequest.Result result) throws IOException {
        byte[] body = result.getBody().getBytes(StandardCharsets.UTF_8);
        String head = "HTTP/1.1 " + result.getStatus() + " " + reasonPhrase(result.getStatus()) + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n";
        OutputStream out = socket.getOutputStream();
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private static String reasonPhrase(int status) {
        if (status == 200) {
            return "OK";
        }
        if (status == 202) {
            return "Accepted";
        }
        if (status == 403) {
            return "Forbidden";
        }
        if (status == 409) {
            return "Conflict";
        }
        if (status == 400) {
            return "Bad Request";
        }
        if (status == 413) {
            return "Payload Too Large";
        }
        return "Not Found";
    }

    private static void closeQuietly(Closeable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (IOException ignored) {
            // nothing left to release
        }
    }
}
