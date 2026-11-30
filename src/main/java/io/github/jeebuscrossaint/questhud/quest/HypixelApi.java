package io.github.jeebuscrossaint.questhud.quest;

import io.github.jeebuscrossaint.questhud.QuestHUD;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Minimal GET client for api.hypixel.net. */
final class HypixelApi {
    static final String BASE = "https://api.hypixel.net/v2/";

    static final class Response {
        final int code;
        final String body;

        Response(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    private HypixelApi() {
    }

    /** Never throws for HTTP errors; the status code is in the response. */
    static Response get(String path, String apiKey) throws IOException {
        HttpURLConnection conn = (HttpURLConnection) new URL(BASE + path).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", QuestHUD.NAME + "/" + QuestHUD.VERSION);
        if (apiKey != null && !apiKey.isEmpty()) {
            conn.setRequestProperty("API-Key", apiKey);
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String body = "";
        if (in != null) {
            try (InputStream s = in) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = s.read(buf)) != -1) out.write(buf, 0, n);
                body = new String(out.toByteArray(), StandardCharsets.UTF_8);
            }
        }
        conn.disconnect();
        return new Response(code, body);
    }
}
