package dev.thephonemod.ui;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.call.CallManager;
import dev.thephonemod.games.Rewards;
import dev.thephonemod.live.Mitch;
import dev.thephonemod.media.Avatars;
import dev.thephonemod.media.Capture;
import dev.thephonemod.chat.ChatVideos;
import dev.thephonemod.media.Images;
import dev.thephonemod.media.Photos;
import dev.thephonemod.media.Wallpaper;
import dev.thephonemod.video.Clip;
import dev.thephonemod.video.Recorder;
import java.awt.image.BufferedImage;
import java.util.List;

abstract class CameraScreens extends ChatScreens {
    private Photos.Filter galleryFilter = Photos.Filter.ALL;
    private boolean recordingOpen;

    public void debugGalleryFilter(String filter) {
        this.galleryFilter = Photos.Filter.valueOf(filter);
    }

    void drawCamera(Gfx g) {
        g.fill(this.sx, this.sy + 12, this.sx + this.sw, this.sy + 26, 1711276032);
        boolean selfie = Capture.selfie();
        boolean video = this.cameraVideo;
        boolean rec = Recorder.recording();
        String mode = (video ? "VIDEO" : "PHOTO") + (selfie ? " · SELFIE" : "");
        this.centered(g, mode, this.sx + this.sw / 2, this.sy + 15, video ? 0xFFFF453A : 0xFFFFD60A);
        if (!rec) {
            this.hit(this.sx + 20, this.sy + 12, this.sx + this.sw - 20, this.sy + 26, () -> {
                this.cameraVideo = !this.cameraVideo;
                this.toast(this.cameraVideo ? "Video: records up to " + Recorder.maxSeconds() + " seconds for Mine" : "Photo");
            });
        }

        this.iconButton(g, Icons.BACK, this.sx + 8, this.sy + 19, 9, -1, this::goBack);
        String[] rot = Config.photoPortrait ? Icons.ROTATE : rotateGlyph(Icons.ROTATE);
        this.iconButton(g, rot, this.sx + this.sw - 10, this.sy + 19, 10, 0xFFFFD60A, this::togglePhotoShape);
        if (video) {
            if (rec) {
                this.centeredScaled(
                    g, String.format("● %.1fs / %ds", Recorder.seconds(), Recorder.maxSeconds()), this.sx + this.sw / 2, this.sy + 28, 0.6F, 0xFFFF453A
                );
            } else {
                String t = "Sound: " + (Config.mineSound == 0 ? "off" : (Config.mineSound == 1 ? "game" : "game + mic"));
                int tw = Math.round(this.font().width(t) * 0.6F) + 8;
                roundRect(g, this.sx + this.sw / 2 - tw / 2, this.sy + 26, tw, 9, 4, -2013265920);
                this.centeredScaled(g, t, this.sx + this.sw / 2, this.sy + 28, 0.6F, Config.mineSound == 0 ? -855638017 : 0xFF7CF29A);
                this.hit(
                    this.sx + this.sw / 2 - tw / 2,
                    this.sy + 25,
                    this.sx + this.sw / 2 + tw / 2,
                    this.sy + 36,
                    () -> {
                        Config.mineSound = (Config.mineSound + 1) % 3;
                        Config.save();
                        this.toast(
                            Config.mineSound == 0
                                ? "Videos record no sound"
                                : (Config.mineSound == 1 ? "Videos keep the game's sounds" : "Videos keep the game's sounds and your microphone")
                        );
                    }
                );
            }
        } else {
        }

        int gy1 = this.sy + 26;
        int gy2 = this.sy + this.sh - 50;
        g.fill(this.sx, gy1, this.sx + this.sw, gy2, 0xFF000000);
        if (Capture.selfView.prepare()) {
            g.scissor(this.sx, gy1, this.sx + this.sw, gy2);
            cover(g, Capture.selfView, this.sx, gy1, this.sw, gy2 - gy1);
            g.endScissor();
        } else {
            this.centeredScaled(g, "Starting camera...", this.sx + this.sw / 2, (gy1 + gy2) / 2 - 3, 0.75F, 0xFF9A9AA4);
        }

        if (!video) {
            String shape = (Config.photoPortrait ? "Tall" : "Wide") + " · " + Capture.PHOTO_NAMES[Capture.photoSize()];
            int sw2 = Math.round(this.font().width(shape) * 0.6F) + 8;
            roundRect(g, this.sx + this.sw / 2 - sw2 / 2, this.sy + 28, sw2, 9, 4, 0x88000000);
            this.centeredScaled(g, shape, this.sx + this.sw / 2, this.sy + 30, 0.6F, -1);
            this.hit(this.sx + this.sw / 2 - sw2 / 2 - 3, this.sy + 27, this.sx + this.sw / 2 + sw2 / 2 + 3, this.sy + 39, () -> {
                Config.put("camera.size", (Capture.photoSize() + 1) % Capture.PHOTO_NAMES.length);
                this.toast(Capture.photoSize() == 3 ? "Photos are as big as the game window" : Capture.PHOTO_NAMES[Capture.photoSize()] + " photos, whatever size your window is");
            });
        }

        for (int i = 1; i < 3; i++) {
            g.fill(this.sx + this.sw * i / 3, gy1, this.sx + this.sw * i / 3 + 1, gy2, 872415231);
            g.fill(this.sx, gy1 + (gy2 - gy1) * i / 3, this.sx + this.sw, gy1 + (gy2 - gy1) * i / 3 + 1, 872415231);
        }

        float zoom = Capture.zoom();
        float[] stops = new float[]{1.0F, 2.0F, 4.0F};

        for (int i = 0; i < 3; i++) {
            float z = stops[i];
            boolean near = zoom >= z && (i == 2 || zoom < stops[i + 1]);
            int zx = this.sx + this.sw / 2 + (i - 1) * 17;
            circle(g, zx, gy2 - 10, near ? 8 : 6, 0x99000000);
            String t = near && zoom != z ? String.format(java.util.Locale.ROOT, "%.1f", zoom) : (near ? (int)z + "x" : String.valueOf((int)z));
            this.centeredScaled(g, t, zx, gy2 - 12, 0.6F, near ? 0xFFFFD60A : -1);
            this.hit(zx - 8, gy2 - 18, zx + 8, gy2 - 2, () -> Capture.setZoom(z));
        }

        g.fill(this.sx, this.sy + this.sh - 50, this.sx + this.sw, this.sy + this.sh, 0xFF0C0C10);
        int cy = this.sy + this.sh - 28;
        circle(g, this.sx + this.sw / 2, cy, 13, -1);
        circle(g, this.sx + this.sw / 2, cy, 11, 0xFF000000);
        if (video) {
            if (rec) {
                g.fill(this.sx + this.sw / 2 - 5, cy - 5, this.sx + this.sw / 2 + 5, cy + 5, 0xFFFF3B30);
            } else {
                circle(g, this.sx + this.sw / 2, cy, 10, 0xFFFF3B30);
            }

            this.hit(this.sx + this.sw / 2 - 14, cy - 14, this.sx + this.sw / 2 + 14, cy + 14, this::toggleRecording);
        } else {
            circle(g, this.sx + this.sw / 2, cy, 10, -1);
            this.hit(this.sx + this.sw / 2 - 14, cy - 14, this.sx + this.sw / 2 + 14, cy + 14, Capture::takePhoto);
        }

        if (video && !rec && Recorder.last != null && this.recordingOpen) {
            this.recordingOpen = false;
            this.openEditor(Recorder.last);
        } else {
            List<String> roll = Photos.roll();
            int tx = this.sx + 12;
            int ts = 20;
            roundRect(g, tx, cy - ts / 2, ts, ts, 4, 0xFF333333);
            if (!roll.isEmpty()) {
                Images.LiveTexture t = Photos.texture(roll.get(0), 96);
                if (t != null) {
                    cover(g, t, tx + 1, cy - ts / 2 + 1, ts - 2, ts - 2);
                }
            }

            this.hit(tx, cy - ts / 2, tx + ts, cy + ts / 2, () -> this.go(PhoneUiBase.App.GALLERY));
            this.roundButton(
                g, this.sx + this.sw - 22, cy, 10, Icons.FLIP, selfie ? -1 : 1442840575, selfie ? 0xFF000000 : -1, () -> Capture.setSelfie(!Capture.selfie())
            );
            if (System.currentTimeMillis() < Capture.flashUntil) {
                g.fill(0, 0, g.width(), g.height(), -855638017);
            }
        }
    }

    public boolean cameraVideoOn() {
        return this.cameraVideo && this.app == PhoneUiBase.App.CAMERA;
    }

    public void debugCameraVideo(boolean on) {
        this.cameraVideo = on;
    }

    public void debugToggleRecording() {
        this.toggleRecording();
    }

    void toggleRecording() {
        if (Recorder.recording()) {
            Clip c = Recorder.stop();
            this.recordingOpen = false;
            if (c == null || c.frames.size() < c.fps / 2) {
                this.toast("Too short - hold on a little longer");
                return;
            }

            if (Recorder.micError != null) {
                this.toast("No microphone: the video has the game's sounds only");
            }

            Rewards.count("films");
            this.openEditor(c);
        } else {
            if (ThePhoneMod.calls.state() != CallManager.State.NONE || Mitch.streaming()) {
                this.toast("You can't record during a call or a stream");
                return;
            }

            Recorder.last = null;
            Recorder.start(Config.mineSound >= 1, Config.mineSound == 2);
            this.recordingOpen = true;
        }
    }

    private void togglePhotoShape() {
        Config.photoPortrait = !Config.photoPortrait;
        Config.save();
        this.toast(Config.photoPortrait ? "Tall photos, like a phone held upright" : "Wide photos, like the game window");
    }

    void drawPhotoFrame(Gfx g) {
    }

    void drawGallery(Gfx g) {
        int top = this.header(g, this.attachMode ? "Attach photo" : "Photos", true);
        boolean picking = this.galleryPicking();
        Photos.Filter[] filters = picking
            ? new Photos.Filter[]{Photos.Filter.ALL, Photos.Filter.CAMERA, Photos.Filter.SCREENSHOTS}
            : new Photos.Filter[]{Photos.Filter.ALL, Photos.Filter.CAMERA, Photos.Filter.VIDEOS, Photos.Filter.SCREENSHOTS};
        String[] labels = picking ? new String[]{"All", "Camera", "Screenshots"} : new String[]{"All", "Camera", "Videos", "Screens"};
        if (picking && this.galleryFilter == Photos.Filter.VIDEOS) {
            this.galleryFilter = Photos.Filter.ALL;
        }

        int pad = 8;
        int avail = this.sw - 10;
        int natural = 0;

        for (String l : labels) {
            natural += this.font().width(l) + pad * 2;
        }

        float ts = Math.min(0.75F, (float)avail / natural);
        roundRect(g, this.sx + 5, top + 3, avail, 13, 6, 0xFF202027);
        int tx = this.sx + 5;

        for (int i = 0; i < filters.length; i++) {
            Photos.Filter f = filters[i];
            int tabW = i == filters.length - 1 ? this.sx + 5 + avail - tx : Math.round((float)((this.font().width(labels[i]) + pad * 2) * avail) / natural);
            if (f == this.galleryFilter) {
                roundRect(g, tx + 1, top + 4, tabW - 2, 11, 5, 0xFF3A3A44);
            }

            this.centeredScaled(g, labels[i], tx + tabW / 2, top + 6, ts, f == this.galleryFilter ? -1 : 0xFF9A9AA4);
            int x0 = tx;
            this.hit(x0, top + 3, x0 + tabW, top + 16, () -> {
                this.galleryFilter = f;
                this.scroll = 0;
            });
            tx += tabW;
        }

        top += 19;
        List<String> roll = Photos.roll(this.galleryFilter);
        int bottom = this.sy + this.sh - 10;
        if (!roll.isEmpty()) {
            int cell = (this.sw - 4) / 3;
            int rows = (roll.size() + 2) / 3;
            this.scroll = Math.min(this.scroll, Math.max(0, rows * (cell + 1) - (bottom - top)));
            g.scissor(this.sx, top, this.sx + this.sw, bottom);

            for (int i = 0; i < roll.size(); i++) {
                int x = this.sx + 1 + i % 3 * (cell + 1);
                int y = top + 1 + i / 3 * (cell + 1) - this.scroll;
                if (y + cell >= top && y <= bottom) {
                    g.fill(x, y, x + cell, y + cell, 0xFF26262C);
                    String rel = roll.get(i);
                    boolean video = ChatVideos.isVideoFile(rel);
                    Images.LiveTexture t = video ? ChatVideos.thumb(rel) : Photos.texture(rel, 96);
                    if (t != null) {
                        cover(g, t, x, y, cell, cell);
                    }

                    if (video) {
                        circle(g, x + cell / 2, y + cell / 2, 6, 0x90000000);
                        Icons.centered(g, Icons.PLAY, x + cell / 2.0F + 0.5F, y + cell / 2.0F, 7.0F, -1);
                    }

                    if (this.galleryFilter == Photos.Filter.ALL && Photos.isScreenshot(rel)) {
                        g.fill(x + cell - 9, y + cell - 7, x + cell - 2, y + cell - 2, -1442840576);
                        g.fill(x + cell - 8, y + cell - 6, x + cell - 3, y + cell - 3, 0xFFDDDDDD);
                    }

                    this.hit(x, Math.max(y, top), x + cell, Math.min(y + cell, bottom), () -> this.pickGalleryPhoto(rel));
                }
            }

            g.endScissor();
        } else if (this.galleryFilter == Photos.Filter.VIDEOS) {
            this.centered(g, "No videos yet", this.sx + this.sw / 2, top + 30, 0xFF9A9AA4);
            this.centeredScaled(g, "Videos you save show up here", this.sx + this.sw / 2, top + 44, 0.75F, 0xFF5E5E68);
        } else if (this.galleryFilter == Photos.Filter.SCREENSHOTS) {
            this.centered(g, "No screenshots", this.sx + this.sw / 2, top + 30, 0xFF9A9AA4);
            this.centeredScaled(g, "Press F2 in game to take one", this.sx + this.sw / 2, top + 44, 0.75F, 0xFF5E5E68);
        } else {
            this.centered(g, "No photos yet", this.sx + this.sw / 2, top + 30, 0xFF9A9AA4);
            this.button(g, this.sx + this.sw / 2 - 35, top + 46, 70, 14, "Open Camera", 0xFF2F7CF6, -1, () -> this.go(PhoneUiBase.App.CAMERA));
        }
    }

    boolean galleryPicking() {
        return this.blogPickMode || this.emojiPickMode || this.attachMode && this.chatPeer != null || this.pickFor != null;
    }

    void pickGalleryPhoto(String rel) {
        if (this.blogPickMode) {
            this.blogPickMode = false;
            this.blogPhoto = rel;
            this.goBack();
        } else if (this.emojiPickMode) {
            this.emojiPickMode = false;
            this.emojiPhoto = rel;
            this.emojiNameField.set("");
            this.go(PhoneUiBase.App.EMOJI_ADD);
            this.focused = this.emojiNameField;
        } else if (this.attachMode && this.chatPeer != null) {
            this.attachMode = false;
            ThePhoneMod.sendText(this.chatPeer, "", rel);
            this.goBack();
        } else if (this.pickFor != null) {
            this.usePhoto(rel, this.pickFor);
        } else {
            this.viewing = rel;
            this.go(PhoneUiBase.App.PHOTO);
        }
    }

    private ChatVideos.Player galleryVideo;

    void stopGalleryVideo() {
        if (this.galleryVideo != null) {
            this.galleryVideo = null;
            ChatVideos.stop();
        }
    }

    private void drawGalleryVideo(Gfx g) {
        g.fill(this.sx, this.sy + 12, this.sx + this.sw, this.sy + this.sh - 8, 0xFF000000);
        String rel = this.viewing;
        if (this.galleryVideo == null || !this.galleryVideo.file.equals(rel)) {
            this.galleryVideo = ChatVideos.playSaved(rel);
        }

        ChatVideos.Player p = this.galleryVideo;
        int top = this.header(g, "Video", true);
        int bottom = this.sy + this.sh - 32;
        int vh = bottom - top - 4;
        int vw = vh * p.w / p.h;
        if (vw > this.sw - 8) {
            vw = this.sw - 8;
            vh = vw * p.h / p.w;
        }

        int vx = this.sx + (this.sw - vw) / 2;
        int vy = top + 2 + (bottom - top - 4 - vh) / 2;
        if (p.prepare(false)) {
            g.image(p.texture.id, vx, vy, vw, vh, 0, 0, p.w, p.h, p.w, p.h);
        } else {
            Images.LiveTexture t = ChatVideos.thumb(rel);
            if (t != null) {
                g.image(t.id, vx, vy, vw, vh, 0, 0, t.width, t.height, t.width, t.height);
            }

            this.centeredScaled(g, p.failed ? "Couldn't play this video" : "Loading...", this.sx + this.sw / 2, vy + vh / 2, 0.7F, -1);
        }

        if (p.paused && p.frames != null) {
            circle(g, this.sx + this.sw / 2, vy + vh / 2, 10, -1728053248);
            Icons.centered(g, Icons.PLAY, this.sx + this.sw / 2 + 1, vy + vh / 2, 11.0F, -1);
        }

        this.hit(vx, vy, vx + vw, vy + vh, () -> p.paused = !p.paused);
        g.fill(vx, vy + vh - 1, vx + Math.round(vw * p.progress()), vy + vh, -855638017);
        if (p.frames != null) {
            int at = Math.round(p.progress() * p.seconds());
            int len = Math.max(1, Math.round(p.seconds()));
            g.textScaled(at / 60 + ":" + String.format("%02d", at % 60) + " / " + len / 60 + ":" + String.format("%02d", len % 60), vx + 3, vy + vh - 9, 0.6F, -570425345);
        }

        int bw = (this.sw - 15) / 2;
        int by = this.sy + this.sh - 28;
        this.button(g, this.sx + 5, by, bw, 16, "Edit", p.clip == null ? 0xFF3A3A42 : 0xFF2F7CF6, -1, () -> {
            if (p.clip != null) {
                Clip c = p.clip;
                this.stopGalleryVideo();
                this.openEditor(c);
            }
        });
        this.button(g, this.sx + 10 + bw, by, bw, 16, this.confirmDelete ? "Sure?" : "Delete", this.confirmDelete ? 0xFFFF3B30 : 0xFF3A3A42, -1, () -> {
            if (!this.confirmDelete) {
                this.confirmDelete = true;
            } else {
                this.stopGalleryVideo();
                Photos.delete(rel);
                this.viewing = null;
                this.goBack();
            }
        });
    }

    void drawPhoto(Gfx g) {
        if (this.viewing != null && ChatVideos.isVideoFile(this.viewing)) {
            this.drawGalleryVideo(g);
            return;
        }

        g.fill(this.sx, this.sy + 12, this.sx + this.sw, this.sy + this.sh - 8, 0xFF000000);
        this.header(g, "", true);
        if (this.viewing != null) {
            int top = this.sy + 32;
            int bottom = this.sy + this.sh - 34;
            Images.LiveTexture t = Photos.texture(this.viewing, 512);
            if (t != null) {
                float s = Math.min((float)this.sw / t.width, (float)(bottom - top) / t.height);
                int w = Math.round(t.width * s);
                int h = Math.round(t.height * s);
                g.image(t.id, this.sx + (this.sw - w) / 2, top + (bottom - top - h) / 2, w, h, 0, 0, t.width, t.height, t.width, t.height);
            } else {
                this.centered(g, Photos.waiting(this.viewing), this.sx + this.sw / 2, (top + bottom) / 2, 0xFF9A9AA4);
            }

            int bw = (this.sw - 15) / 2;
            String photo = this.viewing;
            if (t != null) {
                int iw = Math.round(t.width * Math.min((float)this.sw / t.width, (float)(bottom - top) / t.height));
                int ih = Math.round(t.height * Math.min((float)this.sw / t.width, (float)(bottom - top) / t.height));
                this.hit(this.sx + (this.sw - iw) / 2, top + (bottom - top - ih) / 2, this.sx + (this.sw + iw) / 2, top + (bottom + ih - top) / 2, () -> {
                    this.photoFull = true;
                    this.closeFullReturns = false;
                });
            }

            if (this.pickFor != null) {
                String what = this.pickFor;
                this.button(
                    g,
                    this.sx + 5,
                    this.sy + this.sh - 28,
                    this.sw - 10,
                    16,
                    what.equals("avatar") ? "Use as profile picture" : "Use as wallpaper",
                    0xFF2F7CF6,
                    -1,
                    () -> this.usePhoto(photo, what)
                );
            } else {
                this.iconButton(g, Icons.PERSON, this.sx + this.sw - 24, this.sy + 23, 9, -1, () -> this.usePhoto(photo, "avatar"));
                this.iconButton(g, Icons.PHOTOS, this.sx + this.sw - 9, this.sy + 23, 9, -1, () -> this.usePhoto(photo, "wallpaper"));
                this.button(g, this.sx + 5, this.sy + this.sh - 28, bw, 16, "Send", 0xFF2F7CF6, -1, () -> {
                    this.photoToSend = photo;
                    this.go(PhoneUiBase.App.CONTACTS);
                });
                if (Photos.isScreenshot(photo)) {
                    roundRect(g, this.sx + 10 + bw, this.sy + this.sh - 28, bw, 16, 6, 0xFF26262C);
                    this.centeredScaled(g, "Screenshot", this.sx + 10 + bw + bw / 2, this.sy + this.sh - 23, 0.75F, 0xFF9A9AA4);
                } else {
                    this.button(
                        g,
                        this.sx + 10 + bw,
                        this.sy + this.sh - 28,
                        bw,
                        16,
                        this.confirmDelete ? "Sure?" : "Delete",
                        this.confirmDelete ? 0xFFFF3B30 : 0xFF3A3A42,
                        -1,
                        () -> {
                            if (!this.confirmDelete) {
                                this.confirmDelete = true;
                            } else {
                                Photos.delete(photo);
                                this.viewing = null;
                                this.goBack();
                            }
                        }
                    );
                }
            }
        }
    }

    void usePhoto(String photo, String what) {
        this.pickFor = null;
        this.toast(what.equals("avatar") ? "Setting your picture..." : "Setting the wallpaper...");
        Photos.async(() -> {
            try {
                BufferedImage img = Images.read(Photos.resolve(photo));
                if (what.equals("avatar")) {
                    Avatars.setMine(img);
                } else {
                    Wallpaper.set(img);
                }

                Wallpaper.toastLater(what.equals("avatar") ? "Profile picture updated" : "Wallpaper set");
            } catch (Exception e) {
                Wallpaper.toastLater("Couldn't use that photo");
            }
        });
        if (this.back.contains(PhoneUiBase.App.PROFILE)) {
            while (!this.back.isEmpty() && this.back.peek() != PhoneUiBase.App.PROFILE) {
                this.back.pop();
            }

            this.goBack();
        }
    }

    void drawFullPhoto(Gfx g) {
        this.sx = 0;
        this.sy = 0;
        this.sw = g.width();
        this.sh = g.height();
        g.fill(0, 0, this.sw, this.sh, -268435456);
        Images.LiveTexture t = Photos.texture(this.viewing, 1600);
        if (t == null) {
            t = Photos.texture(this.viewing, 512);
        }

        int m = 14;
        if (t != null) {
            float s = Math.min((float)(this.sw - 2 * m) / t.width, (float)(this.sh - 2 * m - 14) / t.height);
            int w = Math.round(t.width * s);
            int h = Math.round(t.height * s);
            g.image(t.id, (this.sw - w) / 2, m + (this.sh - 2 * m - 14 - h) / 2, w, h, 0, 0, t.width, t.height, t.width, t.height);
        } else {
            this.centered(g, Photos.waiting(this.viewing), this.sw / 2, this.sh / 2 - 4, 0xFF9A9AA4);
        }

        this.hit(0, 0, this.sw, this.sh, this::closeFullPhoto);
        String photo = this.viewing;
        this.centeredScaled(g, "Click anywhere to close", this.sw / 2, this.sh - 14, 0.75F, 0xFF9A9AA4);
        this.button(g, this.sw - 62, this.sh - 20, 52, 14, "Send", 0xFF2F7CF6, -1, () -> {
            this.photoFull = false;
            this.photoToSend = photo;
            this.go(PhoneUiBase.App.CONTACTS);
        });
        this.iconButton(g, Icons.CLOSE, this.sw - 14, 14, 10, -1, this::closeFullPhoto);
        this.drawToast(g);
    }

    private void closeFullPhoto() {
        this.photoFull = false;
        if (this.closeFullReturns) {
            this.closeFullReturns = false;
            this.goBack();
        }
    }

    public void debugFullPhoto(String photo) {
        this.viewing = photo;
        this.go(PhoneUiBase.App.PHOTO);
        this.photoFull = true;
    }
}
