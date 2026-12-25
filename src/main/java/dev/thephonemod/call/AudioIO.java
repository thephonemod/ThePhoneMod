package dev.thephonemod.call;

import dev.thephonemod.Config;
import dev.thephonemod.ThePhoneMod;
import dev.thephonemod.proto.Proto;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import javax.sound.sampled.DataLine.Info;

public final class AudioIO {
    private static final int RATE = 48000;
    private static final int FRAME = 960;
    private static final AudioFormat FORMAT_48K = new AudioFormat(48000.0F, 16, 1, true, false);
    private static final AudioFormat FORMAT_16K = new AudioFormat(16000.0F, 16, 1, true, false);
    private static volatile long callId;
    private static volatile boolean running;
    private static final Map<UUID, JitterBuffer> incoming = new ConcurrentHashMap<>();
    private static final Map<UUID, ArrayBlockingQueue<short[]>> nearby = new ConcurrentHashMap<>();
    public static volatile boolean muted;
    public static volatile boolean deafened;
    private static boolean mutedBeforeDeafen;
    public static volatile String micError = null;
    public static volatile String speakerError = null;
    public static volatile boolean transmitting;
    public static volatile float localLevel;
    public static volatile float remoteLevel;
    private static volatile Thread capThread;
    private static volatile long lastMicFrame;
    public static volatile int nearbyAccepted;
    public static volatile int nearbyMixed;
    private static volatile int micGeneration;
    public static volatile float rawLevel;
    public static volatile boolean testVoice;
    private static volatile long testKeepAlive;
    private static volatile boolean testRunning;
    private static volatile List<String> micNames = List.of();

    public static void setDeafened(boolean on) {
        if (on != deafened) {
            if (on) {
                mutedBeforeDeafen = muted;
                muted = true;
            } else {
                muted = mutedBeforeDeafen;
            }

            deafened = on;
        }
    }

    private AudioIO() {
    }

    public static boolean isRunning() {
        return running;
    }

    public static void start(long id) {
        stop();
        callId = id;
        running = true;
        micError = null;
        speakerError = null;
        incoming.clear();
        nearby.clear();
        startCapture();
        Thread play = new Thread(AudioIO::playLoop, "The Phone Mod speaker");
        play.setDaemon(true);
        play.setPriority(10);
        play.start();
    }

    private static void startCapture() {
        lastMicFrame = System.currentTimeMillis();
        Thread cap = new Thread(AudioIO::captureLoop, "The Phone Mod mic");
        cap.setDaemon(true);
        cap.setPriority(10);
        capThread = cap;
        cap.start();
    }

    public static void onRefocus() {
        if (running) {
            micGeneration++;
            watchdog();
        }
    }

    public static void watchdog() {
        if (running) {
            Thread t = capThread;
            long quiet = System.currentTimeMillis() - lastMicFrame;
            if (t != null && t.isAlive()) {
                if (quiet > 3000L) {
                    lastMicFrame = System.currentTimeMillis();
                    micGeneration++;
                }
            } else if (quiet > 2000L) {
                startCapture();
            }
        }
    }

    public static void stop() {
        running = false;
        transmitting = false;
        callId = 0L;
        remoteLevel = 0.0F;
        localLevel = 0.0F;
    }

    public static void onNearbyVoice(UUID speaker, short[] pcm48, float gain) {
        if (running && !muted && Config.nearbyVoices && pcm48 != null && !(gain <= 0.0F)) {
            if (!ThePhoneMod.calls.participants().containsKey(speaker)) {
                nearbyAccepted++;
                ArrayBlockingQueue<short[]> q = nearby.computeIfAbsent(speaker, k -> new ArrayBlockingQueue<>(6));

                while (!q.offer(NearbyMix.scaled(pcm48, gain))) {
                    q.poll();
                }
            }
        }
    }

    private static boolean mixNearby(short[] into) {
        boolean any = false;

        for (ArrayBlockingQueue<short[]> q : nearby.values()) {
            short[] f = q.poll();
            if (f != null) {
                NearbyMix.addInto(into, f);
                nearbyMixed++;
                any = true;
            }
        }

        return any;
    }

    public static void onRemoteAudio(long id, UUID from, byte[] packet) {
        if (running && id == callId && packet.length >= 2 && packet.length <= 1500) {
            if (ThePhoneMod.calls.participants().containsKey(from) && !ThePhoneMod.data.blocked.containsKey(from)) {
                incoming.computeIfAbsent(from, k -> new JitterBuffer()).push(packet);
            }
        }
    }

    public static String debugStats() {
        StringBuilder sb = new StringBuilder();
        incoming.forEach(
            (id, jb) -> sb.append(ThePhoneMod.calls.nameOf(id))
                .append(": buffer ")
                .append(jb.target() * 20)
                .append(" ms, lost ")
                .append(jb.lost)
                .append(", rebuilt ")
                .append(jb.recovered)
                .append(", gaps ")
                .append(jb.underruns)
                .append(", volume ")
                .append(Math.round(Config.playerVolume(id) * 100.0F))
                .append("%; ")
        );
        return sb.toString() + "speaker " + (speakerError == null ? "ok" : speakerError) + ", mic " + (micError == null ? "ok" : micError);
    }

    public static List<String> microphones() {
        return micNames;
    }

    public static void refreshMicrophones() {
        Thread t = new Thread(() -> {
            List<String> names = new ArrayList<>();
            Info want = new Info(TargetDataLine.class, FORMAT_16K);

            for (javax.sound.sampled.Mixer.Info info : AudioSystem.getMixerInfo()) {
                String n = info.getName();
                if (!n.startsWith("Default Audio Device") && !n.startsWith("Primary Sound Capture") && !n.startsWith("Port ")) {
                    try {
                        if (AudioSystem.getMixer(info).isLineSupported(want) && !names.contains(n)) {
                            names.add(n);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            micNames = List.copyOf(names);
        }, "The Phone Mod mic scan");
        t.setDaemon(true);
        t.start();
    }

    public static void selectMicrophone(String name) {
        Config.micDevice = name == null ? "" : name;
        Config.save();
        micGeneration++;
        micError = null;
    }

    public static boolean chosenMicMissing() {
        String want = Config.micDevice;
        return !want.isEmpty() && !micNames.isEmpty() && !micNames.contains(want);
    }

    public static TargetDataLine openMic48() throws Exception {
        TargetDataLine line = openMic(FORMAT_48K);
        line.open(FORMAT_48K, 15360);
        line.start();
        return line;
    }

    private static TargetDataLine openMic(AudioFormat fmt) throws Exception {
        Info info = new Info(TargetDataLine.class, fmt);
        String want = Config.micDevice;
        if (!want.isEmpty()) {
            for (javax.sound.sampled.Mixer.Info m : AudioSystem.getMixerInfo()) {
                if (m.getName().equals(want)) {
                    Mixer mixer = AudioSystem.getMixer(m);
                    if (mixer.isLineSupported(info)) {
                        return (TargetDataLine)mixer.getLine(info);
                    }
                }
            }

            ThePhoneMod.LOG.info("The Phone Mod: microphone '{}' not found, using the system default", want);
        }

        return (TargetDataLine)AudioSystem.getLine(info);
    }

    public static void micTestKeepAlive() {
        testKeepAlive = System.currentTimeMillis();
        if (!running && !testRunning) {
            testRunning = true;
            Thread t = new Thread(AudioIO::micTestLoop, "The Phone Mod mic test");
            t.setDaemon(true);
            t.start();
        }
    }

    private static void micTestLoop() {
        TargetDataLine line = null;

        try {
            while (System.currentTimeMillis() - testKeepAlive < 600L && !running) {
                int generation = micGeneration;
                line = openMic(FORMAT_48K);
                line.open(FORMAT_48K, 11520);
                line.start();
                micError = null;
                byte[] buf = new byte[1920];
                short[] pcm = new short[960];
                NoiseGate gate = new NoiseGate(48000);

                while (System.currentTimeMillis() - testKeepAlive < 600L && !running && generation == micGeneration) {
                    int read = 0;

                    while (read < buf.length) {
                        read += Math.max(0, line.read(buf, read, buf.length - read));
                    }

                    for (int i = 0; i < 960; i++) {
                        pcm[i] = (short)(buf[2 * i] & 0xFF | buf[2 * i + 1] << 8);
                    }

                    rawLevel = level(pcm);
                    testVoice = gate.process(pcm, Config.noiseSuppression);
                }

                line.close();
                line = null;
            }
        } catch (Exception e) {
            micError = "Microphone unavailable";
            ThePhoneMod.LOG.warn("The Phone Mod mic test could not open the microphone", e);
        } finally {
            if (line != null) {
                line.close();
            }

            rawLevel = 0.0F;
            testVoice = false;
            testRunning = false;
        }
    }

    private static void captureLoop() {
        long myCall = callId;
        int failures = 0;
        VoiceCodec.Encoder encoder = new VoiceCodec.Encoder();
        NoiseGate gate = new NoiseGate(48000);
        boolean wasSending = false;

        while (running && callId == myCall) {
            TargetDataLine line = null;

            try {
                boolean native48 = true;
                int generation = micGeneration;

                try {
                    line = openMic(FORMAT_48K);
                    line.open(FORMAT_48K, 11520);
                } catch (Exception e) {
                    if (line != null) {
                        line.close();
                    }

                    native48 = false;
                    line = openMic(FORMAT_16K);
                    line.open(FORMAT_16K, 3840);
                }

                line.start();
                micError = null;
                int inSamples = native48 ? 960 : 320;
                byte[] buf = new byte[inSamples * 2];
                short[] in = new short[inSamples];
                short[] pcm = new short[960];
                short last = 0;
                long frameStart = System.nanoTime();

                while (running && callId == myCall && generation == micGeneration) {
                    int read = 0;

                    while (read < buf.length && running && generation == micGeneration) {
                        int n = line.read(buf, read, buf.length - read);
                        if (n <= 0 && System.nanoTime() - frameStart > 2000000000L) {
                            throw new IllegalStateException("microphone stopped delivering audio");
                        }

                        read += Math.max(0, n);
                    }

                    if (read < buf.length) {
                        break;
                    }

                    frameStart = System.nanoTime();
                    lastMicFrame = System.currentTimeMillis();
                    failures = 0;

                    for (int i = 0; i < inSamples; i++) {
                        in[i] = (short)(buf[2 * i] & 0xFF | buf[2 * i + 1] << 8);
                    }

                    if (native48) {
                        System.arraycopy(in, 0, pcm, 0, 960);
                    } else {
                        last = upsample3(in, pcm, last);
                    }

                    rawLevel = level(pcm);
                    if (muted) {
                        localLevel = 0.0F;
                        transmitting = false;
                        if (wasSending) {
                            ThePhoneMod.relay.send((byte)8, Proto.w().l(myCall).b(encoder.endMarker()).done());
                        }

                        wasSending = false;
                    } else {
                        boolean voice = gate.process(pcm, Config.noiseSuppression);
                        transmitting = voice;
                        testVoice = voice;
                        localLevel = voice ? level(pcm) : 0.0F;
                        if (!voice) {
                            Arrays.fill(pcm, (short)0);
                        }

                        boolean others = mixNearby(pcm);
                        if (!voice && !others) {
                            if (wasSending) {
                                ThePhoneMod.relay.send((byte)8, Proto.w().l(myCall).b(encoder.endMarker()).done());
                            }

                            wasSending = false;
                        } else {
                            wasSending = true;
                            ThePhoneMod.relay.send((byte)8, Proto.w().l(myCall).b(encoder.encode(pcm)).done());
                        }
                    }
                }
            } catch (Exception e) {
                failures++;
                transmitting = false;
                localLevel = 0.0F;
                micError = "Microphone unavailable";
                if (failures == 1 || failures % 20 == 0) {
                    ThePhoneMod.LOG.warn("The Phone Mod lost the microphone, retrying (" + failures + ")", e);
                }

                lastMicFrame = System.currentTimeMillis();
                sleep(Math.min(5000L, 500L * failures));
            } finally {
                if (line != null) {
                    line.close();
                }
            }
        }
    }

    static short upsample3(short[] in, short[] out, short prev) {
        for (int i = 0; i < in.length; i++) {
            int a = i == 0 ? prev : in[i - 1];
            int b = in[i];
            out[3 * i] = (short)((2 * a + b) / 3);
            out[3 * i + 1] = (short)((a + 2 * b) / 3);
            out[3 * i + 2] = (short)b;
        }

        return in[in.length - 1];
    }

    private static void playLoop() {
        long myCall = callId;
        int failures = 0;
        float[] mix = new float[960];
        byte[] out = new byte[1920];

        while (running && callId == myCall) {
            SourceDataLine line = null;

            try {
                line = AudioSystem.getSourceDataLine(FORMAT_48K);
                line.open(FORMAT_48K, 7680);
                line.start();

                for (speakerError = null; running && callId == myCall; failures = 0) {
                    Arrays.fill(mix, 0.0F);
                    float loudest = 0.0F;

                    for (Entry<UUID, JitterBuffer> e : incoming.entrySet()) {
                        UUID who = e.getKey();
                        short[] pcm = e.getValue().next();
                        if (pcm == null) {
                            ThePhoneMod.calls.noteSound(who, 0.0F);
                        } else {
                            float lvl = level(pcm);
                            ThePhoneMod.calls.noteSound(who, lvl);
                            float vol = Config.playerVolume(who);
                            loudest = Math.max(loudest, lvl * Math.min(1.0F, vol));
                            if (!(vol <= 0.0F) && !deafened) {
                                for (int i = 0; i < 960; i++) {
                                    mix[i] += pcm[i] * vol;
                                }
                            }
                        }
                    }

                    remoteLevel = Math.max(remoteLevel * 0.8F, loudest);
                    float master = Config.callVolume;

                    for (int i = 0; i < 960; i++) {
                        int v = Math.round(softLimit(mix[i] * master / 32768.0F) * 32767.0F);
                        out[2 * i] = (byte)v;
                        out[2 * i + 1] = (byte)(v >> 8);
                    }

                    line.write(out, 0, out.length);
                }
            } catch (Exception e) {
                failures++;
                speakerError = "Speaker unavailable";
                if (failures == 1 || failures % 20 == 0) {
                    ThePhoneMod.LOG.warn("The Phone Mod lost the speaker, retrying (" + failures + ")", e);
                }

                sleep(Math.min(5000L, 500L * failures));
            } finally {
                if (line != null) {
                    line.stop();
                    line.close();
                }
            }
        }
    }

    static float softLimit(float x) {
        float a = Math.abs(x);
        if (a <= 0.7F) {
            return x;
        }

        float y = 0.7F + 0.3F * (float)Math.tanh((a - 0.7F) / 0.3F);
        return Math.copySign(y, x);
    }

    private static float level(short[] pcm) {
        long sum = 0L;

        for (short s : pcm) {
            sum += (long)s * s;
        }

        double rms = Math.sqrt((double)sum / pcm.length) / 32768.0;
        return (float)Math.min(1.0, rms * 6.0);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }
}
