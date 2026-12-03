package com.family.h3k;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Bundle;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;

public class H3kVoiceReceiver extends BroadcastReceiver {
    private static TextToSpeech ttsEngine;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;

        // Lấy tiêu đề và nội dung từ thông báo nội bộ của chính Family H3K
        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        if (title == null && intent.getExtras() != null) {
            Object t = intent.getExtras().get("android.title");
            Object b = intent.getExtras().get("android.text");
            if (t != null) title = t.toString();
            if (b != null) body = b.toString();
        }

        String rawText = ((title != null ? title : "") + ". " + (body != null ? body : "")).trim();
        // Lọc bỏ biểu tượng cảm xúc (emoji) để giọng đọc tiếng Việt mượt mà
        final String cleanSpeech = rawText.replaceAll("[^\\p{L}\\p{N}\\p{P}\\p{Z}]", " ").replaceAll("\\s+", " ").trim();
        if (cleanSpeech.isEmpty() || cleanSpeech.equals(".")) return;

        // Giữ CPU tỉnh tạm thời 15 giây để đọc hết câu ngay cả khi tắt màn hình
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        final PowerManager.WakeLock wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK, "FamilyH3K:VoiceWakeLock"
        );
        wakeLock.acquire(15000L);

        final Context appContext = context.getApplicationContext();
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
                params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "H3K_SPEAK");
                ttsEngine.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, params, "H3K_SPEAK");
            } else {
                if (wakeLock.isHeld()) wakeLock.release();
            }
        });
    }
}
