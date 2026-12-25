package dev.thephonemod.video;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

public final class Avi {
    private Avi() {
    }

    public static byte[] toMp4(Path file) throws Exception {
        byte[] all = Files.readAllBytes(file);
        ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
        if (all.length < 224 || b.getInt(0) != 0x46464952) {
            throw new IOException("not a video");
        }

        int movi = -1;

        for (int i = 12; i + 4 <= Math.min(all.length, 8192); i++) {
            if (all[i] == 'm' && all[i + 1] == 'o' && all[i + 2] == 'v' && all[i + 3] == 'i') {
                movi = i;
                break;
            }
        }

        if (movi < 8) {
            throw new IOException("not a video");
        }

        List<int[]> pictures = new ArrayList<>();
        List<int[]> sounds = new ArrayList<>();
        long end = Math.min(all.length, movi + Integer.toUnsignedLong(b.getInt(movi - 4)));
        int soundBytes = 0;

        for (int pos = movi + 4; pos + 8L <= end; ) {
            int size = b.getInt(pos + 4);
            if (size < 0 || pos + 8L + size > all.length) {
                break;
            }

            if (all[pos + 2] == 'd' && all[pos + 3] == 'c') {
                pictures.add(new int[]{pos + 8, size});
            } else if (all[pos + 2] == 'w' && all[pos + 3] == 'b') {
                sounds.add(new int[]{pos + 8, size});
                soundBytes += size;
            }

            pos += 8 + size + (size & 1);
        }

        if (pictures.isEmpty()) {
            throw new IOException("no pictures in it");
        }

        short[] pcm = null;
        if (soundBytes > 1) {
            pcm = new short[soundBytes / 2];
            int at = 0;

            for (int[] s : sounds) {
                for (int i = 0; i + 1 < s[1] && at < pcm.length; i += 2) {
                    pcm[at++] = b.getShort(s[0] + i);
                }
            }
        }

        int perFrame = b.getInt(32);
        double from = perFrame > 0 ? 1_000_000.0 / perFrame : 30.0;
        Clip.Spec spec = Clip.BIG;
        int frames = Math.max(1, Math.min(spec.maxFrames(), (int)Math.round(pictures.size() / from * spec.fps())));
        List<int[]> shown = new AbstractList<>() {
            private int had = -1;
            private int[] px;

            @Override
            public synchronized int[] get(int i) {
                int n = Math.min(pictures.size() - 1, (int)(i / (double)spec.fps() * from));
                if (n != this.had) {
                    int[] at = pictures.get(n);

                    try {
                        BufferedImage img = ImageIO.read(new ByteArrayInputStream(all, at[0], at[1]));
                        this.px = Clip.fit(img, spec.w(), spec.h());
                        this.had = n;
                    } catch (IOException | RuntimeException e) {
                        if (this.px == null) {
                            this.px = new int[spec.w() * spec.h()];
                        }
                    }
                }

                return this.px.clone();
            }

            @Override
            public int size() {
                return frames;
            }
        };
        return Mp4.withPcm(new Clip(shown, spec.w(), spec.h(), spec.fps()), pcm, null);
    }
}
