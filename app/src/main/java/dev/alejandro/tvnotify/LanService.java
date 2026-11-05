package dev.alejandro.tvnotify;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;

/**
 * Foreground service that receives notifications over the LAN using a tiny HTTP/1.1 server.
 */
public class LanService extends Service {
    public static final String CHANNEL_ID = "lan";
    private static final int MAX_HEADER_BYTES = 16384;
    private static final int MAX_HEADER_LINE_BYTES = 4096;
    private static final int NOTIFICATION_ID = 1;
    private static final String TAG = "TVNotify";
    private static final int TIMEOUT_MS = 5000;

    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean mRunning;
    private ServerSocket mServerSocket;
    private Thread mServerThread;

    public static void start(Context context) {
        Intent intent = new Intent(context, LanService.class);
        if (Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    @Override // android.app.Service
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override // android.app.Service
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        startForeground(NOTIFICATION_ID, buildNotification());
        startServer();
    }

    @Override // android.app.Service
    public int onStartCommand(Intent intent, int i, int i2) {
        return START_STICKY;
    }

    @Override // android.app.Service
    public void onDestroy() {
        mRunning = false;
        closeQuietly(mServerSocket);
        mServerSocket = null;
        Thread thread = mServerThread;
        mServerThread = null;
        if (thread != null) {
            thread.interrupt();
        }
        stopForeground(true);
        super.onDestroy();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < 26) {
            return;
        }
        NotificationManager manager = (NotificationManager) getSystemService("notification");
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getString(R.string.lan_channel_name), NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(getString(R.string.lan_channel_description));
        manager.createNotificationChannel(channel);
    }

    private Notification buildNotification() {
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= 26) {
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        return builder
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(getString(R.string.lan_notification_title))
                .setContentText(getString(R.string.lan_notification_text))
                .setOngoing(true)
                .build();
    }

    private void startServer() {
        if (mServerThread != null) {
            return;
        }
        mRunning = true;
        mServerThread = new Thread(new Runnable() {
            @Override // java.lang.Runnable
            public void run() {
                serve();
            }
        }, "tvnotify-lan");
        mServerThread.start();
    }

    private void serve() {
        ServerSocket server = null;
        try {
            server = new ServerSocket();
            mServerSocket = server;
            server.setReuseAddress(true);
            server.bind(new InetSocketAddress(LanRequest.PORT));
            Log.i(TAG, "LAN server listening on port " + LanRequest.PORT);
            while (mRunning) {
                Socket socket = null;
                try {
                    socket = server.accept();
                    socket.setSoTimeout(TIMEOUT_MS);
                    handleConnection(socket);
                } catch (SocketTimeoutException e) {
                    Log.w(TAG, "LAN request timed out");
                } catch (IOException e) {
                    if (mRunning) {
                        Log.w(TAG, "LAN connection failed: " + e.getMessage());
                    }
                } finally {
                    closeQuietly(socket);
                }
            }
        } catch (IOException e) {
            if (mRunning) {
                Log.e(TAG, "Cannot listen on LAN port " + LanRequest.PORT, e);
            }
        } finally {
            closeQuietly(server);
            if (mServerSocket == server) {
                mServerSocket = null;
            }
        }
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

        LanRequest.Result result = LanRequest.handle(method, path, readBody(in, contentLength));
        final NotificationPayload payload = result.toPayload();
        if (payload != null) {
            mMainHandler.post(new Runnable() {
                @Override // java.lang.Runnable
                public void run() {
                    BannerManager.getInstance(LanService.this).showBanner(payload, null);
                }
            });
        }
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
        if (status == 400) {
            return "Bad Request";
        }
        if (status == 413) {
            return "Payload Too Large";
        }
        return "Not Found";
    }

    private static void closeQuietly(ServerSocket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException unused) {
        }
    }

    private static void closeQuietly(Socket socket) {
        if (socket == null) {
            return;
        }
        try {
            socket.close();
        } catch (IOException unused) {
        }
    }
}
