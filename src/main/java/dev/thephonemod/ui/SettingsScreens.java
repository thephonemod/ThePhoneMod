package dev.thephonemod.ui;

import com.google.gson.JsonArray;
import dev.thephonemod.Backup;
import dev.thephonemod.Config;
import dev.thephonemod.HandPhone;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.Transfer;
import dev.thephonemod.Updater;
import dev.thephonemod.call.AudioIO;
import dev.thephonemod.call.Ringtones;
import dev.thephonemod.compat.Compat;
import dev.thephonemod.compat.PhoneFonts;
import dev.thephonemod.compat.PhoneSounds;
import dev.thephonemod.media.Capture;
import dev.thephonemod.media.Chromium;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.RenderQuirks;
import dev.thephonemod.media.WebView;
import dev.thephonemod.music.Spotify;
import dev.thephonemod.net.Directory;
import dev.thephonemod.net.Google;
import dev.thephonemod.net.Presence;
import dev.thephonemod.net.RelayClient;
import dev.thephonemod.net.Web;
import dev.thephonemod.proto.Proto;
import dev.thephonemod.stream.Twitch;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.HumanoidArm;

abstract class SettingsScreens extends ShareScreens {
    private static final Images.LiveTexture LOGO = new Images.LiveTexture("thephonemod/logo", false, true);
    private static boolean logoLoaded;
    UUID ringtonesFor;
    private boolean manualDownloads;
    static final String LARZA_URL = "https://www.youtube.com/@LarzaMc";
    static final String DISCORD_URL = "https://discord.gg/4RVE5VGxd9";
    boolean sliderDrag;
    private double dragMouseX;
    private float dragStart;
    String dragging = "";

    void saveRelay() {
        String r = this.relayField.get().trim();
        if (!r.isEmpty()) {
            Config.relay = r;
            Config.relayKeys.keySet().removeIf(k -> k.equals(relayKey(r)));
            Config.save();
            ThePhoneMod.relay.reconnect();
            this.focused = null;
            this.toast("Connecting to " + r);
        }
    }

    private static String relayKey(String addr) {
        String host = addr;
        int port = 25590;
        int colon = addr.lastIndexOf(':');
        if (colon > 0 && addr.indexOf(':') == colon) {
            host = addr.substring(0, colon);

            try {
                port = Integer.parseInt(addr.substring(colon + 1).trim());
            } catch (NumberFormatException ignored) {
            }
        }

        return Config.relayKeyName(host, port);
    }

    void drawSettings(Gfx g) {
        if (this.micPicker) {
            this.drawMicPicker(g);
        } else {
            int top = this.header(g, this.settingsPage == null ? "Settings" : this.settingsPage.title, true);
            int bottom = this.sy + this.sh - 10;
            g.scissor(this.sx, top, this.sx + this.sw, bottom);
            int firstHit = this.hits.size();
            int y = top + 6 - this.scroll;
            if (this.settingsPage == null) {
                y = this.drawSettingsMain(g, y);
            } else {
                switch (this.settingsPage) {
                    case ACCOUNT:
                        y = this.drawAccountSettings(g, y);
                        break;
                    case ACCOUNTS:
                        y = this.drawConnectedAccounts(g, y);
                        break;
                    case LOCK:
                        y = this.drawLockSettings(g, y);
                        break;
                    case SOUNDS:
                        y = this.drawSoundSettings(g, y);
                        break;
                    case PRIVACY:
                        y = this.drawPrivacySettings(g, y);
                        break;
                    case HAND:
                        y = this.drawHandSettings(g, y);
                        break;
                    case CALLS:
                        y = this.drawCallSettings(g, y);
                        break;
                    case HOME:
                        y = this.drawHomeSettings(g, y);
                        break;
                    case ONLINE:
                        y = this.drawOnlineSettings(g, y);
                        break;
                    case FILTER:
                        y = this.drawFilterSettings(g, y);
                        break;
                    case MOVE:
                        y = this.drawMove(g, y);
                        break;
                    case UPDATES:
                        y = this.drawUpdates(g, y);
                }
            }

            g.endScissor();
            int contentHeight = y + this.scroll - top + 4;
            this.scroll = Math.min(this.scroll, Math.max(0, contentHeight - (bottom - top)));
            this.clipHits(firstHit, top, bottom);
        }
    }

    void drawWelcome(Gfx g) {
        if (!logoLoaded) {
            logoLoaded = true;

            try (InputStream in = SettingsScreens.class.getResourceAsStream("/assets/thephonemod/textures/gui/logo.png")) {
                if (in != null) {
                    LOGO.set(ImageIO.read(in));
                }
            } catch (Exception e) {
                ThePhoneMod.LOG.warn("The Phone Mod: couldn't load the logo", e);
            }
        }

        g.fill(this.sx, this.sy, this.sx + this.sw, this.sy + this.sh, 0xFF0E0E14);
        int cx = this.sx + this.sw / 2;
        int cy = this.sy + this.sh / 3;

        for (int r = 46; r > 0; r -= 6) {
            circle(g, cx, cy, r, (70 - r) * 2 << 24 | 3811980);
        }

        float t = Math.min(1.0F, (float)(System.currentTimeMillis() - this.welcomeAt) / 600.0F);
        float ease = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
        int size = Math.round(70.0F * (0.6F + 0.4F * ease));
        int bob = Math.round((float)Math.sin(System.currentTimeMillis() / 500.0) * 2.0F * ease);
        if (LOGO.prepare()) {
            g.image(LOGO.id, cx - size / 2, cy - size / 2 + bob, size, size, 0, 0, LOGO.width, LOGO.height, LOGO.width, LOGO.height);
        }

        int y = cy + 42;
        this.centeredScaled(g, "§lThe Phone Mod", cx, y, Math.min(1.4F, (this.sw - 12.0F) / this.font().width("§lThe Phone Mod")), -1);
        y += 16;
        this.centeredScaled(g, "Your phone in Minecraft", cx, y, 0.7F, 0xFF9A9AA4);
        y += 16;
        String[] lines = new String[]{"Text and call your friends", "FaceTime, YouTube and music", "Games, photos and more"};

        for (String l : lines) {
            this.centeredScaled(g, l, cx, y, 0.65F, 0xFFCFCFD6);
            y += 9;
        }

        this.button(g, this.sx + 14, this.sy + this.sh - 34, this.sw - 28, 16, "Get started", 0xFF2F7CF6, -1, () -> {
            Config.welcomeSeen = true;
            Config.save();
            this.app = PhoneUiBase.App.HOME;
            this.back.clear();
            this.scroll = 0;
        });
    }

    public void debugWelcome() {
        this.app = PhoneUiBase.App.WELCOME;
        this.welcomeAt = System.currentTimeMillis();
    }

    private int drawSettingsMain(Gfx g, int y) {
        RelayClient r = ThePhoneMod.relay;
        roundRect(g, this.sx + 5, y, this.sw - 10, 30, 7, 0xFF1C1C22);
        this.avatar(g, Compat.myId(), r.myName, this.sx + 19, y + 15, 9);
        this.fitText(
            g, r.myName.isEmpty() ? "Not signed in" : (Config.streamerMode ? "Hidden (streamer mode)" : "@" + r.myName), this.sx + 33, y + 6, this.sw - 44, -1
        );
        int stColor = r.status == RelayClient.Status.ONLINE ? 0xFF34C759 : (r.status == RelayClient.Status.CONNECTING ? 0xFFFFD60A : 0xFFFF3B30);
        circle(g, this.sx + 36, y + 20, 2, stColor);
        g.textScaled(
            this.ellipsize(
                r.status == RelayClient.Status.ONLINE
                    ? "Connected"
                    : (r.reconnecting ? r.reconnectingText() : (r.status == RelayClient.Status.CONNECTING ? "Connecting..." : "Offline")),
                (int)((this.sw - 52) / 0.7F)
            ),
            this.sx + 41,
            y + 18,
            0.7F,
            0xFF9A9AA4
        );
        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 30, () -> this.openSettingsPage(SettingsPage.ACCOUNT));
        y += 34;
        y = this.adminRow(g, y);
        int pr = Presence.current();
        roundRect(g, this.sx + 5, y, this.sw - 10, 16, 5, 0xFF1C1C22);
        String label = Presence.label(pr) + (pr != Config.presence ? " (away)" : "");
        float ls = Math.min(0.85F, (float)(this.sw - 60) / Math.max(1, this.font().width(label)));
        int lw = Math.round(this.font().width(label) * ls);
        this.fitText(g, "Status", this.sx + 10, y + 4, this.sw - 34 - lw, -1);
        circle(g, this.sx + this.sw - 15 - lw, y + 8, 3, Presence.color(pr));
        g.textScaled(label, this.sx + this.sw - 10 - lw, y + 8 - 4.0F * ls, ls, Presence.color(pr));
        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 16, () -> {
            Config.presence = Presence.next(Config.presence);
            Presence.active();
            Config.save();

            this.toast(switch (Config.presence) {
                case 1 -> "Showing as Idle";
                case 2 -> "Do not disturb: no ringtone, sounds or pop-ups";
                case 3 -> "Showing as Offline to everyone";
                default -> "Online (Idle by itself after 5 minutes away)";
            });
        });
        y += 22;

        for (SettingsPage page : SettingsPage.values()) {
            if (page != SettingsPage.ACCOUNT) {
                roundRect(g, this.sx + 5, y, this.sw - 10, 18, 5, 0xFF1C1C22);
                roundRect(g, this.sx + 8, y + 3, 12, 12, 3, page.color);
                Icons.centered(g, page.icon, this.sx + 14, y + 9, 8.0F, -1);
                this.fitText(g, page.title, this.sx + 25, y + 5, this.sw - 44, -1);
                g.text("›", this.sx + this.sw - 13, y + 5, 0xFF9A9AA4);
                this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 18, () -> this.openSettingsPage(page));
                y += 21;
            }
        }

        return y;
    }

    private void openSettingsPage(SettingsPage page) {
        this.settingsPage = page;
        this.settingsDirect = false;
        if (page == SettingsPage.MOVE) {
            Transfer.look();
        }

        if (page == SettingsPage.ONLINE) {
            ThePhoneMod.askOnlineCount();
        }

        this.scroll = 0;
        this.focused = null;
    }

    private int section(Gfx g, int y, String title) {
        g.textScaled(title, this.sx + 7, y + 2, 0.65F, 0xFF9A9AA4);
        return y + 10;
    }

    private int drawAccountSettings(Gfx g, int y) {
        RelayClient r = ThePhoneMod.relay;
        g.textScaled("SIGNED IN AS", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
        g.text(r.myName.isEmpty() ? "-" : (Config.streamerMode ? "Hidden" : "@" + r.myName), this.sx + 6, y + 8, -1);
        y += 22;
        y = this.toggle(g, y, "Profile & wallpaper", "Edit", () -> this.go(PhoneUiBase.App.PROFILE));
        y = this.toggle(g, y, "Public profile", "View", this::openMyChannel);
        y += 4;
        g.textScaled("RELAY (host:port)", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
        this.field(g, this.relayField, this.sx + 5, y + 8, this.sw - 10, 14, "relay address");
        this.button(g, this.sx + 5, y + 25, this.sw - 10, 14, "Save & reconnect", 0xFF2F7CF6, -1, this::saveRelay);
        int stColor = r.status == RelayClient.Status.ONLINE ? 0xFF34C759 : (r.status == RelayClient.Status.CONNECTING ? 0xFFFFD60A : 0xFFFF3B30);
        List<String> st = this.wrapMax(r.statusText, (int)((this.sw - 12) / 0.75F), 5);
        y += 43;

        for (String l : st) {
            g.textScaled(l, this.sx + 6, y, 0.75F, stColor);
            y += 7;
        }

        if (!r.pendingFingerprint.isEmpty() && r.status != RelayClient.Status.ONLINE) {
            roundRect(g, this.sx + 5, y, this.sw - 10, 50, 5, 0xFF3A3020);
            g.textScaled("New relay. Its key is:", this.sx + 9, y + 3, 0.65F, 0xFFFFD54F);
            g.textScaled("§l" + Proto.Secure.shortFingerprint(r.pendingFingerprint), this.sx + 9, y + 10, 0.75F, -1);
            List<String> why = this.wrapMax("Only trust it if this matches the key the relay's owner gave you.", (int)((this.sw - 18) / 0.55F), 2);

            for (int i = 0; i < why.size(); i++) {
                g.textScaled(why.get(i), this.sx + 9, y + 19 + i * 6, 0.55F, 0xFF9A9AA4);
            }

            int bw = (this.sw - 20) / 2;
            this.button(g, this.sx + 8, y + 33, bw, 13, "Trust it", 0xFF2F7CF6, -1, r::trustPending);
            this.button(g, this.sx + 12 + bw, y + 33, bw, 13, "Cancel", 0xFF3A3A42, -1, () -> {
                r.pendingFingerprint = "";
                r.pendingKeyName = "";
            });
            y += 54;
        }

        if (!r.relayFingerprint.isEmpty()) {
            g.textScaled("Encrypted. Relay key:", this.sx + 6, y, 0.65F, 0xFF9A9AA4);
            g.textScaled(Proto.Secure.shortFingerprint(r.relayFingerprint), this.sx + 6, y + 6, 0.65F, 0xFF9A9AA4);
            y += 13;
        }

        return y;
    }

    private int drawConnectedAccounts(Gfx g, int y) {
        int x = this.sx + 6;
        int w = this.sw - 12;
        y = this.accountSection(g, x, y, w, "GOOGLE", "BlockCast subscriptions and likes, and your YouTube live chat in Stream.");
        y = this.drawAccount(g, x, y, w, true) + 6;
        y = this.accountSection(g, x, y, w, "TWITCH", "Who's live and who you follow in BlockCast, and sending in Twitch chats.");
        y = this.drawAccount(g, x, y, w, false) + 6;
        y = this.accountSection(g, x, y, w, "SPOTIFY", "Control your Spotify app from Music. Pausing and skipping need Premium.");
        y = this.drawSpotifyAccount(g, x, y, w) + 4;

        for (String l : this.wrap("Nothing is posted for you. Signing out here signs the phone out everywhere it used that account.", (int)(w / 0.6F))) {
            g.textScaled(l, x, y, 0.6F, 0xFF5E5E68);
            y += 7;
        }

        return y;
    }

    private int accountSection(Gfx g, int x, int y, int w, String title, String what) {
        g.textScaled(title, x, y, 0.65F, 0xFF9A9AA4);
        y += 8;

        for (String l : this.wrap(what, (int)(w / 0.6F))) {
            g.textScaled(l, x, y, 0.6F, 0xFF5E5E68);
            y += 7;
        }

        return y + 2;
    }

    private int drawSpotifyAccount(Gfx g, int x, int y, int w) {
        int color = 0xFF1DB954;
        if (!Spotify.offered()) {
            for (String l : this.wrap(
                ThePhoneMod.relay.online()
                    ? "Spotify isn't set up on this relay yet. Whoever runs it can add a Spotify app id."
                    : "Sign-in needs the relay (no service).",
                (int)(w / 0.6F)
            )) {
                g.textScaled(l, x, y, 0.6F, 0xFF5E5E68);
                y += 7;
            }

            return y + 2;
        } else {
            if (Spotify.signedIn()) {
                roundRect(g, x, y, w, 16, 5, 0xFF1C1C22);
                g.textScaled("Connected to Spotify", x + 4, y + 6, 0.6F, 0xFFCFCFD6);
                this.button(g, x + w - 40, y + 2, 38, 12, "Sign out", 0xFF2C2C33, 0xFF9A9AA4, Spotify::signOut);
                return y + 19;
            }

            if (Spotify.waiting) {
                roundRect(g, x, y, w, 30, 6, 0xFF1C1C22);
                this.centeredScaled(g, "Finish signing in in your browser...", x + w / 2, y + 5, 0.6F, -1);
                this.button(g, x + 4, y + 15, w - 8, 12, "Cancel", 0xFF2C2C33, 0xFF9A9AA4, Spotify::cancelSignIn);
                y += 33;
            } else {
                this.button(g, x, y, w, 14, "Sign in with Spotify", color, -1, Spotify::signIn);
                y += 17;
            }

            if (!Spotify.error.isEmpty()) {
                for (String l : this.wrap(Spotify.error, (int)(w / 0.6F))) {
                    g.textScaled(l, x, y, 0.6F, 0xFFFF8A80);
                    y += 7;
                }
            }

            return y + 2;
        }
    }

    int accountLink(Gfx g, int x, int y, int w, String service) {
        boolean in = switch (service) {
            case "Google" -> Google.signedIn();
            case "Twitch" -> Twitch.signedIn();
            default -> Spotify.signedIn();
        };

        int color = switch (service) {
            case "Google" -> 0xFF4285F4;
            case "Twitch" -> 0xFF9146FF;
            default -> 0xFF1DB954;
        };
        if (in) {
            String who = switch (service) {
                case "Google" -> " as " + Google.accountName();
                case "Twitch" -> " as " + Twitch.login();
                default -> "";
            };
            roundRect(g, x, y, w, 16, 5, 0xFF1C1C22);
            g.textScaled(this.ellipsize("Signed in to " + service + who, (int)((w - 46) / 0.6F)), x + 4, y + 6, 0.6F, 0xFFCFCFD6);
            this.button(g, x + w - 40, y + 2, 38, 12, "Manage", 0xFF2C2C33, -1, this::openAccounts);
            return y + 19;
        } else {
            this.button(g, x, y, w, 14, "Connect " + service + " in Settings", color, -1, this::openAccounts);
            return y + 17;
        }
    }

    int drawAccount(Gfx g, int x, int y, int w, boolean google) {
        boolean offered = google ? Google.anySignInOffered() : !Google.twitchClientId.isEmpty();
        boolean signedIn = google ? Google.signedIn() : Twitch.signedIn();
        boolean waiting = google ? Google.state == Google.State.WAITING : Twitch.signingIn();
        String code = google ? Google.userCode : Twitch.userCode;
        String url = google ? Google.verifyUrl : Twitch.verifyUrl;
        String error = google ? Google.error : Twitch.error;
        String service = google ? "Google" : "Twitch";
        int color = google ? 0xFF4285F4 : 0xFF9146FF;
        List<String> notes = new ArrayList<>();
        if (signedIn) {
            roundRect(g, x, y, w, 16, 5, 0xFF1C1C22);
            String who = google ? Google.accountName() : Twitch.login();
            g.textScaled(this.ellipsize("Signed in to " + service + " as " + who, (int)((w - 46) / 0.6F)), x + 4, y + 6, 0.6F, 0xFFCFCFD6);
            this.button(g, x + w - 40, y + 2, 38, 12, "Sign out", 0xFF2C2C33, 0xFF9A9AA4, google ? Google::signOut : Twitch::signOut);
            y += 19;
            if (google && Google.browserSignInOffered() && !Google.signedInWithBrowser()) {
                if (Google.browserWaiting) {
                    return this.drawBrowserWaiting(g, x, y, w, color);
                }

                this.button(g, x, y, w, 12, "Sign in again for comments", 0xFF2C2C33, -1, Google::signInWithBrowser);
                y += 15;
                if (!error.isEmpty()) {
                    for (String l : this.wrap(error, (int)(w / 0.6F))) {
                        g.textScaled(l, x, y, 0.6F, 0xFFFF8A80);
                        y += 7;
                    }
                }
            }

            return y;
        } else {
            if (google && Google.browserWaiting) {
                return this.drawBrowserWaiting(g, x, y, w, color);
            }

            if (waiting) {
                int h = 46;
                roundRect(g, x, y, w, h, 6, 0xFF1C1C22);
                if (code.isEmpty()) {
                    this.centeredScaled(g, "Asking " + service + "...", x + w / 2, y + 18, 0.7F, 0xFF9A9AA4);
                } else {
                    this.centeredScaled(g, "On your phone or computer, go to", x + w / 2, y + 4, 0.6F, 0xFF9A9AA4);
                    this.centeredScaled(g, this.ellipsize(url.replaceFirst("^https?://(www\\.)?", ""), (int)((w - 8) / 0.65F)), x + w / 2, y + 11, 0.65F, -1);
                    this.centeredScaled(g, "§l" + code, x + w / 2, y + 20, 1.2F, color);
                    this.button(g, x + 4, y + h - 15, w / 2 - 6, 12, "Open link", color, -1, () -> Compat.openUrl(url));
                }

                this.button(g, x + w / 2 + 2, y + h - 15, w / 2 - 6, 12, "Cancel", 0xFF2C2C33, 0xFF9A9AA4, google ? Google::cancelSignIn : Twitch::cancelSignIn);
                return y + h + 3;
            } else {
                if (!offered) {
                    notes.add(
                        ThePhoneMod.relay.online() && Google.servicesKnown
                            ? service + " sign-in isn't set up on this relay."
                            : "Sign-in needs the relay (no service)."
                    );
                } else if (google && Google.browserSignInOffered()) {
                    this.button(g, x, y, w, 14, "Sign in with Google", color, -1, Google::signInWithBrowser);
                    y += 17;

                    for (String l : this.wrap("Opens your web browser. Come back here when it says you're signed in.", (int)(w / 0.55F))) {
                        g.textScaled(l, x, y, 0.55F, 0xFF5E5E68);
                        y += 7;
                    }

                    if (Google.signInOffered) {
                        String other = "Use a code instead";
                        int ow = (int)(this.font().width(other) * 0.6F);
                        g.textScaled(other, x, y + 1, 0.6F, 0xFF6EA8FF);
                        this.hit(x - 2, y - 2, x + ow + 2, y + 8, Google::signIn);
                        y += 10;
                    }
                } else {
                    this.button(g, x, y, w, 14, "Sign in with " + service, color, -1, google ? Google::signIn : Twitch::signIn);
                    y += 17;
                }

                if (!error.isEmpty()) {
                    notes.add(error);
                }

                for (String n : notes) {
                    for (String l : this.wrap(n, (int)(w / 0.6F))) {
                        g.textScaled(l, x, y, 0.6F, n.equals(error) ? 0xFFFF8A80 : 0xFF5E5E68);
                        y += 7;
                    }
                }

                return y + 2;
            }
        }
    }

    private int drawBrowserWaiting(Gfx g, int x, int y, int w, int color) {
        int h = 40;
        roundRect(g, x, y, w, h, 6, 0xFF1C1C22);
        this.centeredScaled(g, "Finish signing in in your", x + w / 2, y + 5, 0.65F, -1);
        this.centeredScaled(g, "web browser, then come back", x + w / 2, y + 13, 0.65F, -1);
        this.button(g, x + 4, y + h - 15, w / 2 - 6, 12, "Open again", color, -1, Google::openBrowserPageAgain);
        this.button(g, x + w / 2 + 2, y + h - 15, w / 2 - 6, 12, "Cancel", 0xFF2C2C33, 0xFF9A9AA4, Google::cancelBrowserSignIn);
        return y + h + 3;
    }

    private int drawSoundSettings(Gfx g, int y) {
        y = this.section(g, y, "PHONE SOUNDS");
        int vol = Config.num("sound.volume", PhoneSounds.DEFAULT_VOLUME);
        y = this.slider(
            g,
            y,
            "soundVolume",
            "Taps and alerts",
            vol == 0 ? "Off" : vol + "%",
            vol / 100.0F,
            false,
            v -> {
                int next = Math.round(v * 20.0F) * 5;
                if (next != Config.num("sound.volume", PhoneSounds.DEFAULT_VOLUME)) {
                    Config.hold("sound.volume", next);
                    PhoneSounds.play(PhoneSounds.Kind.OPEN);
                }
            },
            null,
            null
        );
        y = this.section(g, y + 2, "CALLS AND TEXTS");
        y = this.toggle(g, y, "Ringtone", Config.ringtone ? "On" : "Off", () -> Config.ringtone = !Config.ringtone);
        y = this.drawRingtoneRows(g, y);
        y = this.toggle(g, y, "Notifications", Config.notifications ? "On" : "Off", () -> Config.notifications = !Config.notifications);
        y = this.section(g, y + 2, "FRIENDS");
        return this.toggle(g, y, "Online alerts", Config.onlineAlerts ? "On" : "Off", () -> Config.onlineAlerts = !Config.onlineAlerts);
    }

    private int flagRow(Gfx g, int y, String label, String key, boolean def) {
        return this.toggle(g, y, label, Config.flag(key, def) ? "On" : "Off", () -> Config.hold(key, !Config.flag(key, def)));
    }

    private int drawLockSettings(Gfx g, int y) {
        y = this.flagRow(g, y, "Lock screen", "lock.on", true);
        if (!Config.flag("lock.on", true)) {
            for (String l : this.wrap("The phone opens straight to where you left it.", (int)((this.sw - 14) / 0.6F))) {
                g.textScaled(l, this.sx + 7, y, 0.6F, DIM);
                y += 7;
            }

            return y;
        }

        int after = Config.num("lock.after", 60);
        y = this.toggle(g, y, "Lock after", after == 0 ? "Right away" : (after < 60 ? after + " sec" : after / 60 + " min"), () -> Config.hold(
            "lock.after", switch (after) {
                case 0 -> 15;
                case 15 -> 60;
                case 60 -> 300;
                default -> 0;
            }
        ));
        y = this.section(g, y + 2, "SHOW ON THE LOCK SCREEN");

        for (int i = 0; i < LockScreens.LOCK_WIDGETS.length; i++) {
            y = this.flagRow(g, y, LockScreens.LOCK_WIDGET_NAMES[i], "lock.w." + LockScreens.LOCK_WIDGETS[i], true);
        }

        for (String l : this.wrap("Swipe up, scroll, or press Space to unlock.", (int)((this.sw - 14) / 0.6F))) {
            g.textScaled(l, this.sx + 7, y + 2, 0.6F, DIM);
            y += 7;
        }

        return y + 4;
    }

    private int drawFontPicker(Gfx g, int y) {
        y = this.section(g, y + 2, "FONT");
        int w = (this.sw - 14) / 2;

        for (int i = 0; i < PhoneFonts.NAMES.length; i++) {
            int x = this.sx + 5 + i % 2 * (w + 4);
            int fy = y + i / 2 * 25;
            boolean on = Config.phoneFont == i;
            roundRect(g, x, fy, w, 22, 6, on ? BLUE : CARD);
            int id = i;
            PhoneFonts.with(i, () -> this.centeredScaled(g, "Aa Bb 12", x + w / 2, fy + 3, Math.min(0.9F, (float)(w - 4) / this.font().width("Aa Bb 12")), -1));
            PhoneFonts.with(id > 3 ? 0 : id, () -> this.centeredScaled(g, PhoneFonts.NAMES[id], x + w / 2, fy + 14, 0.6F, on ? -1 : MUTED));
            this.hit(x, fy, x + w, fy + 22, () -> {
                Config.phoneFont = id;
                Config.save();
            });
        }

        y += (PhoneFonts.NAMES.length + 1) / 2 * 25;
        return this.flagRow(g, y, "Text shadow", "font.shadow", false);
    }

    int drawRingtoneRows(Gfx g, int y) {
        return this.toggle(g, y, "Ringtone sound", this.ellipsize(Ringtones.nameOf(Config.ringtoneSound), this.sw / 2), () -> this.openRingtones(null));
    }

    @Override
    public void openRingtones(UUID person) {
        this.ringtonesFor = person;
        this.go(PhoneUiBase.App.RINGTONES);
    }

    void drawRingtones(Gfx g) {
        UUID who = this.ringtonesFor;
        String title = who == null ? "Ringtone" : ThePhoneMod.data.nameOf(who);
        int top = this.header(g, title, true);
        int bottom = this.sy + this.sh - 10;
        g.scissor(this.sx, top, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int y = top + 5 - this.scroll;
        String current = who == null ? Config.ringtoneSound : Config.ringtoneFor.get(who);
        if (who != null) {
            y = this.section(g, y, "RINGTONE FOR " + this.ellipsize(ThePhoneMod.data.nameOf(who).toUpperCase(Locale.ROOT), (int)((this.sw - 90) / 0.65F)));
            y = this.ringtoneRow(g, y, "Same as everyone (" + Ringtones.nameOf(Config.ringtoneSound) + ")", current == null, () -> {
                Config.ringtoneFor.remove(who);
                Ringtones.preview(Config.ringtoneSound);
            });
        }

        List<Ringtones.Choice> all = Ringtones.choices();
        y = this.section(g, y + 2, "BUILT IN");
        boolean mine = false;

        for (Ringtones.Choice c : all) {
            if (c.id().startsWith("file:") && !mine) {
                y = this.section(g, y + 2, "YOUR SOUNDS");
                mine = true;
            }

            y = this.ringtoneRow(g, y, c.name(), c.id().equals(current), () -> {
                if (who == null) {
                    Config.ringtoneSound = c.id();
                } else {
                    Config.ringtoneFor.put(who, c.id());
                }

                Ringtones.preview(c.id());
            });
        }

        if (!mine) {
            y = this.section(g, y + 2, "YOUR SOUNDS");

            for (String l : this.wrap("Put .ogg or .wav files in the ringtones folder and they show up here.", (int)((this.sw - 16) / 0.65F))) {
                g.textScaled(l, this.sx + 8, y, 0.65F, 0xFF5E5E68);
                y += 7;
            }

            y += 3;
        }

        this.button(g, this.sx + 5, y, this.sw - 10, 14, "Open ringtones folder", 0xFF3A3A42, -1, () -> {
            try {
                Files.createDirectories(Ringtones.folder());
            } catch (IOException ignored) {
            }

            Compat.openUrl(Ringtones.folder().toUri().toString());
        });
        y += 18;
        g.endScissor();
        int contentHeight = y + this.scroll - top + 4;
        this.scroll = Math.min(this.scroll, Math.max(0, contentHeight - (bottom - top)));
        this.clipHits(firstHit, top, bottom);
    }

    private int ringtoneRow(Gfx g, int y, String name, boolean on, Runnable pick) {
        roundRect(g, this.sx + 5, y, this.sw - 10, 16, 5, on ? 0xFF1F2B40 : 0xFF1C1C22);
        this.fitText(g, name, this.sx + 10, y + 4, this.sw - 34, -1);
        if (on) {
            Icons.centered(g, Icons.CHECK, this.sx + this.sw - 14, y + 8, 7.0F, 0xFF2F7CF6);
        }

        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 16, () -> {
            pick.run();
            Config.save();
        });
        return y + 18;
    }

    private int drawPrivacySettings(Gfx g, int y) {
        y = this.section(g, y, "WHO CAN REACH YOU");
        y = this.toggle(g, y, "Texts & calls from", Config.contactsOnly ? "Contacts" : "Anyone", () -> {
            Config.contactsOnly = !Config.contactsOnly;
            ThePhoneMod.sendPrivacy();
            this.toast(Config.contactsOnly ? "Only people you've added can text or call" : "Anyone can text or call you");
        });
        if (Directory.supported) {
            y = this.toggle(
                g,
                y,
                "Player list",
                Directory.listed ? "Shown" : "Hidden",
                () -> {
                    Directory.setListed(!Directory.listed);
                    this.toast(
                        Directory.listed
                            ? "You show up when people browse all players"
                            : "You're hidden from the player list (people can still add you by name)"
                    );
                }
            );
        }

        y = this.toggle(g, y, "Share server", Config.shareServer ? "On" : "Off", () -> Config.shareServer = !Config.shareServer);
        y = this.toggle(g, y, "Show my phone", Config.showPhoneToOthers ? "On" : "Off", () -> {
            Config.showPhoneToOthers = !Config.showPhoneToOthers;
            Config.save();
            this.toast(Config.showPhoneToOthers ? "Other players near you see your phone while it's out" : "Your phone stays hidden from others");
        });
        y = this.section(g, y + 2, "STREAMING");
        y = this.toggle(g, y, "Streamer mode", Config.streamerMode ? "On" : "Off", () -> {
            Config.streamerMode = !Config.streamerMode;
            Config.save();
            this.toast(Config.streamerMode ? "Relay address and usernames are hidden" : "Streamer mode is off");
        });

        for (String l : this.wrap(
            "Hides your relay address and players' usernames (names you gave people still show) so you can show your phone on a stream.",
            (int)((this.sw - 14) / 0.6F)
        )) {
            g.textScaled(l, this.sx + 7, y, 0.6F, 0xFF5E5E68);
            y += 7;
        }

        y = this.section(g, y + 2, "BACKUP");
        String backupState = !Config.backup
            ? "Off"
            : (
                !ThePhoneMod.relay.online()
                    ? "Offline"
                    : (!Backup.supported() ? "Not here" : (Backup.upToDate() ? "Saved" : (!Backup.status.isEmpty() ? "Not kept" : "Saving")))
            );
        y = this.toggle(g, y, "Backup", backupState, () -> {
            Config.backup = !Config.backup;
            this.toast(Config.backup ? "Coins, cosmetics, scores, nicknames and settings are kept on the relay" : "Backups off: kept on this computer only");
        });
        if (Config.backup && ThePhoneMod.relay.online()) {
            String why = !Backup.supported() ? "This relay doesn't keep backups (it needs updating)" : Backup.status;
            if (!why.isEmpty()) {
                for (String l : this.wrap(why, (int)((this.sw - 16) / 0.65F))) {
                    g.textScaled(l, this.sx + 8, y - 1, 0.65F, 0xFF9A9AA4);
                    y += 7;
                }

                y += 2;
            }
        }

        return y;
    }

    private int drawHandSettings(Gfx g, int y) {
        y = this.toggle(g, y, "Phone in hand", switch (Config.handPhone) {
            case OFF -> "Off";
            case WHEN_OPEN -> "When open";
            case ALWAYS -> "Always";
        }, () -> {
            Config.handPhone = Config.handPhone.next();

            this.toast(switch (Config.handPhone) {
                case OFF -> "No phone in your hand";
                case WHEN_OPEN -> "Phone in your offhand while it's open or on a call";
                case ALWAYS -> "Phone always held out (K to use it, Esc to put it away)";
            });
        });
        y = this.toggle(g, y, "Phone size", cap(Config.phoneSize.name()), () -> {
            Config.phoneSize = Config.phoneSize.next();
            if (Config.phoneSize == Config.PhoneSize.SMALL) {
                HandPhone.backOut();
            }

            this.toast(Config.phoneSize == Config.PhoneSize.SMALL ? "Held out at arm's length on calls and Stream Chat" : "Lowered in your hand on calls");
        });
        if (Config.phoneSize == Config.PhoneSize.SMALL) {
            y = this.phoneSlider(g, y);
        }

        y = this.toggle(g, y, "Phone distance", cap(Config.phoneDistance.name()), () -> {
            Config.phoneDistance = Config.phoneDistance.next();
            this.toast("Held " + Config.phoneDistance.name().toLowerCase(Locale.ROOT));
        });
        y = this.toggle(g, y, "Phone height", cap(Config.phoneHeight.name()), () -> Config.phoneHeight = Config.phoneHeight.next());
        y = this.toggle(g, y, "Steady phone", Config.steadyPhone ? "On" : "Off", () -> {
            Config.steadyPhone = !Config.steadyPhone;
            this.toast(Config.steadyPhone ? "The phone stays still while you walk" : "The phone bobs as you walk (with View Bobbing on)");
        });

        y = this.toggle(
            g,
            y,
            "Screen picture",
            switch (Config.screenFlip) {
                case 1 -> "Flipped";
                case 2 -> "Normal";
                default -> RenderQuirks.vulkanMod() ? "Auto (Vulkan)" : "Auto";
            },
            () -> {
                Config.screenFlip = (Config.screenFlip + 1) % 3;
                Config.save();
                this.toast(
                    Config.screenFlip == 0
                        ? "Turned the right way up by itself (flipped when VulkanMod is on)"
                        : (Config.screenFlip == 1 ? "Flipped: for when the screen in your hand shows upside down" : "Never flipped")
                );
            }
        );
        y = this.toggle(g, y, "Hand on phone", new String[]{"Fades", "See-through", "Solid", "Hidden"}[Config.handArm], () -> {
            Config.handArm = (Config.handArm + 1) % 4;
            this.toast(
                new String[]{
                    "Your hand turns see-through when the phone is up close",
                    "Your hand is always see-through",
                    "Your hand is always solid",
                    "No hand: the phone floats"
                }[Config.handArm]
            );
        });
        y = this.toggle(
            g,
            y,
            "Sideways video",
            Config.sidewaysMiddle ? "Middle" : "In hand",
            () -> {
                Config.sidewaysMiddle = !Config.sidewaysMiddle;
                this.toast(
                    Config.sidewaysMiddle
                        ? "A sideways video moves the phone to the middle of the screen"
                        : "A sideways video turns the phone where you hold it"
                );
            }
        );
        if (Chromium.mac()) {
            y = this.toggle(
                g,
                y,
                "Video player",
                Config.macVideoPlayer ? "On (test)" : "Off",
                () -> {
                    Config.macVideoPlayer = !Config.macVideoPlayer;
                    WebView.reset();
                    this.toast(
                        Config.macVideoPlayer
                            ? "Videos play in the phone. A test on Mac: it can crash the game when the first video starts"
                            : "Videos open in your browser"
                    );
                }
            );
        }

        return y;
    }

    private int drawCallSettings(Gfx g, int y) {
        y = this.section(g, y, "VIDEO");
        y = this.toggle(g, y, "Selfie camera", Config.selfieFromHand ? "Phone in hand" : "Classic", () -> {
            Config.selfieFromHand = !Config.selfieFromHand;
            this.toast(Config.selfieFromHand ? "The selfie camera films from the phone in your hand" : "The classic selfie camera, out at the Selfie distance");
        });
        if (!Config.selfieFromHand) {
            y = this.selfieSlider(g, y);
        }

        y = this.toggle(
            g,
            y,
            "Selfie FOV",
            Config.selfieFov == 0 ? "Auto" : Config.selfieFov + "°",
            () -> {
                int[] steps = new int[]{0, 50, 60, 70, 80, 90, 100, 110};
                int at = 0;

                for (int k = 0; k < steps.length; k++) {
                    if (steps[k] == Config.selfieFov) {
                        at = k;
                    }
                }

                Config.selfieFov = steps[(at + 1) % steps.length];
                Config.save();
                this.toast(
                    Config.selfieFov == 0
                        ? "The selfie camera picks a flattering FOV"
                        : "Selfie camera FOV: " + Config.selfieFov + "° (lower zooms in, higher fits more)"
                );
            }
        );
        int size = Capture.photoSize();
        y = this.toggle(g, y, "Photo size", Capture.PHOTO_NAMES[size], () -> Config.hold("camera.size", (size + 1) % Capture.PHOTO_NAMES.length));
        int live = Config.num("camera.fps", 60);
        y = this.toggle(g, y, "Viewfinder FPS", String.valueOf(live), () -> Config.hold("camera.fps", live >= 60 ? 30 : 60));
        y = this.toggle(
            g,
            y,
            "Selfie when running",
            Config.selfieRunFront ? "Front view" : "Stay put",
            () -> {
                Config.selfieRunFront = !Config.selfieRunFront;
                this.toast(
                    Config.selfieRunFront
                        ? "When you sprint, the selfie camera swings out in front of you"
                        : "The selfie camera stays where it is when you sprint"
                );
            }
        );
        y = this.toggle(
            g,
            y,
            "Video quality",
            Config.videoQuality.name().charAt(0) + Config.videoQuality.name().substring(1).toLowerCase(Locale.ROOT),
            () -> Config.videoQuality = Config.videoQuality.next()
        );
        y = this.toggle(g, y, "Video FPS", String.valueOf(Config.videoFps), () -> Config.videoFps = Config.videoFps >= 30 ? 10 : Config.videoFps + 5);
        y = this.section(g, y + 2, "AUDIO");
        String micName = Config.micDevice.isEmpty() ? "Default" : Config.micDevice;
        y = this.toggle(g, y, "Microphone", this.ellipsize(micName, this.sw / 2), () -> {
            this.micPicker = true;
            this.scroll = 0;
            AudioIO.refreshMicrophones();
        });
        y = this.toggle(
            g, y, "Noise filter", Config.noiseSuppression.name().charAt(0) + Config.noiseSuppression.name().substring(1).toLowerCase(Locale.ROOT), () -> {
                Config.noiseSuppression = Config.noiseSuppression.next();

                this.toast(switch (Config.noiseSuppression) {
                    case OFF -> "Everything your mic hears is sent";
                    case LOW -> "Background noise filtered";
                    case HIGH -> "Strict: only clear speech is sent";
                });
            }
        );
        if (ThePhoneMod.voiceChatInstalled) {
            y = this.toggle(g, y, "Nearby voices", Config.nearbyVoices ? "On" : "Off", () -> {
                Config.nearbyVoices = !Config.nearbyVoices;
                this.toast(Config.nearbyVoices ? "Players near you are heard on your calls" : "Only your voice goes into calls");
            });
        }

        return this.toggle(
            g,
            y,
            "Call volume",
            Math.round(Config.callVolume * 100.0F) + "%",
            () -> Config.callVolume = Config.callVolume >= 2.0F ? 0.25F : Config.callVolume + 0.25F
        );
    }

    abstract int drawFilterSettings(Gfx g, int y);

    int drawOnlineSettings(Gfx g, int y) {
        if (System.currentTimeMillis() - ThePhoneMod.onlineCountAt > 30000L) {
            ThePhoneMod.askOnlineCount();
        }

        roundRect(g, this.sx + 5, y, this.sw - 10, 46, 8, 0xFF1C1C22);
        boolean known = ThePhoneMod.onlineCount >= 0 && ThePhoneMod.relay.online();
        String n = known ? String.format(Locale.ROOT, "%,d", ThePhoneMod.onlineCount) : "-";
        this.centeredScaled(g, n, this.sx + this.sw / 2, y + 6, 2.5F, known ? 0xFF30B0C7 : 0xFF5E5E68);
        this.centeredScaled(
            g,
            known
                ? (ThePhoneMod.onlineCount == 1 ? "person online now" : "people online now")
                : (ThePhoneMod.relay.online() ? "Asking the relay..." : ThePhoneMod.noService()),
            this.sx + this.sw / 2,
            y + 32,
            0.7F,
            0xFF9A9AA4
        );
        y += 50;
        this.button(g, this.sx + 5, y, this.sw - 10, 13, "Refresh", 0xFF2C2C33, -1, ThePhoneMod::askOnlineCount);
        y += 19;
        y = this.toggle(g, y, "Count me", Config.countMe ? "On" : "Off", () -> {
            Config.countMe = !Config.countMe;
            ThePhoneMod.sendCountMe();
            this.toast(Config.countMe ? "You're counted in the totals" : "You're left out of the count and the hourly totals");
        });

        for (String l : this.wrap(
            "The relay saves hourly totals: how many people were on and how many use each Minecraft and phone mod version. It never saves who was on or who plays what. Turn Count me off to be left out of the number above and the totals.",
            (int)((this.sw - 14) / 0.6F)
        )) {
            g.textScaled(l, this.sx + 7, y, 0.6F, 0xFF5E5E68);
            y += 7;
        }

        return y + 4;
    }

    int drawHomeSettings(Gfx g, int y) {
        y = this.toggle(g, y, "Appearance", Config.lightMode ? "Light" : "Dark", () -> Config.lightMode = !Config.lightMode);
        y = this.drawFontPicker(g, y);
        y = this.section(g, y + 4, "HOME SCREEN");
        y = this.toggle(g, y, "Arrange apps", "Edit", () -> this.go(PhoneUiBase.App.HOME_EDIT));
        y = this.toggle(g, y, "Wallpaper", "Edit", () -> this.go(PhoneUiBase.App.PROFILE));
        y = this.toggle(
            g, y, "Background", HOME_THEMES[Config.homeTheme % HOME_THEMES.length].name(), () -> Config.homeTheme = (Config.homeTheme + 1) % HOME_THEMES.length
        );
        g.textScaled(this.ellipsize("Used when there's no wallpaper", (int)((this.sw - 16) / 0.6F)), this.sx + 8, y - 2, 0.6F, 0xFF5E5E68);
        y += 7;
        y = this.toggle(g, y, "Icons per row", String.valueOf(Config.homeColumns), () -> {
            Config.homeColumns = Config.homeColumns == 3 ? 4 : 3;
            this.homePage = 0;
        });
        y = this.toggle(g, y, "App names", Config.homeLabels ? "Shown" : "Hidden", () -> Config.homeLabels = !Config.homeLabels);

        y = this.toggle(g, y, "Clock", switch (Config.homeClock) {
            case 1 -> "Small";
            case 2 -> "Hidden";
            default -> "Big";
        }, () -> {
            Config.homeClock = (Config.homeClock + 1) % 3;
            this.homePage = 0;
        });
        if (Config.homeClock != 2) {
            y = this.toggle(g, y, "Clock background", Config.homeClockShade ? "Shaded" : "Transparent", () -> Config.homeClockShade = !Config.homeClockShade);
        }

        y = this.slider(
            g,
            y,
            "iconOpacity",
            "App icon opacity",
            Config.homeIconOpacity + "%",
            (Config.homeIconOpacity - 20) / 80.0F,
            false,
            v -> Config.homeIconOpacity = 20 + Math.round(v * 16.0F) * 5,
            null,
            null
        );
        int pw = (this.sw - 10) / HOME_THEMES.length;

        for (int i = 0; i < HOME_THEMES.length; i++) {
            PhoneUiBase.HomeTheme t = HOME_THEMES[i];
            int x = this.sx + 5 + i * pw;
            int top = y;
            LightGfx.raw(g, () -> {
                for (int k = 0; k < 8; k++) {
                    g.fill(x + 1, top + k * 2, x + pw - 1, top + k * 2 + 2, lerpColor(t.top(), t.bottom(), k / 7.0F));
                }
            });
            if (i == Config.homeTheme) {
                g.fill(x + 1, y + 17, x + pw - 1, y + 18, -1);
            }

            int idx = i;
            this.hit(x, y, x + pw, y + 18, () -> {
                Config.homeTheme = idx;
                Config.save();
            });
        }

        return y + 22;
    }

    int drawUpdates(Gfx g, int y) {
        roundRect(g, this.sx + 5, y, this.sw - 10, 27, 7, CARD);
        this.centeredScaled(g, "§lThe Phone Mod", this.sx + this.sw / 2, y + 5, Math.min(1.2F, (this.sw - 22.0F) / this.font().width("§lThe Phone Mod")), -1);
        this.centeredScaled(g, "Version " + Updater.modVersion(), this.sx + this.sw / 2, y + 17, 0.65F, MUTED);
        y += 31;
        y = this.toggle(g, y, "Auto updates", Config.autoUpdate ? "On" : "Off", () -> {
            Config.autoUpdate = !Config.autoUpdate;
            this.toast(Config.autoUpdate ? "New versions download by themselves" : "Updates only when you tap Install");
            if (Config.autoUpdate) {
                Updater.install();
            }
        });
        String offered = Updater.offered;
        switch (Updater.state) {
            case AVAILABLE -> {
                this.button(g, this.sx + 5, y, this.sw - 10, 14, "Install " + offered, 0xFF2F7BF6, -1, Updater::install);
                y += 18;
            }
            case DOWNLOADING -> {
                roundRect(g, this.sx + 5, y, this.sw - 10, 14, 6, CARD);
                roundRect(g, this.sx + 5, y, Math.max(12, (this.sw - 10) * Updater.progress() / 100), 14, 6, 0xFF24508F);
                this.centeredScaled(g, "Downloading " + offered + " · " + Updater.progress() + "%", this.sx + this.sw / 2, y + 5, 0.6F, -1);
                y += 18;
            }
            case READY -> y = this.updateNote(g, offered + " is downloaded. Restart Minecraft to finish.", y, 0xFF34C759);
            case FAILED -> {
                y = this.updateNote(g, "Update failed: " + Updater.error, y, 0xFFFF3B30);
                this.button(g, this.sx + 5, y, this.sw - 10, 14, "Try again", 0xFF2F7BF6, -1, Updater::install);
                y += 18;
            }
            default -> {
                boolean online = ThePhoneMod.relay.online();
                this.button(g, this.sx + 5, y, this.sw - 10, 14, online ? "Check for updates" : "No service", 0xFF3A3A42, online ? -1 : MUTED, () -> {
                    if (ThePhoneMod.relay.online()) {
                        Updater.check();
                        this.toast("You have the newest version unless one shows up here");
                    }
                });
                y += 18;
            }
        }

        this.button(g, this.sx + 5, y, this.sw - 10, 14, "Show the welcome screen", 0xFF3A3A42, -1, () -> {
            this.app = PhoneUiBase.App.WELCOME;
            this.welcomeAt = System.currentTimeMillis();
        });
        y += 18;
        int dc = 0xFF5865F2;
        roundRect(g, this.sx + 5, y, this.sw - 10, 16, 6, dc);
        Icons.centered(g, Icons.MESSAGE, this.sx + 14, y + 8, 8.0F, -1);
        String dl = "The Phone Mod Discord";
        float ds = Math.min(0.75F, (float)(this.sw - 34) / this.font().width(dl));
        this.centeredScaled(g, dl, this.sx + this.sw / 2 + 5, y + Math.round(8.0F - 4.0F * ds), ds, -1);
        this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 16, this::openDiscord);
        y = this.section(g, y + 21, "CREDITS");
        y = this.creditPair(g, y, "kagaries", "Creator", "nickklips", "Creator");
        y = this.creditPair(g, y, "reking", "Creator", "javadawg", "Coder");
        y = this.creditRow(g, y, "Just_Kyubi", "Icon, mascot and other art", null);
        return this.creditRow(g, y, "Larza_", "Helping The Phone Mod grow", this::openLarza);
    }

    private int drawMove(Gfx g, int y) {
        y = this.updateNote(g, "Copies your contacts, chats, photos, videos, notes and more from an old phone on this computer. The old phone stays as it is.", y, MUTED);
        List<Transfer.Source> found = Transfer.found();
        int nothing = 0;

        for (Transfer.Source s : found) {
            if (s.empty() && s.step == Transfer.Step.READY) {
                nothing++;
                continue;
            }

            List<String> lines = this.wrapMax(s.step == Transfer.Step.READY || s.step == Transfer.Step.COPYING ? s.summary() : s.note, (int)((this.sw - 20) / 0.65F), 5);
            boolean button = s.step != Transfer.Step.DONE;
            int h = 14 + lines.size() * 7 + (button ? 18 : 2);
            roundRect(g, this.sx + 5, y, this.sw - 10, h, 6, CARD);
            String kind = s.kind();
            float ks = 0.6F;
            int kw = Math.round(this.font().width(kind) * ks);
            this.fitText(g, s.place, this.sx + 10, y + 4, this.sw - 26 - kw, -1);
            g.textScaled(kind, this.sx + this.sw - 10 - kw, y + 5.5F, ks, s.pixel ? 0xFFFFB340 : 0xFF6AA6FF);
            int color = s.step == Transfer.Step.DONE ? 0xFF34C759 : s.step == Transfer.Step.FAILED ? 0xFFFF6B60 : MUTED;

            for (int i = 0; i < lines.size(); i++) {
                g.textScaled(lines.get(i), this.sx + 10, y + 14 + i * 7, 0.65F, color);
            }

            if (button) {
                int by = y + h - 17;
                if (s.step == Transfer.Step.COPYING) {
                    int part = s.of == 0 ? 0 : (this.sw - 18) * s.done / s.of;
                    roundRect(g, this.sx + 9, by, this.sw - 18, 13, 5, 0xFF2A2A31);
                    if (part > 10) {
                        roundRect(g, this.sx + 9, by, part, 13, 5, 0xFF24508F);
                    }

                    this.centeredScaled(g, s.of > 0 ? "Copying " + s.done + " of " + s.of : "Copying...", this.sx + this.sw / 2, by + 4, 0.65F, -1);
                } else {
                    this.button(
                        g, this.sx + 9, by, this.sw - 18, 13, s.step == Transfer.Step.FAILED ? "Try again" : "Bring over", Transfer.busy() ? 0xFF3A3A42 : 0xFF2F7BF6, -1, () -> Transfer.bring(s)
                    );
                }
            }

            y += h + 3;
        }

        if (Transfer.looking()) {
            y = this.updateNote(g, "Looking through your Minecraft folders...", y, MUTED);
        } else if (nothing == found.size() || nothing > 0) {
            y = this.updateNote(
                g, nothing > 0 ? nothing + " old phone" + (nothing == 1 ? " has" : "s have") + " nothing that isn't here already." : "No old phone found in the usual launcher folders.", y, MUTED
            );
        }

        if (!Transfer.busy() && !Transfer.looking()) {
            this.button(g, this.sx + 5, y, this.sw - 10, 14, "Look again", 0xFF3A3A42, -1, Transfer::look);
            y += 18;
        }

        y = this.updateNote(g, "Somewhere else? Drop that Minecraft folder onto the game window.", y, MUTED);
        return this.updateNote(g, "A phone from this profile is here already. Accounts such as Spotify and Google need a new sign-in.", y, MUTED);
    }

    void openMove() {
        this.go(PhoneUiBase.App.SETTINGS);
        this.settingsPage = SettingsPage.MOVE;
        this.settingsDirect = false;
        this.scroll = 0;
    }

    private int updateNote(Gfx g, String text, int y, int color) {
        for (String l : this.wrap(text, (int)((this.sw - 14) / 0.65F))) {
            g.textScaled(l, this.sx + 7, y, 0.65F, color);
            y += 7;
        }

        return y + 4;
    }

    public void debugShowManualDownloads() {
        this.manualDownloads = true;
    }

    private int creditPair(Gfx g, int y, String name, String what, String name2, String what2) {
        int w = (this.sw - 13) / 2;

        for (int i = 0; i < 2; i++) {
            int x = i == 0 ? this.sx + 5 : this.sx + this.sw - 5 - w;
            String n = i == 0 ? name : name2;
            roundRect(g, x, y, w, 22, 5, 0xFF1C1C22);
            this.centeredScaled(g, n, x + w / 2, y + 4, Math.min(0.85F, (w - 6.0F) / this.font().width(n)), -1);
            this.centeredScaled(g, i == 0 ? what : what2, x + w / 2, y + 13, 0.65F, 0xFF6AA6FF);
        }

        return y + 25;
    }

    private int creditRow(Gfx g, int y, String name, String what, Runnable open) {
        List<String> lines = this.wrapMax(what, (int)((this.sw - 20) / 0.65F), 3);
        int h = 13 + lines.size() * 6 + 2;
        roundRect(g, this.sx + 5, y, this.sw - 10, h, 5, 0xFF1C1C22);
        g.textScaled(name, this.sx + 10, y + 3.5F, 0.85F, -1);

        for (int i = 0; i < lines.size(); i++) {
            g.textScaled(lines.get(i), this.sx + 10, y + 12 + i * 6, 0.65F, 0xFF9A9AA4);
        }

        if (open != null) {
            String go = "YouTube ›";
            g.textScaled(go, this.sx + this.sw - 9 - this.font().width(go) * 0.65F, y + 3.5F, 0.65F, 0xFFFF4E45);
            this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + h, open);
        }

        return y + h + 3;
    }

    void openMyChannel() {
        String me = ThePhoneMod.relay.myName;
        this.openChannel(Compat.myId(), me.isEmpty() ? "You" : me);
    }

    public void debugOpenMyChannel() {
        this.openMyChannel();
    }

    private void openDiscord() {
        this.openPopup(
            "The Phone Mod Discord",
            List.of(
                new PhoneUiBase.PopItem("Open in your browser", -1, () -> Compat.openUrl("https://discord.gg/4RVE5VGxd9")),
                new PhoneUiBase.PopItem("Open in Safari", -1, () -> this.openInPhoneBrowser("https://discord.gg/4RVE5VGxd9"))
            )
        );
    }

    private void openUpdatePage(String url) {
        Compat.openUrl(url);
        this.toast("Opened in your browser");
    }

    public void debugOpenDiscord() {
        this.openDiscord();
    }

    public void debugAbout() {
        this.go(PhoneUiBase.App.SETTINGS);
        this.openSettingsPage(SettingsPage.UPDATES);
    }

    public void debugOpenLarza() {
        this.openLarza();
    }

    private void openLarza() {
        this.toast("Opening LarzaMc...");
        Google.api("channels?part=id&forHandle=%40LarzaMc", false, r -> Minecraft.getInstance().execute(() -> {
            String id = "";
            if (r.ok()) {
                JsonArray items = Web.arr(r.json(), "items");
                if (!items.isEmpty()) {
                    id = Web.str(items.get(0).getAsJsonObject(), "id", "");
                }
            }

            if (id.startsWith("UC")) {
                this.openYouTubeChannel(id, "LarzaMc");
            } else {
                this.openInPhoneBrowser("https://www.youtube.com/@LarzaMc");
            }
        }));
    }

    static String cap(String enumName) {
        return enumName.charAt(0) + enumName.substring(1).toLowerCase(Locale.ROOT);
    }

    private void drawMicPicker(Gfx g) {
        int top = this.header(g, "Microphone", true);
        int bottom = this.sy + this.sh - 10;
        AudioIO.micTestKeepAlive();
        int y = top + 6;
        g.textScaled("MIC TEST", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
        y += 9;
        int bx1 = this.sx + 6;
        int bx2 = this.sx + this.sw - 6;
        roundRect(g, bx1, y, bx2 - bx1, 8, 4, 0xFF2A2A32);
        float lvl = Math.min(1.0F, AudioIO.rawLevel);
        boolean voice = AudioIO.testVoice && !AudioIO.muted;
        int fillW = Math.round((bx2 - bx1) * lvl);
        if (fillW > 2) {
            roundRect(g, bx1, y, fillW, 8, 4, voice ? 0xFF34C759 : 0xFF6E7A90);
        }

        y += 11;
        String hint = AudioIO.micError != null
            ? AudioIO.micError
            : (voice ? "Hearing you - this would be sent" : "Say something: the bar turns green when your voice gets through the noise filter");

        for (String l : this.wrap(hint, (int)((this.sw - 12) / 0.7F))) {
            g.textScaled(l, this.sx + 6, y, 0.7F, AudioIO.micError != null ? 0xFFFF3B30 : (voice ? 0xFF34C759 : 0xFF9A9AA4));
            y += 7;
        }

        y += 5;
        g.textScaled("INPUT DEVICE", this.sx + 6, y, 0.75F, 0xFF9A9AA4);
        y += 9;
        List<String> options = new ArrayList<>();
        options.add("");
        options.addAll(AudioIO.microphones());
        if (AudioIO.chosenMicMissing()) {
            options.add(Config.micDevice);
        }

        int listTop = y;
        g.scissor(this.sx, listTop, this.sx + this.sw, bottom);
        int firstHit = this.hits.size();
        int rowH = 18;
        y = listTop - this.scroll;

        for (String name : options) {
            boolean chosen = name.equals(Config.micDevice);
            roundRect(g, this.sx + 5, y, this.sw - 10, 16, 5, chosen ? 0xFF22324A : 0xFF1C1C22);
            String label = name.isEmpty() ? "System default" : name;
            boolean missing = !name.isEmpty() && AudioIO.chosenMicMissing() && chosen;
            this.fitText(g, label + (missing ? " (unplugged)" : ""), this.sx + 10, y + 4, this.sw - 34, missing ? 0xFF9A9AA4 : -1);
            if (chosen) {
                Icons.centered(g, Icons.CHECK, this.sx + this.sw - 15, y + 8, 10.0F, 0xFF2F7CF6);
            }

            this.hit(this.sx + 5, y, this.sx + this.sw - 5, y + 16, () -> {
                AudioIO.selectMicrophone(name);
                this.toast(name.isEmpty() ? "Using the system default mic" : "Using " + name);
            });
            y += rowH;
        }

        if (AudioIO.microphones().isEmpty()) {
            this.centeredScaled(g, "Looking for microphones...", this.sx + this.sw / 2, y + 4, 0.75F, 0xFF5E5E68);
            y += 14;
        }

        g.endScissor();
        int contentHeight = y + this.scroll - listTop + 4;
        this.scroll = Math.min(this.scroll, Math.max(0, contentHeight - (bottom - listTop)));
        this.clipHits(firstHit, listTop, bottom);
    }

    public void debugMicPicker() {
        this.go(PhoneUiBase.App.SETTINGS);
        this.micPicker = true;
        AudioIO.refreshMicrophones();
    }

    private int phoneSlider(Gfx g, int y) {
        boolean left = HandPhone.side() == HumanoidArm.LEFT;
        return this.slider(
            g,
            y,
            "phone",
            "Phone position",
            Math.round(Config.phoneOffset * 100.0F) + "%",
            Config.phoneOffset,
            left,
            v -> Config.phoneOffset = v,
            () -> HandPhone.preview = HandPhone.canHoldOut(),
            () -> HandPhone.preview = false
        );
    }

    private int selfieSlider(Gfx g, int y) {
        float span = 1.3F;
        float frac = (Config.selfieDistance - 0.7F) / span;
        String value = String.format(Locale.ROOT, "%.2f m", Config.selfieDistance);
        return this.slider(
            g, y, "selfie", "Selfie distance", value, frac, false, v -> Config.selfieDistance = Math.round((0.7F + v * span) * 20.0F) / 20.0F, null, null
        );
    }

    int slider(Gfx g, int y, String id, String label, String valueText, float value, boolean mirrored, Consumer<Float> set, Runnable onStart, Runnable onEnd) {
        boolean drag = this.dragging.equals(id);
        if (drag) {
            if (!Minecraft.getInstance().mouseHandler.isLeftPressed()) {
                this.dragging = "";
                this.sliderDrag = false;
                if (onEnd != null) {
                    onEnd.run();
                }

                Config.save();
            } else {
                float dx = (float)(this.lastMouseX - this.dragMouseX) / Math.max(1, Minecraft.getInstance().getWindow().getGuiScaledWidth());
                set.accept(Math.max(0.0F, Math.min(1.0F, this.dragStart + (mirrored ? -dx : dx) * 3.0F)));
            }
        }

        roundRect(g, this.sx + 5, y, this.sw - 10, 26, 5, 0xFF1C1C22);
        int valueW = this.font().width(valueText);
        this.fitText(g, label, this.sx + 10, y + 4, this.sw - 20 - valueW - 6, -1);
        g.text(valueText, this.sx + this.sw - 10 - valueW, y + 4, 0xFF2F7CF6);
        int x1 = this.sx + 14;
        int x2 = this.sx + this.sw - 14;
        int ty = y + 18;
        float frac = mirrored ? 1.0F - value : value;
        int kx = Math.round(x1 + (x2 - x1) * frac);
        g.fill(x1, ty - 1, x2, ty + 1, 0xFF3A3D45);
        g.fill(mirrored ? kx : x1, ty - 1, mirrored ? x2 : kx, ty + 1, 0xFF2F7CF6);
        circle(g, kx, ty, drag ? 5 : 4, -1);
        this.hit(this.sx + 5, y + 12, this.sx + this.sw - 5, y + 26, () -> {
            float f = (float)Math.max(0.0, Math.min(1.0, (this.clickX - x1) / (x2 - x1)));
            float v = mirrored ? 1.0F - f : f;
            set.accept(v);
            this.dragging = id;
            this.sliderDrag = true;
            this.dragMouseX = this.lastMouseX;
            this.dragStart = v;
            if (onStart != null) {
                onStart.run();
            }
        });
        return y + 29;
    }

    public void debugSettingsPage(String page) {
        this.go(PhoneUiBase.App.SETTINGS);
        this.settingsPage = page == null ? null : SettingsPage.valueOf(page);
        this.scroll = 0;
    }

    enum SettingsPage {
        ACCOUNT("Account & relay", Icons.PERSON, 0xFF4D96FF),
        ACCOUNTS("Connected accounts", Icons.SHIELD, 0xFF9146FF),
        LOCK("Lock screen", Icons.SHIELD, 0xFF5B6CF0),
        SOUNDS("Sounds & alerts", Icons.MEGAPHONE, 0xFFFF4D6D),
        PRIVACY("Privacy & backup", Icons.BLOCK, 0xFF5BD1A8),
        HAND("Phone in hand", Icons.PHONE, 0xFF34C759),
        CALLS("Calls & video", Icons.VIDEO, 0xFF7B4FE0),
        HOME("Appearance", Icons.GRID, 0xFFFF9F0A),
        ONLINE("People online", Icons.GROUP, 0xFF30B0C7),
        FILTER("Word filter", Icons.BLOCK, 0xFFFF6B6B),
        MOVE("Bring over data", Icons.FLIP, 0xFF2FA58A),
        UPDATES("About", Icons.ROTATE, 0xFF8E8E93);

        final String title;
        final String[] icon;
        final int color;

        SettingsPage(String title, String[] icon, int color) {
            this.title = title;
            this.icon = icon;
            this.color = color;
        }
    }
}
