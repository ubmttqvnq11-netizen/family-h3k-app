package com.family.h3k;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import androidx.core.app.NotificationCompat;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Locale;

public class H3KMessagingService extends FirebaseMessagingService {
    private static TextToSpeech ttsEngine;

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        String title = "Family H3K";
        String body = "";
        String speechText = "";

        if (remoteMessage.getData().size() > 0) {
            if (remoteMessage.getData().containsKey("title")) title = remoteMessage.getData().get("title");
            if (remoteMessage.getData().containsKey("body")) body = remoteMessage.getData().get("body");
            if (remoteMessage.getData().containsKey("speechText")) speechText = remoteMessage.getData().get("speechText");
        }
        if (remoteMessage.getNotification() != null) {
            if (remoteMessage.getNotification().getTitle() != null) title = remoteMessage.getNotification().getTitle();
            if (remoteMessage.getNotification().getBody() != null) body = remoteMessage.getNotification().getBody();
        }
        if (speechText == null || speechText.trim().isEmpty()) {
            speechText = title + ". " + body;
        }

        // Lọc bỏ biểu tượng cảm xúc (emoji) để giọng đọc tiếng Việt mượt mà
        final String cleanSpeech = speechText
            .replaceAll("[^\\p{L}\\p{N}\\p{P}\\p{Z}]", " ")
            .replaceAll("\\s+", " ")
            .trim();

        showLockScreenNotification(title, body);
        if (!cleanSpeech.isEmpty() && !cleanSpeech.equals(".")) {
            speakOnLockScreen(cleanSpeech);
        }
    }

    private void speakOnLockScreen(final String textToRead) {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        final PowerManager.WakeLock wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK, "FamilyH3K:FCMVoiceWakeLock"
        );
        wakeLock.acquire(15000L);

        final Context appContext = getApplicationContext();
        if (ttsEngine != null) {
            try { ttsEngine.shutdown(); } catch (Exception ignored) {}
        }

        ttsEngine = new TextToSpeech(appContext, status -> {
            if (status == TextToSpeech.SUCCESS) {
                ttsEngine.setLanguage(new Locale("vi", "VN"));
                ttsEngine.setSpeechRate(0.95f);
                ttsEngine.setAudioAttributes(
                    new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                );

                ttsEngine.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String utteranceId) {}
                    @Override public void onDone(String utteranceId) {
                        if (wakeLock.isHeld()) wakeLock.release();
                    }
                    @Override public void onError(String utteranceId) {
                        if (wakeLock.isHeld()) wakeLock.release();
                    }
                });

                Bundle params = new Bundle();
                params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "H3K_FCM_SPEAK");
                ttsEngine.speak(textToRead, TextToSpeech.QUEUE_FLUSH, params, "H3K_FCM_SPEAK");
            } else {
                if (wakeLock.isHeld()) wakeLock.release();
            }
        });
    }

    private void showLockScreenNotification(String title, String body) {
        String channelId = "h3k_voice_channel";
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                channelId, "Thông báo giọng nói Family H3K", NotificationManager.IMPORTANCE_HIGH
            );
            channel.setLockscreenVisibility(NotificationCompat.VISIBILITY_PUBLIC);
            channel.enableVibration(true);
            manager.createNotificationChannel(channel);
        }

        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent);

        manager.notify((int) System.currentTimeMillis(), builder.build());
    }
}
