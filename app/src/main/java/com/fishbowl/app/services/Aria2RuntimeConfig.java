package com.fishbowl.app.services;

import android.system.Os;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

/** Creates private, persistent aria2 configuration without touching legacy client data. */
public final class Aria2RuntimeConfig {
    private Aria2RuntimeConfig() {}

    public static File ensure(File configDir, File downloadsDir) throws Exception {
        if (configDir == null || downloadsDir == null) throw new IllegalArgumentException("Directories are required");
        if (!configDir.exists() && !configDir.mkdirs()) throw new IllegalStateException("Cannot create aria2 config directory");
        if (!downloadsDir.exists() && !downloadsDir.mkdirs()) throw new IllegalStateException("Cannot create aria2 downloads directory");

        File tokenFile = new File(configDir, "rpc-token");
        String token;
        if (tokenFile.isFile() && tokenFile.length() >= 32) {
            token = readText(tokenFile).trim();
        } else {
            byte[] random = new byte[32];
            new SecureRandom().nextBytes(random);
            StringBuilder hex = new StringBuilder(64);
            for (byte b : random) hex.append(String.format(java.util.Locale.ROOT, "%02x", b & 0xff));
            token = hex.toString();
            writePrivate(tokenFile, token + "\n");
        }

        File session = new File(configDir, "aria2.session");
        File config = new File(configDir, "aria2.conf");
        String body = "enable-rpc=true\n" +
                "rpc-listen-all=false\n" +
                "rpc-listen-port=6800\n" +
                "rpc-secret=" + token + "\n" +
                "rpc-allow-origin-all=false\n" +
                "disable-ipv6=true\n" +
                "dir=" + downloadsDir.getAbsolutePath() + "\n" +
                "continue=true\n" +
                "input-file=" + session.getAbsolutePath() + "\n" +
                "save-session=" + session.getAbsolutePath() + "\n" +
                "save-session-interval=30\n" +
                "max-concurrent-downloads=2\n" +
                "file-allocation=none\n" +
                "console-log-level=warn\n";
        if (!config.isFile() || !body.equals(readText(config))) {
            writePrivate(config, body);
        }
        return config;
    }

    public static String readToken(File configDir) throws Exception {
        File f = new File(configDir, "rpc-token");
        if (!f.isFile()) throw new IllegalStateException("aria2 RPC token is missing");
        String token = readText(f).trim();
        if (token.length() < 32) throw new IllegalStateException("aria2 RPC token is invalid");
        return token;
    }

    private static String readText(File file) throws Exception {
        try (java.io.FileInputStream in = new java.io.FileInputStream(file);
             java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
\n    private static void writePrivate(File file, String value) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(value.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        }
        try { Os.chmod(file.getAbsolutePath(), 0600); } catch (Throwable ignored) {
            file.setReadable(false, false);
            file.setReadable(true, true);
            file.setWritable(false, false);
            file.setWritable(true, true);
        }
    }
}
