package dev.thephonemod.media;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.ui.Gfx;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public final class WebView {
    private static final int W = 640;
    private static final int H = 360;
    private static int pageW = 640;
    private static int pageH = 360;
    private static int openedW = 640;
    private static int openedH = 360;
    private static Backend backend;
    private static boolean looked;
    private static String current;
    private static boolean opened;
    private static final String DEFAULT_UNAVAILABLE = "Tap to watch in your browser (the phone's video player doesn't run on this computer)";
    private static String unavailable = "Tap to watch in your browser (the phone's video player doesn't run on this computer)";
    private static float volume = -1.0F;
    private static boolean paused;
    static final String REFERRER = "https://thephonemod.mod";
    private static volatile Progress progress;
    private static long playAt;
    private static long askedAt;
    private static boolean modesApplied;
    private static final Watch watch = new Watch();
    private static boolean sharp;
    private static boolean userPaused;

    // Restarts videos that YouTube dropped or that froze
    private static final class Watch {
        double lastPos;
        double resumeAt;
        double length;
        int startAt;
        int state;
        int tries;
        long openedAt;
        long movedAt;
        long droppedAt;
        long recoveredAt;
        long windowAt;
        long nudgedAt;
        boolean everPlayed;
        boolean gaveUp;
        boolean error;

        void fresh() {
            this.resumeAt = 0.0;
            this.length = 0.0;
            this.tries = 0;
            this.recoveredAt = 0L;
            this.startAt = 0;
            this.gaveUp = false;
            this.opened();
        }

        void opened() {
            this.lastPos = -1.0;
            this.state = -9;
            this.openedAt = this.movedAt = System.currentTimeMillis();
            this.droppedAt = 0L;
            this.everPlayed = false;
            this.error = false;
        }

        void report(double pos, double duration, boolean stopped, int state, boolean stream, boolean error) {
            long now = System.currentTimeMillis();
            this.state = state;
            this.error = error;
            if (duration > 0.0) {
                this.length = duration;
            }

            if (pos >= 0.0 && Math.abs(pos - this.lastPos) > 0.05) {
                this.lastPos = pos;
                this.movedAt = now;
                if (pos > 1.0) {
                    this.resumeAt = pos;
                }
            }

            if (state == 1 && pos > 0.5) {
                if (!this.everPlayed) {
                    // A page that starts by itself can come up muted, and then turns subtitles on
                    script("(function(){" + PLAYER + "try{if(p){p.unMute();p.unloadModule('captions');}}catch(e){}})();");
                    applyVolume();
                }

                this.everPlayed = true;
            }

            if (stopped && !userPaused && !error && !this.everPlayed && now - this.openedAt < 12000L && now - this.nudgedAt > 1500L) {
                this.nudgedAt = now;
                script("(function(){" + PLAYER + "if(p&&p.playVideo){p.unMute();p.playVideo();}else if(v)v.play();})();");
            }

            if (userPaused || error || this.gaveUp || state == 0 || state == 2) {
                this.movedAt = now;
                this.droppedAt = 0L;
                return;
            }

            boolean dropped = this.everPlayed && (state == -1 || state == 5 || !stream) && now - this.openedAt > 3000L
                || this.startAt > 0 && !this.everPlayed && now - this.openedAt > 12000L;
            this.droppedAt = !dropped ? 0L : this.droppedAt == 0L ? now : this.droppedAt;
            boolean gone = dropped && now - this.droppedAt >= 3000L;
            boolean stalled = this.everPlayed && now - this.movedAt > 15000L && now - this.openedAt > 15000L;
            if ((gone || stalled) && now - this.recoveredAt >= 8000L) {
                if (now - this.windowAt > 300000L) {
                    this.windowAt = now;
                    this.tries = 0;
                }

                if (++this.tries > 5) {
                    this.gaveUp = true;
                } else {
                    this.recoveredAt = now;
                    this.again();
                }
            }
        }

        void again() {
            this.startAt = this.length > 0.0 ? (int)Math.max(0.0, this.resumeAt - 1.0) : 0;
            this.opened();
            userPaused = paused = false;
            opened = false;
        }
    }

    public static String tube(String id) {
        return "yt:" + id;
    }

    private static boolean watched(String id) {
        return id != null && (id.startsWith("yt:") || id.startsWith("short:"));
    }

    public static boolean playerError() {
        return watch.error;
    }

    public static boolean gaveUp() {
        return watch.gaveUp;
    }

    public static boolean reconnecting() {
        return current != null && System.currentTimeMillis() - watch.recoveredAt < 4000L;
    }

    public static void sharp(boolean on) {
        if (on != sharp) {
            sharp = on;
            if (opened && backend != null) {
                try {
                    sizeFor(current);
                    fit();
                } catch (Throwable t) {
                    broken(t);
                }
            }
        }
    }

    private static void fit() {
        if (pageW != openedW || pageH != openedH) {
            backend.resize(pageW, pageH);
        }

        openedW = pageW;
        openedH = pageH;
    }

    public static int repeat;
    public static boolean shuffle;
    private static final String PLAYER = "var p=document.getElementById('movie_player');var v=document.querySelector('video')||document.querySelector('audio');";

    private WebView() {
    }

    public static boolean portrait(String id) {
        return id != null && id.startsWith("short:");
    }

    private static void sizeFor(String id) {
        int k = sharp && !portrait(id) ? 2 : 1;
        pageW = (portrait(id) ? 360 : 640) * k;
        pageH = (portrait(id) ? 640 : 360) * k;
    }

    private static Backend backend() {
        if (!looked) {
            looked = true;

            try {
                backend = Compat.webBackend();
            } catch (Throwable t) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't use MCEF for videos", t);
                backend = null;
            }

            if (backend == null) {
                try {
                    backend = Chromium.backend();
                } catch (Throwable t) {
                    ThePhoneMod.LOG.warn("The Phone Mod: no built-in video player", t);
                }
            }
        }

        return backend;
    }

    public static void reset() {
        stop();
        looked = false;
        backend = null;
        unavailable = "Tap to watch in your browser (the phone's video player doesn't run on this computer)";
    }

    public static boolean available() {
        return backend() != null;
    }

    public static boolean canPlay(String videoId) {
        return !available() ? false : !videoId.startsWith("twitch:") || backend.playsH264();
    }

    public static String unavailableReason(String videoId) {
        if (!available()) {
            return unavailable;
        } else {
            return canPlay(videoId) ? "" : "Tap to watch on twitch.tv (the phone's player can't play Twitch)";
        }
    }

    public static String unavailableReason() {
        return unavailable;
    }

    public static void setUnavailableReason(String why) {
        unavailable = why;
    }

    private static float vol() {
        if (volume < 0.0F) {
            volume = Math.max(0.0F, Math.min(1.0F, Config.mediaVolume));
        }

        return volume;
    }

    public static String current() {
        return current;
    }

    public static boolean togglePause() {
        if (current != null && backend != null && opened) {
            if (watched(current) && (watch.gaveUp || watch.everPlayed && watch.state == -1)) {
                watch.gaveUp = false;
                watch.tries = 0;
                watch.again();
                return false;
            }

            paused = !paused;
            userPaused = paused;
            script("document.querySelectorAll('video').forEach(v => { if (" + paused + ") v.pause(); else v.play(); });");
            return paused;
        } else {
            return false;
        }
    }

    public static float changeVolume(float by) {
        volume = Math.max(0.0F, Math.min(1.0F, Math.round((vol() + by) * 10.0F) / 10.0F));
        if (Config.mediaVolume != volume) {
            Config.mediaVolume = volume;
            Config.save();
        }

        applyVolume();
        return volume;
    }

    private static void applyVolume() {
        if (current != null && backend != null && opened) {
            script("document.querySelectorAll('video,audio').forEach(v => { v.muted = false; v.volume = " + vol() + "; });");
        }
    }

    private static void script(String js) {
        try {
            backend.script(js);
        } catch (Throwable t) {
            broken(t);
        }
    }

    public static boolean playing(String videoId) {
        return videoId.equals(current);
    }

    public static void play(String videoId) {
        if (backend() != null) {
            if (!videoId.equals(current) || System.currentTimeMillis() - playAt >= 600L) {
                playAt = System.currentTimeMillis();
                if (backend != null && opened) {
                    script("document.querySelectorAll('video,audio').forEach(v => { try { v.pause(); v.muted = true; } catch (e) {} });");
                    opened = false;
                } else {
                    stop();
                }

                progress = null;
                modesApplied = false;
                current = videoId;
                paused = false;
                userPaused = false;
                watch.fresh();
            }
        }
    }

    public static void stop() {
        if (backend != null && opened) {
            try {
                backend.close();
            } catch (Throwable t) {
                broken(t);
            }
        }

        opened = false;
        current = null;
    }

    private static void broken(Throwable t) {
        ThePhoneMod.LOG.warn("The Phone Mod: the video player failed; videos will open in your browser", t);
        backend = null;
        opened = false;
        current = null;
    }

    static String pageFor(String videoId) {
        if (videoId.startsWith("music:")) {
            String list = videoId.substring(6);
            String first = list.split(",")[0];
            return "https://www.youtube.com/embed/"
                + first
                + "?autoplay=1&playsinline=1&rel=0&playlist="
                + list
                + (list.contains(",") ? "" : "&loop=1")
                + "&origin=https://thephonemod.mod";
        } else if (videoId.startsWith("sc:")) {
            return "https://w.soundcloud.com/player/?url="
                + URLEncoder.encode(videoId.substring(3), StandardCharsets.UTF_8)
                + "&auto_play=true&visual=true&show_comments=false";
        } else if (videoId.startsWith("testpage:") && System.getProperty("thephonemod.selftest") != null) {
            return videoId.substring(9);
        } else if (videoId.startsWith("twitch:")) {
            return "https://player.twitch.tv/?channel=" + videoId.substring(7) + "&parent=thephonemod.mod&autoplay=true&muted=false";
        } else if (videoId.startsWith("short:")) {
            String id = videoId.substring(6);
            return "https://www.youtube.com/embed/" + id + "?autoplay=1&playsinline=1&rel=0&controls=0&loop=1&playlist=" + id + "&origin=https://thephonemod.mod" + from();
        } else if (videoId.startsWith("yt:")) {
            return "https://www.youtube.com/embed/"
                + videoId.substring(3)
                + "?autoplay=1&playsinline=1&rel=0&controls=0&enablejsapi=1&origin=https://thephonemod.mod"
                + from();
        } else {
            return "https://www.youtube.com/embed/" + videoId + "?autoplay=1&playsinline=1&rel=0&origin=https://thephonemod.mod";
        }
    }

    private static String from() {
        return watch.startAt > 0 ? "&start=" + watch.startAt : "";
    }

    public static String debugTitle() {
        return backend == null ? null : backend.title();
    }

    public static String debugPage() {
        return current == null ? null : pageFor(current);
    }

    public static void draw(Gfx g, int x, int y, int w, int h) {
        Backend b = backend();
        g.fill(x, y, x + w, y + h, 0xFF000000);
        if (b != null && current != null) {
            Object tex;
            try {
                String status = b.status();
                if (status != null) {
                    ThePhoneMod.ui().notice(g, status, x, y, w, h);
                    return;
                }

                if (!opened) {
                    opened = true;
                    sizeFor(current);
                    b.open(pageFor(current), "https://thephonemod.mod/", pageW, pageH);
                    fit();
                }

                tex = b.texture();
            } catch (Throwable t) {
                broken(t);
                return;
            }

            if (tex == null) {
                ThePhoneMod.ui().notice(g, "Loading...", x, y, w, h);
            } else {
                g.image(tex, x, y, w, h, 0, 0, pageW, pageH, pageW, pageH);
            }
        }
    }

    public static Progress progress() {
        Progress p = progress;
        return p != null && current != null && System.currentTimeMillis() - p.at() <= 3000L ? p : null;
    }

    public static boolean paused() {
        Progress p = progress();
        return p != null ? p.paused() : paused;
    }

    private static void askProgress() {
        if (System.currentTimeMillis() - askedAt >= 500L) {
            askedAt = System.currentTimeMillis();
            script(
                "(function(){var p=document.getElementById('movie_player');var v=document.querySelector('video')||document.querySelector('audio');var id='',ti='',au='';try{if(p&&p.getVideoData){var d=p.getVideoData();id=d.video_id||'';ti=d.title||'';au=d.author||'';}}catch(e){}var er=document.querySelector('.ytp-error,.ytp-error-content-wrap-reason');console.log('thephonemod:'+(v?v.currentTime:-1)+'|'+(v&&isFinite(v.duration)?v.duration:0)+'|'+(v&&v.paused?1:0)+'|'+id+'|'+(p&&p.getPlayerState?p.getPlayerState():-9)+'|'+(v&&(v.currentSrc||v.src)?1:0)+'|'+(er&&er.offsetParent!==null?1:0)+'|'+au.replace(/\\|/g,'/')+'|'+ti);})();"
            );

            String r;
            try {
                r = backend.report();
            } catch (Throwable t) {
                return;
            }

            if (r != null) {
                String[] f = r.split("\\|", 9);
                if (f.length >= 4) {
                    try {
                        double t = Double.parseDouble(f[0]);
                        if (f.length > 6 && watched(current) && !f[3].isEmpty() && current.endsWith(f[3])) {
                            watch.report(t, Double.parseDouble(f[1]), f[2].equals("1"), Integer.parseInt(f[4]), f[5].equals("1"), f[6].equals("1"));
                        } else if (f.length > 6 && watched(current) && f[6].equals("1") && System.currentTimeMillis() - watch.openedAt > 2500L) {
                            watch.error = true;
                        }

                        if (t < 0.0) {
                            return;
                        }

                        Progress before = progress;
                        progress = new Progress(
                            t,
                            Double.parseDouble(f[1]),
                            f[2].equals("1"),
                            f[3],
                            System.currentTimeMillis(),
                            f.length > 8 ? Proto.clean(f[8]) : "",
                            f.length > 7 ? Proto.clean(f[7]) : ""
                        );
                        if (before == null || !before.videoId().equals(f[3])) {
                            applyVolume();
                        }

                        paused = progress.paused();
                    } catch (NumberFormatException ignored) {
                        return;
                    }

                    if (!modesApplied && !f[3].isEmpty()) {
                        modesApplied = true;
                        applyModes(true);
                    }
                }
            }
        }
    }

    private static void applyModes(boolean reshuffle) {
        script(
            "(function(){var p=document.getElementById('movie_player');var v=document.querySelector('video')||document.querySelector('audio');try{"
                + (reshuffle ? "if(p&&p.setShuffle)p.setShuffle(" + shuffle + ");" : "")
                + "if(p&&p.setLoop)p.setLoop("
                + (repeat == 1)
                + ");}catch(e){}if(v)v.loop="
                + (repeat == 2)
                + ";})();"
        );
    }

    public static void setShuffle(boolean on) {
        shuffle = on;
        if (opened && backend != null) {
            applyModes(true);
        }
    }

    public static void setRepeat(int mode) {
        repeat = mode;
        if (opened && backend != null) {
            applyModes(false);
        }
    }

    public static void seek(double seconds) {
        if (current != null && backend != null && opened) {
            double t = Math.max(0.0, seconds);
            script(
                "(function(){var p=document.getElementById('movie_player');var v=document.querySelector('video')||document.querySelector('audio');if(p&&p.seekTo)p.seekTo("
                    + t
                    + ",true);else if(v)v.currentTime="
                    + t
                    + ";})();"
            );
            Progress p = progress;
            if (p != null) {
                progress = new Progress(t, p.duration(), p.paused(), p.videoId(), System.currentTimeMillis(), p.title(), p.author());
            }
        }
    }

    public static boolean step(int by) {
        if (current != null && backend != null && opened && current.startsWith("music:")) {
            script(
                "(function(){var p=document.getElementById('movie_player');var v=document.querySelector('video')||document.querySelector('audio');try{if(p)"
                    + (by > 0 ? "p.nextVideo()" : "p.previousVideo()")
                    + ";}catch(e){}})();"
            );
            return true;
        } else {
            return false;
        }
    }

    public static float setVolume(float v) {
        return changeVolume(v - vol());
    }

    public static float volume() {
        return vol();
    }

    public static void tick() {
        dev.thephonemod.web.Safari.tick();
        if (current != null && opened && backend != null) {
            askProgress();
        }

        if (current != null && !opened && backend != null && (current.startsWith("music:") || current.startsWith("sc:"))) {
            try {
                if (backend.status() == null) {
                    opened = true;
                    sizeFor(current);
                    backend.open(pageFor(current), "https://thephonemod.mod/", pageW, pageH);
                    if (pageW != openedW || pageH != openedH) {
                        backend.resize(pageW, pageH);
                    }

                    openedW = pageW;
                    openedH = pageH;
                }
            } catch (Throwable t) {
                broken(t);
            }
        }
    }

    public static boolean debugHasPicture() {
        try {
            return backend != null && opened && backend.texture() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String debugStatus() {
        if (backend == null) {
            return "no MCEF (or it failed)";
        }

        String s;
        try {
            s = backend.status();
        } catch (Throwable t) {
            return "failed: " + t;
        }

        return s == null ? (opened ? "open, no picture yet" : "ready") : s;
    }

    public static void click(int x, int y, int w, int h, double mx, double my) {
        if (backend != null && opened) {
            int px = (int)Math.round((mx - x) / w * pageW);
            int py = (int)Math.round((my - y) / h * pageH);
            if (px >= 0 && py >= 0 && px < pageW && py < pageH) {
                try {
                    backend.click(px, py);
                } catch (Throwable t) {
                    broken(t);
                }
            }
        }
    }

    public interface Backend {
        String status();

        void open(String url, String referrer, int width, int height);

        void close();

        Object texture();

        void click(int x, int y);

        default void script(String js) {
        }

        default String report() {
            return null;
        }

        default String title() {
            return null;
        }

        default boolean playsH264() {
            return true;
        }

        default void back() {
            this.script("history.back()");
        }

        default void forward() {
            this.script("history.forward()");
        }

        default void reload() {
            this.script("location.reload()");
        }

        default void stopLoading() {
            this.script("window.stop()");
        }

        default boolean canGoBack() {
            return false;
        }

        default boolean canGoForward() {
            return false;
        }

        default boolean loading() {
            return false;
        }

        default String url() {
            return null;
        }

        default String loadError() {
            return null;
        }

        default void resize(int width, int height) {
        }

        default void hidden(boolean hidden) {
        }

        default void preload(String js) {
        }

        default void zoom(double level) {
            this.script("document.documentElement.style.zoom=" + Math.pow(1.2, level) + ";");
        }

        default void press(int x, int y) {
            this.click(x, y);
        }

        default void drag(int x, int y) {
        }

        default void release(int x, int y) {
        }
    }

    public record Progress(double time, double duration, boolean paused, String videoId, long at, String title, String author) {
        public Progress(double time, double duration, boolean paused, String videoId, long at) {
            this(time, duration, paused, videoId, at, "", "");
        }
    }
}
