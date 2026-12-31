package com.vpateliya.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;

public class MainActivity extends Activity {
    private static final String API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent";

    private final JSONArray history = new JSONArray();
    private SharedPreferences prefs;
    private TextView chat;
    private EditText input;
    private Button send;
    private ScrollView scroll;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 32, 32, 32);

        Button keyButton = new Button(this);
        keyButton.setText("API Key");
        keyButton.setOnClickListener(v -> askKey());
        root.addView(keyButton);

        chat = new TextView(this);
        chat.setTextSize(16);
        chat.setTextIsSelectable(true);
        scroll = new ScrollView(this);
        scroll.addView(chat);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        input = new EditText(this);
        input.setHint("Sawaal likhiye...");
        root.addView(input);

        send = new Button(this);
        send.setText("Bhejo");
        send.setOnClickListener(v -> ask());
        root.addView(send);

        setContentView(root);
        if (prefs.getString("key", "").isEmpty()) askKey();
    }

    private void askKey() {
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("Gemini API key daaliye")
                .setView(field)
                .setPositiveButton("Save", (d, w) ->
                        prefs.edit().putString("key", field.getText().toString().trim()).apply())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void ask() {
        String question = input.getText().toString().trim();
        String key = prefs.getString("key", "");
        if (question.isEmpty()) return;
        if (key.isEmpty()) {
            askKey();
            return;
        }
        send.setEnabled(false);
        input.setText("");
        show("Aap: " + question);

        new Thread(() -> {
            String reply;
            try {
                JSONObject user = message("user", question);
                JSONArray contents = new JSONArray(history.toString());
                contents.put(user);
                reply = call(key, new JSONObject().put("contents", contents));
                history.put(user);
                history.put(message("model", reply));
            } catch (Exception e) {
                reply = "Error: " + e.getMessage();
            }
            String text = reply;
            runOnUiThread(() -> {
                show("Assistant: " + text);
                send.setEnabled(true);
            });
        }).start();
    }

    private static JSONObject message(String role, String text) throws Exception {
        return new JSONObject().put("role", role)
                .put("parts", new JSONArray().put(new JSONObject().put("text", text)));
    }

    private static String call(String key, JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(API_URL).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(20000);
            c.setReadTimeout(60000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("x-goog-api-key", key);
            try (OutputStream out = c.getOutputStream()) {
                out.write(body.toString().getBytes("UTF-8"));
            }
            int status = c.getResponseCode();
            InputStream in = status < 400 ? c.getInputStream() : c.getErrorStream();
            String response = "";
            if (in != null) {
                try (Scanner s = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
                    if (s.hasNext()) response = s.next();
                }
            }
            if (status >= 400) throw new Exception("HTTP " + status + " " + response);
            JSONArray parts = new JSONObject(response).getJSONArray("candidates")
                    .getJSONObject(0).getJSONObject("content").getJSONArray("parts");
            StringBuilder answer = new StringBuilder();
            for (int i = 0; i < parts.length(); i++) {
                answer.append(parts.getJSONObject(i).optString("text"));
            }
            return answer.toString();
        } finally {
            c.disconnect();
        }
    }

    private void show(String line) {
        chat.append(line + "\n\n");
        scroll.post(() -> scroll.fullScroll(ScrollView.FOCUS_DOWN));
    }
}
