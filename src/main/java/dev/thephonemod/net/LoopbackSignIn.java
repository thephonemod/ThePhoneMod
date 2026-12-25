package dev.thephonemod.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;

final class LoopbackSignIn {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long WAIT_MS = 300000L;
    private final ServerSocket server;
    private final String verifier;
    private final String state;
    private final String redirectUri;
    private final String pageUrl;
    private final Done done;
    private volatile boolean closed;

    LoopbackSignIn(String authUrl, String clientId, String scopes, Done done) throws IOException {
        this.done = done;
        this.server = new ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"));
        this.server.setSoTimeout(1000);
        this.verifier = random(48);
        this.state = random(24);
        this.redirectUri = "http://127.0.0.1:" + this.server.getLocalPort() + "/";
        this.pageUrl = authUrl
            + "?client_id="
            + enc(clientId)
            + "&redirect_uri="
            + enc(this.redirectUri)
            + "&response_type=code&scope="
            + enc(scopes)
            + "&code_challenge="
            + challenge(this.verifier)
            + "&code_challenge_method=S256&state="
            + this.state
            + "&access_type=offline&prompt=consent";
        Thread t = new Thread(this::listen, "The Phone Mod Google sign-in");
        t.setDaemon(true);
        t.start();
    }

    String pageUrl() {
        return this.pageUrl;
    }

    String verifier() {
        return this.verifier;
    }

    String redirectUri() {
        return this.redirectUri;
    }

    void close() {
        this.closed = true;

        try {
            this.server.close();
        } catch (IOException ignored) {
        }
    }

    private void listen() {
        long until = System.currentTimeMillis() + 300000L;

        try {
            while (true) {
                Socket s;
                while (true) {
                    if (this.closed || System.currentTimeMillis() >= until) {
                        if (!this.closed) {
                            this.finish(null, "Sign-in timed out - try again");
                        }

                        return;
                    }

                    try {
                        s = this.server.accept();
                        break;
                    } catch (SocketTimeoutException ignored) {
                    }
                }

                final Socket conn = s;
                try (conn) {
                    s.setSoTimeout(5000);
                    String target = requestTarget(s.getInputStream());
                    if (target == null || !target.startsWith("/?") && !target.equals("/")) {
                        respond(s.getOutputStream(), 404, "Not here.");
                    } else {
                        Map<String, String> q = query(target);
                        if (this.state.equals(q.get("state"))) {
                            String code = q.get("code");
                            String err = q.get("error");
                            if (code != null && !code.isEmpty()) {
                                respond(s.getOutputStream(), 200, "You're signed in to BlockCast. You can close this tab and go back to Minecraft.");
                                this.finish(code, null);
                            } else {
                                respond(s.getOutputStream(), 200, "Sign-in was cancelled. You can close this tab.");
                                this.finish(null, "access_denied".equals(err) ? "Sign-in was cancelled" : "Google said no" + (err == null ? "" : ": " + err));
                            }
                            break;
                        }

                        respond(s.getOutputStream(), 400, "This sign-in link is out of date. Go back to Minecraft and try again.");
                    }
                } catch (IOException ignored) {
                }
            }
        } catch (IOException e) {
            if (!this.closed) {
                this.finish(null, "Sign-in stopped: " + e.getMessage());
            }

            return;
        } finally {
            this.close();
        }
    }

    private void finish(String code, String why) {
        Minecraft.getInstance().execute(() -> this.done.accept(this, code, why));
    }

    private static String requestTarget(InputStream in) throws IOException {
        StringBuilder line = new StringBuilder();

        int c;
        while ((c = in.read()) != -1 && c != 10) {
            if (line.length() > 4096) {
                return null;
            }

            if (c != 13) {
                line.append((char)c);
            }
        }

        String[] parts = line.toString().split(" ");
        return parts.length >= 2 && parts[0].equals("GET") ? parts[1] : null;
    }

    private static Map<String, String> query(String target) {
        Map<String, String> m = new HashMap<>();
        int q = target.indexOf('?');
        if (q < 0) {
            return m;
        }

        for (String part : target.substring(q + 1).split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2) {
                m.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        }

        return m;
    }

    private static void respond(OutputStream out, int status, String message) throws IOException {
        String html = "<!doctype html><meta charset=utf-8><title>The Phone Mod</title><body style=\"font-family:sans-serif;background:#111;color:#eee;display:flex;align-items:center;justify-content:center;height:90vh\"><p style=\"font-size:20px\">"
            + message
            + "</p>";
        byte[] body = html.getBytes(StandardCharsets.UTF_8);
        String head = "HTTP/1.1 "
            + status
            + (status == 200 ? " OK" : (status == 404 ? " Not Found" : " Bad Request"))
            + "\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: "
            + body.length
            + "\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private static String random(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    static String challenge(String verifier) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    interface Done {
        void accept(LoopbackSignIn from, String code, String error);
    }
}
