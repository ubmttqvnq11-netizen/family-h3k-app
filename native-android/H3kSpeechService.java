package com.family.h3k;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import androidx.core.app.NotificationCompat;
import java.util.Locale;

public class H3kSpeechService extends Service {
    private TextToSpeech ttsEngine;
    private PowerManager.WakeLock wakeLock;
    private static final String CHANNEL_ID = "h3k_foreground_tts";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createNotificationChannel();
        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Family H3K đang đọc nhắc nhở")
            .setContentText("Đang phát thông báo bằng giọng nói...")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build();

        // Chạy ở chế độ Foreground để Android không được phép giết tiến trình khi tắt app
        startForeground(9991, notification);

        String textToRead = (intent != null) ? intent.getStringExtra("speechText") : "";
        if (textToRead == null || textToRead.trim().isEmpty()) {
            stopSelfAndRelease();
            return START_NOT_STICKY;
        }

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        @SuppressWarnings("deprecation")
        PowerManager.WakeLock wl = pm.newWakeLock(
            PowerManager.SCREEN_DIM_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
            "FamilyH3K:ForegroundTTS"
        );
        wakeLock = wl;
        wakeLock.acquire(20000L);

        final String cleanSpeech = textToRead
            .replaceAll("[^\\p{L}\\p{N}\\p{P}\\p{Z}]", " ")
            .replaceAll("\\s+", " ")
            .trim();

        ttsEngine = new TextToSpeech(getApplicationContext(), status -> {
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
                    @Override public void onDone(String utteranceId) { stopSelfAndRelease(); }
                    @Override public void onError(String utteranceId) { stopSelfAndRelease(); }
                });

                Bundle params = new Bundle();
                params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "H3K_FG_SPEAK");
                ttsEngine.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, params, "H3K_FG_SPEAK");
            } else {
                stopSelfAndRelease();
            }
        });

        return START_NOT_STICKY;
    }

    private void stopSelfAndRelease() {
        try {
            if (ttsEngine != null) {
                ttsEngine.stop();
                ttsEngine.shutdown();
            }
        } catch (Exception ignored) {}
        try {
            if (wakeLock != null && wakeLock.isHeld()) {
                wakeLock.release();
            }
        } catch (Exception ignored) {}
        stopForeground(true);
        stopSelf();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_ID,
                "Dịch vụ đọc giọng nói nền H3K",
                NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(serviceChannel);
        }
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
