package com.family.h3k;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import org.json.JSONObject;

public class H3kVoiceReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;

        String title = intent.getStringExtra("title");
        String body = intent.getStringExtra("body");
        String speechText = intent.getStringExtra("speechText");

        Bundle extras = intent.getExtras();
        if (extras != null) {
            for (String key : extras.keySet()) {
                Object val = extras.get(key);
                if (val instanceof String && ((String) val).trim().startsWith("{")) {
                    try {
                        JSONObject json = new JSONObject((String) val);
                        if (title == null || title.isEmpty()) title = json.optString("title", "");
                        if (body == null || body.isEmpty()) body = json.optString("body", "");
                        JSONObject extraObj = json.optJSONObject("extra");
                        if (extraObj != null && extraObj.has("speechText")) {
                            speechText = extraObj.optString("speechText", "");
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        String rawText = (speechText != null && !speechText.trim().isEmpty())
            ? speechText
            : ((title != null ? title : "") + ". " + (body != null ? body : "")).trim();

        if (!rawText.isEmpty() && !rawText.equals(".")) {
            Intent serviceIntent = new Intent(context, H3kSpeechService.class);
            serviceIntent.putExtra("speechText", rawText);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        }
    }
}
