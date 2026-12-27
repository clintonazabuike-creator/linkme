package com.azutech.linkme;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String API_URL = "https://azutechhub.name.ng/linkme/api.php";

    private EditText labelInput;
    private EditText urlInput;
    private TextView statusView;
    private LinearLayout listLayout;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0F172A"));
        root.setPadding(36, 72, 36, 32);

        TextView title = new TextView(this);
        title.setText("Link Me");
        title.setTextColor(Color.WHITE);
        title.setTextSize(28f);

        TextView brand = new TextView(this);
        brand.setText("Azu Tech Hub by Smile");
        brand.setTextColor(Color.parseColor("#38BDF8"));
        brand.setTextSize(14f);
        brand.setPadding(0, 4, 0, 28);

        labelInput = new EditText(this);
        labelInput.setHint("Label (e.g. Portfolio)");
        labelInput.setTextColor(Color.WHITE);
        labelInput.setHintTextColor(Color.parseColor("#64748B"));

        urlInput = new EditText(this);
        urlInput.setHint("URL (e.g. azutechhub.name.ng)");
        urlInput.setTextColor(Color.WHITE);
        urlInput.setHintTextColor(Color.parseColor("#64748B"));

        Button saveBtn = new Button(this);
        saveBtn.setText("Save Link");
        saveBtn.setBackgroundColor(Color.parseColor("#2563EB"));
        saveBtn.setTextColor(Color.WHITE);
        saveBtn.setOnClickListener(v -> saveLink());

        statusView = new TextView(this);
        statusView.setText("Loading links...");
        statusView.setTextColor(Color.parseColor("#94A3B8"));
        statusView.setTextSize(12f);
        statusView.setPadding(0, 20, 0, 12);

        ScrollView scroll = new ScrollView(this);
        listLayout = new LinearLayout(this);
        listLayout.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listLayout);

        root.addView(title);
        root.addView(brand);
        root.addView(labelInput);
        root.addView(urlInput);
        root.addView(saveBtn);
        root.addView(statusView);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        fetchLinks();
    }

    private void fetchLinks() {
        new Thread(() -> {
            try {
                String res = httpGet(API_URL + "?action=list");
                JSONArray arr = new JSONObject(res).getJSONArray("links");
                ui.post(() -> renderLinks(arr));
            } catch (Exception e) {
                ui.post(() -> statusView.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    private void saveLink() {
        String label = labelInput.getText().toString().trim();
        String url = urlInput.getText().toString().trim();
        if (url.isEmpty()) {
            statusView.setText("Enter a URL first.");
            return;
        }
        statusView.setText("Saving...");
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject()
                        .put("action", "add")
                        .put("label", label)
                        .put("url", url);
                String res = httpPost(API_URL, body.toString());
                JSONArray arr = new JSONObject(res).getJSONArray("links");
                ui.post(() -> {
                    labelInput.setText("");
                    urlInput.setText("");
                    renderLinks(arr);
                });
            } catch (Exception e) {
                ui.post(() -> statusView.setText("Save failed: " + e.getMessage()));
            }
        }).start();
    }

    private void deleteLink(String id) {
        statusView.setText("Deleting...");
        new Thread(() -> {
            try {
                JSONObject body = new JSONObject()
                        .put("action", "delete")
                        .put("id", id);
                String res = httpPost(API_URL, body.toString());
                JSONArray arr = new JSONObject(res).getJSONArray("links");
                ui.post(() -> renderLinks(arr));
            } catch (Exception e) {
                ui.post(() -> statusView.setText("Delete failed: " + e.getMessage()));
            }
        }).start();
    }

    private void renderLinks(JSONArray links) {
        listLayout.removeAllViews();
        statusView.setText(links.length() + " saved • Tap to open • Long-press to delete");

        for (int i = 0; i < links.length(); i++) {
            try {
                JSONObject item = links.getJSONObject(i);
                String id = item.getString("id");
                String label = item.getString("label");
                String url = item.getString("url");
                String saved = item.optString("saved", "");

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackgroundColor(Color.parseColor("#1E293B"));
                card.setPadding(32, 24, 32, 24);

                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                params.setMargins(0, 0, 0, 16);
                card.setLayoutParams(params);

                TextView labelView = new TextView(this);
                labelView.setText(label);
                labelView.setTextColor(Color.WHITE);
                labelView.setTextSize(17f);

                TextView urlView = new TextView(this);
                urlView.setText(url + (saved.isEmpty() ? "" : "  •  " + saved));
                urlView.setTextColor(Color.parseColor("#94A3B8"));
                urlView.setTextSize(12f);
                urlView.setPadding(0, 6, 0, 0);

                card.addView(labelView);
                card.addView(urlView);

                card.setOnClickListener(v -> {
                    Intent iOpen = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(iOpen);
                });
                card.setOnLongClickListener(v -> {
                    deleteLink(id);
                    return true;
                });

                listLayout.addView(card);
            } catch (Exception ignored) {}
        }
    }

    private String httpGet(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        return readAll(c.getInputStream());
    }

    private String httpPost(String url, String json) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("Content-Type", "application/json");
        try (OutputStream os = c.getOutputStream()) {
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }
        return readAll(c.getInputStream());
    }

    private String readAll(InputStream is) throws Exception {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        }
    }
}
