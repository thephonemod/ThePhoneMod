package dev.thephonemod.stream;

import dev.thephonemod.net.Accounts;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import net.minecraft.client.Minecraft;

public final class TwitchRoom {
    private final Consumer<StreamChat.Line> sink;
    private final Deque<StreamChat.Line> own = new ArrayDeque<>();
    public int version;
    public volatile Twitch.State state = Twitch.State.OFF;
    public String channel = "";
    private Socket socket;
    private OutputStream out;
    private long reconnectAt;
    private int generation;

    TwitchRoom(Consumer<StreamChat.Line> sink) {
        this.sink = sink;
    }

    private void add(StreamChat.Line l) {
        if (this.sink != null) {
            this.sink.accept(l);
        } else {
            this.own.addLast(l);

            while (this.own.size() > 250) {
                this.own.removeFirst();
            }

            this.version++;
        }
    }

    private void note(String text) {
        this.add(new StreamChat.Line(StreamChat.Source.PHONE, "", 0, text, System.currentTimeMillis(), StreamChat.Kind.EVENT));
    }

    public List<StreamChat.Line> lines() {
        return new ArrayList<>(this.own);
    }

    public boolean connected() {
        return this.state == Twitch.State.CONNECTED;
    }

    public void connect(String ch) {
        String was = this.channel;
        this.disconnect();
        this.channel = ch.strip()
            .toLowerCase(Locale.ROOT)
            .replaceFirst("^(https?://)?(www\\.)?twitch\\.tv/", "")
            .replaceFirst("^#", "")
            .replaceAll("[/?].*", "");
        if (!this.channel.matches("[a-z0-9_]{2,25}")) {
            this.note("That isn't a Twitch channel name");
            this.channel = "";
        } else {
            if (!this.channel.equals(was)) {
                this.own.clear();
                this.version++;
            }

            this.state = Twitch.State.CONNECTING;
            if (Twitch.signedIn()) {
                Twitch.validate(this::open);
            } else {
                this.open();
            }
        }
    }

    private void open() {
        if (this.state == Twitch.State.CONNECTING) {
            String ch = this.channel;
            String token = Accounts.get("twitch.token");
            String nick = Twitch.signedIn() && !Twitch.login().isEmpty() ? Twitch.login() : "";
            int gen = ++this.generation;
            Thread t = new Thread(() -> this.run(gen, ch, token, nick), "The Phone Mod Twitch chat");
            t.setDaemon(true);
            t.start();
        }
    }

    public void disconnect() {
        this.state = Twitch.State.OFF;
        this.reconnectAt = 0L;
        this.generation++;
        Socket s = this.socket;
        this.socket = null;
        this.out = null;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }

    private void run(int gen, String ch, String token, String nick) {
        Socket s = null;

        try {
            SSLSocket tls = (SSLSocket)SSLSocketFactory.getDefault().createSocket();
            SSLParameters params = tls.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            params.setServerNames(List.of(new SNIHostName("irc.chat.twitch.tv")));
            tls.setSSLParameters(params);
            s = tls;
            s.connect(new InetSocketAddress("irc.chat.twitch.tv", 6697), 10000);
            tls.startHandshake();
            Socket mine = s;
            OutputStream o = s.getOutputStream();
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            String user = nick.isEmpty() ? "justinfan" + ThreadLocalRandom.current().nextInt(10000, 99999) : nick;
            StringBuilder hello = new StringBuilder("CAP REQ :twitch.tv/tags twitch.tv/commands\r\n");
            if (!nick.isEmpty()) {
                hello.append("PASS oauth:").append(token).append("\r\n");
            }

            hello.append("NICK ").append(user).append("\r\nJOIN #").append(ch).append("\r\n");
            o.write(hello.toString().getBytes(StandardCharsets.UTF_8));
            o.flush();
            Minecraft.getInstance().execute(() -> {
                if (gen == this.generation) {
                    this.socket = mine;
                    this.out = o;
                } else {
                    try {
                        mine.close();
                    } catch (IOException ignored) {
                    }
                }
            });

            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("PING")) {
                    o.write(("PONG" + line.substring(4) + "\r\n").getBytes(StandardCharsets.UTF_8));
                    o.flush();
                } else {
                    String l = line;
                    Minecraft.getInstance().execute(() -> {
                        if (gen == this.generation) {
                            this.onLine(l, nick.isEmpty());
                        }
                    });
                }
            }
        } catch (IOException ignored) {
        } finally {
            Minecraft.getInstance().execute(() -> {
                if (gen == this.generation && this.state != Twitch.State.OFF) {
                    boolean wasUp = this.state == Twitch.State.CONNECTED;
                    this.socket = null;
                    this.out = null;
                    this.state = Twitch.State.CONNECTING;
                    this.reconnectAt = System.currentTimeMillis() + (wasUp ? 3000 : 15000);
                    this.note(wasUp ? "Twitch chat dropped - reconnecting..." : "Couldn't reach Twitch chat - trying again soon");
                }
            });
        }
    }

    void tick() {
        if (this.reconnectAt != 0L && System.currentTimeMillis() >= this.reconnectAt && this.state == Twitch.State.CONNECTING) {
            this.reconnectAt = 0L;
            this.open();
        }
    }

    public void onLine(String line, boolean anonymous) {
        Map<String, String> tags = new HashMap<>();
        String rest = line;
        if (rest.startsWith("@")) {
            int sp = rest.indexOf(' ');
            if (sp < 0) {
                return;
            }

            for (String kv : rest.substring(1, sp).split(";")) {
                int eq = kv.indexOf('=');
                if (eq > 0) {
                    tags.put(kv.substring(0, eq), Twitch.unescape(kv.substring(eq + 1)));
                }
            }

            rest = rest.substring(sp + 1);
        }

        String prefix = "";
        if (rest.startsWith(":")) {
            int sp = rest.indexOf(' ');
            if (sp < 0) {
                return;
            }

            prefix = rest.substring(1, sp);
            rest = rest.substring(sp + 1);
        }

        int colon = rest.indexOf(" :");
        String trailing = colon < 0 ? "" : rest.substring(colon + 2);
        String[] params = (colon < 0 ? rest : rest.substring(0, colon)).split(" ");
        String command = params[0];
        switch (command) {
            case "PRIVMSG":
                String name = tags.getOrDefault("display-name", "");
                if (name.isEmpty()) {
                    name = prefix.contains("!") ? prefix.substring(0, prefix.indexOf('!')) : prefix;
                }

                String text = trailing;
                boolean action = text.startsWith("\u0001ACTION ") && text.endsWith("\u0001");
                if (action) {
                    text = text.substring(8, text.length() - 1);
                }

                this.add(
                    new StreamChat.Line(
                        StreamChat.Source.TWITCH, name, Twitch.color(tags.get("color"), name), text, System.currentTimeMillis(), StreamChat.Kind.MESSAGE
                    )
                );
                break;
            case "USERNOTICE":
                String msg = tags.getOrDefault("system-msg", "");
                if (!msg.isEmpty()) {
                    this.add(
                        new StreamChat.Line(
                            StreamChat.Source.TWITCH,
                            "",
                            0,
                            msg + (trailing.isEmpty() ? "" : ", " + trailing),
                            System.currentTimeMillis(),
                            StreamChat.Kind.EVENT
                        )
                    );
                }
                break;
            case "USERSTATE":
            case "GLOBALUSERSTATE":
                Twitch.myColor = Twitch.color(tags.get("color"), Twitch.login());
                break;
            case "ROOMSTATE":
                if (this.state != Twitch.State.CONNECTED) {
                    this.state = Twitch.State.CONNECTED;
                    this.note("Connected to Twitch chat #" + this.channel + (anonymous ? " (read only - sign in to Twitch to send)" : " as " + Twitch.login()));
                }
                break;
            case "NOTICE":
                if (trailing.toLowerCase(Locale.ROOT).contains("login") && trailing.toLowerCase(Locale.ROOT).contains("fail")) {
                    Accounts.set("twitch.token", "");
                    Twitch.error = "Twitch didn't accept your sign-in - sign in again";
                }

                this.note("Twitch: " + trailing);
                break;
            case "RECONNECT":
                this.note("Twitch asked to reconnect...");
                this.connect(this.channel);
        }
    }

    public String send(String text) {
        if (this.state != Twitch.State.CONNECTED || this.out == null) {
            return "Twitch chat isn't connected";
        }

        if (!Twitch.signedIn()) {
            return "Sign in to Twitch to send";
        }

        OutputStream o = this.out;
        String clean = text.replace('\r', ' ').replace('\n', ' ');

        try {
            o.write(("PRIVMSG #" + this.channel + " :" + clean + "\r\n").getBytes(StandardCharsets.UTF_8));
            o.flush();
        } catch (IOException e) {
            return "Couldn't send to Twitch";
        }

        this.add(new StreamChat.Line(StreamChat.Source.TWITCH, Twitch.login(), Twitch.myColor, clean, System.currentTimeMillis(), StreamChat.Kind.MINE));
        return null;
    }
}
