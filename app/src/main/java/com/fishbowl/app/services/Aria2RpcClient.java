package com.fishbowl.app.services;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicLong;

/** Small authenticated JSON-RPC client for the local aria2 daemon. */
public final class Aria2RpcClient {
    private static final AtomicLong IDS = new AtomicLong(1);
    private final String endpoint;
    private final String secret;
    private final int timeoutMs;

    public Aria2RpcClient(String secret) {
        this("http://127.0.0.1:6800/jsonrpc", secret, 1800);
    }

    public Aria2RpcClient(String endpoint, String secret, int timeoutMs) {
        if (endpoint == null || !endpoint.startsWith("http://127.0.0.1:")) {
            throw new IllegalArgumentException("aria2 RPC endpoint must use localhost HTTP");
        }
        if (secret == null || secret.trim().isEmpty()) {
            throw new IllegalArgumentException("aria2 RPC secret is required");
        }
        this.endpoint = endpoint;
        this.secret = secret;
        this.timeoutMs = Math.max(250, timeoutMs);
    }

    public JSONObject call(String method, JSONArray params) throws Exception {
        JSONObject request = new JSONObject();
        long id = IDS.getAndIncrement();
        request.put("jsonrpc", "2.0");
        request.put("id", id);
        request.put("method", method);
        JSONArray args = new JSONArray();
        args.put("token:" + secret);
        if (params != null) {
            for (int i = 0; i < params.length(); i++) args.put(params.get(i));
        }
        request.put("params", args);

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(timeoutMs);
            connection.setReadTimeout(timeoutMs);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            byte[] payload = request.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream out = connection.getOutputStream()) { out.write(payload); }
            int status = connection.getResponseCode();
            InputStream input = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
            if (input == null) throw new IllegalStateException("aria2 RPC HTTP " + status);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (InputStream in = input) {
                byte[] buffer = new byte[2048];
                int count;
                while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
            }
            JSONObject response = new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            if (response.has("error")) throw new IllegalStateException("aria2 RPC error: " + response.optJSONObject("error"));
            if (response.optLong("id", -1) != id || !response.has("result")) {
                throw new IllegalStateException("Invalid aria2 JSON-RPC response");
            }
            return response;
        } finally {
            connection.disconnect();
        }
    }

    public boolean isReady() {
        try {
            call("aria2.getVersion", new JSONArray());
            call("aria2.getGlobalStat", new JSONArray());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    public void shutdown() throws Exception {
        call("aria2.shutdown", new JSONArray());
    }
}
