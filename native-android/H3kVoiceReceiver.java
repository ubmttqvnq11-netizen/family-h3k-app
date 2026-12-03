package com.family.h3k;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Bundle;
import android.os.PowerManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import org.json.JSONObject;
import java.util.Locale;

public class H3kVoiceReceiver extends BroadcastReceiver {
    private static TextToSpeech ttsEngine;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;

        String title = "";
        String body = "";
        String speechText = "";

        // 1. Lấy dữ liệu trực tiếp nếu có
        if (intent.hasExtra("title")) title = intent.getStringExtra("title");
        if (intent.hasExtra("body")) body = intent.getStringExtra("body");
        if (intent.hasExtra("speechText")) speechText = intent.getStringExtra("speechText");

        // 2. Bóc tách chuỗi JSON từ Capacitor LocalNotifications (khi hẹn giờ chạy ngầm)
        Bundle extras = intent.getExtras();
        if (extras != null) {
            for (String key : extras.keySet()) {
                Object val = extras.get(key);
                if (val instanceof String) {
                    String strVal = (String) val;
                    if (strVal.trim().startsWith("{")) {
                        try {
                            JSONObject json = new JSONObject(strVal);
                            if (title == null || title.isEmpty()) title = json.optString("title", "");
                            if (body == null || body.isEmpty()) body = json.optString("body", "");
                            if (json.has("extra")) {
                                JSONObject extraObj = json.optJSONObject("extra");
                                if (extraObj != null && extraObj.has("speechText")) {
                                    speechText = extraObj.optString("speechText", "");
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
            if ((title == null || title.isEmpty()) && extras.get("android.title") != null) {
                title = String.valueOf(extras.get("android.title"));
            }
            if ((body == null || body.isEmpty()) && extras.get("android.text") != null) {
                body = String.valueOf(extras.get("android.text"));
            }
        }

        // Ưu tiên câu thoại đã tối ưu trong extra.speechText
        String rawText = (speechText != null && !speechText.trim().isEmpty())
            ? speechText
            : ((title != null ? title : "") + ". " + (body != null ? body : "")).trim();

        // Lọc bỏ emoji để đọc tiếng Việt tự nhiên
        final String cleanSpeech = rawText
            .replaceAll("[^\\p{L}\\p{N}\\p{P}\\p{Z}]", " ")
            .replaceAll("\\s+", " ")
            .trim();

        if (cleanSpeech.isEmpty() || cleanSpeech.equals(".")) return;

        // Đánh thức CPU và bật sáng nhẹ màn hình khóa trong 15 giây để đọc hết câu
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        @SuppressWarnings("deprecation")
        final PowerManager.WakeLock wakeLock = pm.newWakeLock(
            PowerManager.SCREEN_DIM_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
            "FamilyH3K:AlarmVoiceWakeLock"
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
                params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "H3K_ALARM_SPEAK");
                ttsEngine.speak(cleanSpeech, TextToSpeech.QUEUE_FLUSH, params, "H3K_ALARM_SPEAK");
            } else {
                if (wakeLock.isHeld()) wakeLock.release();
            }
        });
    }
}
