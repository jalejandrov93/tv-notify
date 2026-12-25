package dev.alejandro.tvnotify;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** Receives the sealed notices that Google delivers to the phone. */
public class PushService extends FirebaseMessagingService {
    @Override
    public void onMessageReceived(RemoteMessage message) {
        String envelope = message.getData().get("e");
        if (envelope != null) NoticeInbox.get(this).receive(envelope);
    }

    @Override
    public void onNewToken(String token) {
        PairedSenders.get(this).setToken(token);
    }
}
