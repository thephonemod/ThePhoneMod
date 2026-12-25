package dev.thephonemod.games;

import dev.thephonemod.proto.Proto;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Rhythm {
    public static final int LANES = 4;
    public static final int RATE = 44100;
    public static final double PERFECT = 0.04;
    public static final double GREAT = 0.08;
    public static final double GOOD = 0.12;
    public static final double EARLY_MISS = 0.16;
    public static final int NONE = 0;
    public static final int J_PERFECT = 1;
    public static final int J_GREAT = 2;
    public static final int J_GOOD = 3;
    public static final int J_MISS = 4;
    public static final String[] JUDGE_NAMES = new String[]{"", "Perfect", "Great", "Good", "Miss"};
    public static final String[] DIFFICULTIES = new String[]{"Easy", "Easy+", "Normal", "Normal+", "Hard", "Hard+", "Expert", "Insane"};
    public static final List<Song> SONGS = List.of(
        new Song("sunrise", "Pixel Sunrise", "Bright", 96, 1101L, 1, false, 60, 0),
        new Song("lanterns", "Paper Lanterns", "Calm", 108, 2302L, 2, false, 62, 1),
        new Song("redstone", "Redstone Rush", "Bouncy", 124, 3703L, 3, false, 57, 2),
        new Song("caves", "Crystal Caves", "Moody", 132, 4104L, 4, true, 57, 3),
        new Song("islands", "Sky Islands", "Soaring", 144, 5305L, 5, false, 64, 0),
        new Song("nether", "Nether Drive", "Fierce", 152, 6706L, 6, true, 52, 1),
        new Song("midnight", "Midnight Mining", "Driving", 166, 7107L, 7, true, 55, 2),
        new Song("overclock", "Overclocked", "Frantic", 180, 8908L, 8, true, 59, 3)
    );
    public static final int LEAD = 0;
    public static final int BASS = 1;
    public static final int ARP = 2;
    public static final int KICK = 3;
    public static final int SNARE = 4;
    public static final int HAT = 5;
    public static final int CRASH = 6;
    private static final int[] MAJOR = new int[]{0, 2, 4, 5, 7, 9, 11};
    private static final int[] MINOR = new int[]{0, 2, 3, 5, 7, 8, 10};
    private static final int[][] PROGRESSIONS = new int[][]{{0, 4, 5, 3}, {0, 5, 3, 4}, {5, 3, 0, 4}, {0, 3, 0, 4}};
    private static final int[][] QUARTER = new int[][]{{0, 4}};
    private static final int[][] EIGHTHS = new int[][]{{0, 2}, {2, 2}};
    private static final int[][] SIXTEENTHS = new int[][]{{0, 1}, {1, 1}, {2, 1}, {3, 1}};
    private static final int[][] E_SS = new int[][]{{0, 2}, {2, 1}, {3, 1}};
    private static final int[][] SS_E = new int[][]{{0, 1}, {1, 1}, {2, 2}};
    private static final int[][] OFF = new int[][]{{2, 2}};
    private static final int[][] REST = new int[0][];
    private static final int[][] HALF = new int[][]{{0, 8}};
    private static final int[][] DOTTED = new int[][]{{0, 3}, {3, 1}};

    private Rhythm() {
    }

    public static Song song(String id) {
        for (Song s : SONGS) {
            if (s.id().equals(id)) {
                return s;
            }
        }

        return null;
    }

    static String form(Song s) {
        return s.bpm() < 130 ? "IIAAAAAAAABBBBBBBBAAAAAAAAOO" : "IIAAAAAAAABBBBBBBBAAAAAAAACCCCBBBBBBBBOO";
    }

    static int midi(Song s, int degree) {
        int[] scale = s.minor() ? MINOR : MAJOR;
        return s.root() + scale[Math.floorMod(degree, 7)] + 12 * Math.floorDiv(degree, 7);
    }

    private static int[][][] beatPool(int level) {
        if (level <= 2) {
            return new int[][][]{QUARTER, QUARTER, QUARTER, HALF, HALF, REST, EIGHTHS};
        } else if (level <= 4) {
            return new int[][][]{QUARTER, EIGHTHS, EIGHTHS, OFF, HALF, DOTTED, QUARTER, REST};
        } else {
            return level <= 6
                ? new int[][][]{EIGHTHS, EIGHTHS, E_SS, SS_E, QUARTER, DOTTED, OFF, HALF, SIXTEENTHS}
                : new int[][][]{SIXTEENTHS, E_SS, SS_E, EIGHTHS, SIXTEENTHS, DOTTED, HALF, E_SS};
        }
    }

    private static List<int[]> motif(Song s, Random r) {
        int[][][] pool = beatPool(s.level());
        List<int[]> notes = new ArrayList<>();
        int beat = 0;

        while (beat < 8) {
            int[][] p = pool[r.nextInt(pool.length)];
            if (p == HALF && (beat % 2 == 1 || beat >= 7)) {
                p = QUARTER;
            }

            if (beat == 0 && p == REST) {
                p = QUARTER;
            }

            if (beat == 7) {
                p = QUARTER;
            }

            for (int[] n : p) {
                int step = r.nextInt(10) < 7 ? r.nextInt(5) - 2 : (r.nextBoolean() ? 1 : -1) * (3 + r.nextInt(2));
                notes.add(new int[]{beat * 4 + n[0], n[1], step});
            }

            beat += p == HALF ? 2 : 1;
        }

        return notes;
    }

    public static List<Ev> compose(Song s) {
        new Random(s.seed());
        String form = form(s);
        double beatLen = 60.0 / s.bpm();
        double six = beatLen / 4.0;
        double bar = beatLen * 4.0;
        double lead = 2.0;
        int[] prog = PROGRESSIONS[s.progression() % PROGRESSIONS.length];
        Map<Character, List<int[]>> motifs = new HashMap<>();

        for (char c : new char[]{'A', 'B', 'C'}) {
            motifs.put(c, motif(s, new Random(s.seed() * 31L + c)));
        }

        List<Ev> out = new ArrayList<>();
        int contour = 0;

        for (int b = 0; b < form.length(); b++) {
            char sec = form.charAt(b);
            double t0 = lead + b * bar;
            int chordIdx = sec == 'B' ? (b + 2) % 4 : (sec == 'C' ? new int[]{3, 4, 5, 4}[b % 4] : b % 4);
            int chord = sec == 'C' ? chordIdx : prog[chordIdx];
            int barInSec = 0;

            for (int k = b - 1; k >= 0 && form.charAt(k) == sec; k--) {
                barInSec++;
            }

            boolean lastBar = b + 1 >= form.length() || form.charAt(b + 1) != sec;

            for (int beat = 0; beat < 4; beat++) {
                double bt = t0 + beat * beatLen;
                boolean busy = sec == 'B' || s.bpm() >= 150 && sec != 'I';
                if (beat % 2 == 0 || busy) {
                    out.add(new Ev(bt, 0.15, 0, 3, beat % 2 == 0 ? 1.0F : 0.7F, sec));
                }

                if (beat % 2 == 1 && sec != 'I') {
                    out.add(new Ev(bt, 0.12, 0, 4, 1.0F, sec));
                }

                for (int h = 0; h < (s.level() >= 5 && sec == 'B' ? 4 : 2); h++) {
                    double ht = bt + h * beatLen / (s.level() >= 5 && sec == 'B' ? 4 : 2);
                    out.add(new Ev(ht, 0.04, 0, 5, h % 2 == 0 ? 0.8F : 0.5F, sec));
                }
            }

            if (barInSec == 0 && (sec == 'A' || sec == 'B')) {
                out.add(new Ev(t0, 1.2, 0, 6, 1.0F, sec));
            }

            int root = midi(s, chord) - 24;

            while (root < 33) {
                root += 12;
            }

            for (int e = 0; e < 8; e++) {
                if (s.level() >= 4 || e % 2 != 1) {
                    int note = e % 4 == 3 && s.level() >= 4 ? root + 7 : root;
                    out.add(new Ev(t0 + e * beatLen / 2.0, beatLen / (s.level() < 4 ? 1.1 : 2.2), note, 1, e % 2 == 0 ? 1.0F : 0.75F, sec));
                }
            }

            if (sec == 'B' || sec == 'C') {
                int[] tones = new int[]{midi(s, chord) + 12, midi(s, chord + 2) + 12, midi(s, chord + 4) + 12, midi(s, chord + 7) + 12};

                for (int k = 0; k < 16; k++) {
                    int pat = sec == 'C' ? k % 4 : new int[]{0, 1, 2, 3, 2, 1}[k % 6];
                    out.add(new Ev(t0 + k * six, six * 0.9, tones[pat], 2, 0.8F, sec));
                }
            }

            if (sec == 'O' && lastBar) {
                out.add(new Ev(t0 + bar, 1.6, 0, 6, 1.0F, sec));
            }

            if (sec == 'O') {
                if (barInSec == 0) {
                    out.add(new Ev(t0, bar * 1.5, midi(s, 7), 0, 1.0F, sec));
                }
            } else if (sec != 'I') {
                List<int[]> m = motifs.get(sec);
                int half = b % 2;
                if (barInSec % 2 == 0) {
                    contour = 0;
                }

                for (int i = 0; i < m.size(); i++) {
                    int[] n = m.get(i);
                    if (n[0] / 16 == half) {
                        int pos = n[0] % 16;
                        contour = Math.max(-3, Math.min(6, contour + n[2]));
                        int degree = chord + 7 + contour;
                        boolean strong = pos % 4 == 0;
                        if (strong) {
                            degree = nearestChordTone(chord, degree);
                        }

                        int len = n[1];
                        boolean last = lastBar && i == m.size() - 1;
                        if (last) {
                            degree = chord + 7;
                            len = Math.max(len, 8);
                        }

                        if (barInSec >= 4 && !strong && (n[0] * 7 + barInSec) % 5 == 0) {
                            degree++;
                        }

                        out.add(new Ev(t0 + pos * six, Math.min(len, 16 - pos) * six * 0.92, midi(s, degree), 0, strong ? 1.0F : 0.85F, sec));
                    }
                }
            }
        }

        out.sort((a, b) -> a.t() != b.t() ? Double.compare(a.t(), b.t()) : Integer.compare(a.voice(), b.voice()));
        return out;
    }

    private static int nearestChordTone(int chord, int degree) {
        int best = degree;
        int bestD = 99;

        for (int k = -2; k <= 2; k++) {
            for (int tone : new int[]{0, 2, 4}) {
                int d = chord + tone + 7 * k;
                if (Math.abs(d - degree) < bestD) {
                    bestD = Math.abs(d - degree);
                    best = d;
                }
            }
        }

        return best;
    }

    public static double length(Song s) {
        return 2.0 + form(s).length() * 240.0 / s.bpm() + 2.0;
    }

    public static short[] render(Song s) {
        List<Ev> evs = compose(s);
        int total = (int)(length(s) * 44100.0);
        float[] mix = new float[total];
        long noise = s.seed() * -7046029254386353131L + 1L;

        for (Ev e : evs) {
            int start = (int)(e.t() * 44100.0);
            double f = 440.0 * Math.pow(2.0, (e.midi() - 69) / 12.0);
            switch (e.voice()) {
                case 0: {
                    tone(mix, start, e.dur(), f, 0.25, 0.16F * e.vel(), 0.005, 0.09, 0.6F, 0.07, true);
                    break;
                }
                case 1: {
                    tri(mix, start, e.dur(), f, 0.24F * e.vel());
                    break;
                }
                case 2: {
                    tone(mix, start, e.dur(), f, 0.125, 0.05F * e.vel(), 0.002, 0.05, 0.3F, 0.03, false);
                    break;
                }
                case 3: {
                    double ph = 0.0;
                    int n = 7938;

                    for (int i = 0; i < n && start + i < total; i++) {
                        double t = i / 44100.0;
                        ph += (Math.PI * 2) * (45.0 + 110.0 * Math.exp(-t * 28.0)) / 44100.0;
                        mix[start + i] = mix[start + i] + (float)(Math.sin(ph) * Math.exp(-t * 14.0) * 0.55 * e.vel());
                    }
                    break;
                }
                case 4:
                case 5:
                case 6: {
                    double decay = e.voice() == 4 ? 18.0 : (e.voice() == 5 ? 90.0 : 3.2);
                    float amp = e.voice() == 4 ? 0.2F : (e.voice() == 5 ? 0.06F : 0.07F);
                    int n = (int)((e.voice() == 6 ? 1.4 : 0.2) * 44100.0);
                    float prev = 0.0F;

                    for (int i = 0; i < n && start + i < total; i++) {
                        noise ^= noise << 13;
                        noise ^= noise >>> 7;
                        noise ^= noise << 17;
                        float w = (float)(noise >>> 40) / 1.6777216E7F * 2.0F - 1.0F;
                        float hp = e.voice() == 4 ? w : w - prev;
                        prev = w;
                        double t = i / 44100.0;
                        float v = (float)(hp * Math.exp(-t * decay) * amp * e.vel());
                        if (e.voice() == 4) {
                            v += (float)(Math.sin(1193.8052083641214 * t) * Math.exp(-t * 30.0) * 0.12);
                        }

                        mix[start + i] = mix[start + i] + v;
                    }
            }
            }
        }

        short[] pcm = new short[total];

        for (int i = 0; i < total; i++) {
            float x = mix[i] * 1.1F;
            x /= 1.0F + Math.abs(x) * 0.6F;
            pcm[i] = (short)Math.max(0xFFFF8001, Math.min(32767, Math.round(x * 32767.0F)));
        }

        return pcm;
    }

    private static void tone(
        float[] mix, int start, double dur, double f, double duty, float amp, double attack, double decay, float sustain, double release, boolean vibrato
    ) {
        int n = (int)((dur + release) * 44100.0);
        double ph = 0.0;

        for (int i = 0; i < n && start + i < mix.length; i++) {
            double t = i / 44100.0;
            double ff = vibrato && t > 0.25 ? f * (1.0 + 0.006 * Math.sin((Math.PI * 11) * t)) : f;
            ph += ff / 44100.0;
            ph -= Math.floor(ph);
            double env = t < attack ? t / attack : (t < attack + decay ? 1.0 - (1.0F - sustain) * (t - attack) / decay : sustain);
            if (t > dur) {
                env *= Math.max(0.0, 1.0 - (t - dur) / release);
            }

            mix[start + i] = mix[start + i] + (float)((ph < duty ? 1 : -1) * env * amp);
        }
    }

    private static void tri(float[] mix, int start, double dur, double f, float amp) {
        int n = (int)((dur + 0.03) * 44100.0);
        double ph = 0.0;

        for (int i = 0; i < n && start + i < mix.length; i++) {
            double t = i / 44100.0;
            ph += f / 44100.0;
            ph -= Math.floor(ph);
            double env = Math.min(1.0, t / 0.004) * (t > dur ? Math.max(0.0, 1.0 - (t - dur) / 0.03) : 1.0);
            mix[start + i] = mix[start + i] + (float)((4.0 * Math.abs(ph - 0.5) - 1.0) * env * amp);
        }
    }

    public static Chart chart(Song s) {
        List<Ev> evs = compose(s);
        int level = s.level();
        double beatLen = 60.0 / s.bpm();
        double minGap = level <= 2 ? 0.33 : (level <= 4 ? 0.17 : 0.07);
        List<double[]> notes = new ArrayList<>();
        double[] laneFree = new double[4];
        Arrays.fill(laneFree, -1.0);
        int lane = 1;
        int prevMidi = -1;
        int[] used = new int[4];
        double lastT = -1.0;

        for (Ev e : evs) {
            boolean leadNote = e.voice() == 0;
            boolean streamNote = e.voice() == 2 && level >= 7 && e.section() == 'B';
            boolean downbeatChord = e.voice() == 3 && e.vel() >= 1.0F && level >= 6 && e.section() != 'I' && e.section() != 'O';
            if (leadNote || streamNote || downbeatChord) {
                double t = e.t();
                double pos = (t - 2.0) / beatLen;
                if ((!leadNote || level > 2 || !(Math.abs(pos - Math.round(pos)) > 0.01))
                    && (!leadNote || level > 4 || !(Math.abs(pos * 2.0 - Math.round(pos * 2.0)) > 0.01))
                    && (!streamNote || !(Math.abs(pos * 2.0 - Math.round(pos * 2.0)) > 0.01) || level >= 8)) {
                    if (downbeatChord) {
                        if (!notes.isEmpty() && !(Math.abs(notes.get(notes.size() - 1)[0] - t) > 0.01)) {
                            int lead = (int)notes.get(notes.size() - 1)[2];
                            int other = freeLane(laneFree, t, lead > 1 ? lead - 2 : lead + 2, lead);
                            if (other >= 0) {
                                used[other]++;
                                notes.add(new double[]{t, t, other});
                                laneFree[other] = t + minGap;
                            }
                        }
                    } else if (!(t - lastT < (streamNote ? 0.06 : minGap)) || !(lastT >= 0.0)) {
                        boolean nearLead = false;
                        if (streamNote) {
                            for (int k = notes.size() - 1; k >= 0 && k >= notes.size() - 3; k--) {
                                if (Math.abs(notes.get(k)[0] - t) < 0.06) {
                                    nearLead = true;
                                }
                            }
                        }

                        if (!nearLead) {
                            int want;
                            if (prevMidi < 0) {
                                want = 1;
                            } else {
                                int d = e.midi() - prevMidi;
                                int dir = Integer.signum(d);
                                if (dir == 0 && (level <= 4 && t - lastT < 0.4 || used[lane] > used[(lane + 2) % 4] + 3)) {
                                    dir = lane >= 2 ? -1 : 1;
                                }

                                if (dir > 0 && lane == 3 || dir < 0 && lane == 0) {
                                    dir = -dir;
                                }

                                if (dir == 0) {
                                    want = lane;
                                } else {
                                    want = lane + dir;
                                    double bestCost = 1.0E9;

                                    for (int l = lane + dir; l >= 0 && l < 4; l += dir) {
                                        int dist = Math.abs(l - lane);
                                        double cost = used[l] * 1.0 + (Math.abs(d) >= 5 ? -dist : dist) * 2.5;
                                        if (cost < bestCost) {
                                            bestCost = cost;
                                            want = l;
                                        }
                                    }
                                }
                            }

                            int got = freeLane(laneFree, t, want, -1);
                            if (got >= 0) {
                                boolean hold = leadNote && level >= 2 && e.dur() >= Math.max(0.42, beatLen * 1.2);
                                double end = hold ? t + e.dur() * 0.92 : t;
                                notes.add(new double[]{t, end, got});
                                used[got]++;
                                laneFree[got] = (hold ? end : t) + (hold ? 0.12 : Math.max(0.09, minGap * 0.8));
                                lane = got;
                                prevMidi = e.midi();
                                lastT = t;
                            }
                        }
                    }
                }
            }
        }

        int n = notes.size();
        double[] time = new double[n];
        double[] end = new double[n];
        int[] lanes = new int[n];

        for (int i = 0; i < n; i++) {
            time[i] = notes.get(i)[0];
            end[i] = notes.get(i)[1];
            lanes[i] = (int)notes.get(i)[2];
        }

        return new Chart(s, time, end, lanes);
    }

    private static int freeLane(double[] laneFree, double t, int want, int not) {
        for (int d = 0; d < 4; d++) {
            for (int sgn : new int[]{1, -1}) {
                int l = want + sgn * d;
                if (l >= 0 && l < 4 && l != not && laneFree[l] <= t) {
                    return l;
                }
            }
        }

        return -1;
    }

    public static double accuracy(int perfect, int great, int good, int miss) {
        int total = perfect + great + good + miss;
        return total == 0 ? 100.0 : (perfect + 0.75 * great + 0.35 * good) * 100.0 / total;
    }

    public static String grade(int perfect, int great, int good, int miss) {
        double acc = accuracy(perfect, great, good, miss);
        if (great + good + miss == 0) {
            return "SS";
        } else {
            return acc >= 95.0 ? "S" : (acc >= 90.0 ? "A" : (acc >= 82.0 ? "B" : (acc >= 72.0 ? "C" : "D")));
        }
    }

    public static int gradeColor(String g) {
        return switch (g) {
            case "SS" -> -3722;
            case "S" -> 0xFFFFD54F;
            case "A" -> 0xFF7CFC9A;
            case "B" -> 0xFF5AA9FF;
            case "C" -> 0xFFB388FF;
            default -> 0xFFFF6B6B;
        };
    }

    public static int coins(Song s, String grade) {
        int base = 8 + s.level() * 6;

        return switch (grade) {
            case "SS" -> base * 2;
            case "S" -> base * 3 / 2;
            case "A" -> base * 5 / 4;
            default -> base;
        };
    }

    public record Chart(Song song, double[] time, double[] end, int[] lane) {
        public int notes() {
            return this.time.length;
        }

        public int holds() {
            int h = 0;

            for (int i = 0; i < this.time.length; i++) {
                if (this.end[i] > this.time[i]) {
                    h++;
                }
            }

            return h;
        }

        public int judgements() {
            return this.notes() + this.holds();
        }

        public double last() {
            double l = 0.0;

            for (double e : this.end) {
                l = Math.max(l, e);
            }

            return l;
        }
    }

    public record Ev(double t, double dur, int midi, int voice, float vel, char section) {
    }

    public static final class Play {
        public final Chart chart;
        public final byte[] head;
        public final byte[] tail;
        private final int[][] laneNotes;
        private final int[] laneNext = new int[4];
        public final int[] holding = new int[4];
        public int perfect;
        public int great;
        public int good;
        public int miss;
        public int combo;
        public int maxCombo;
        public float hp = 1.0F;
        public boolean failed;
        public int lastJudge;
        public double lastOffset;
        public double lastJudgeAt = -9.0;
        public final boolean noFail;

        public Play(Chart chart, boolean noFail) {
            this.chart = chart;
            this.noFail = noFail;
            int n = chart.notes();
            this.head = new byte[n];
            this.tail = new byte[n];
            Arrays.fill(this.holding, -1);
            int[] counts = new int[4];

            for (int l : chart.lane()) {
                counts[l]++;
            }

            this.laneNotes = new int[4][];

            for (int l = 0; l < 4; l++) {
                this.laneNotes[l] = new int[counts[l]];
            }

            int[] fill = new int[4];
            int i = 0;

            while (i < n) {
                this.laneNotes[chart.lane()[i]][fill[chart.lane()[i]]++] = i++;
            }
        }

        private int nextIn(int lane) {
            int[] ln = this.laneNotes[lane];

            while (this.laneNext[lane] < ln.length && this.head[ln[this.laneNext[lane]]] != 0) {
                this.laneNext[lane]++;
            }

            return this.laneNext[lane] < ln.length ? ln[this.laneNext[lane]] : -1;
        }

        private static int judgeFor(double off) {
            double a = Math.abs(off);
            return a <= 0.04 ? 1 : (a <= 0.08 ? 2 : (a <= 0.12 ? 3 : 4));
        }

        private void count(int j, double t, double off) {
            switch (j) {
                case 1:
                    this.perfect++;
                    this.hp = Math.min(1.0F, this.hp + 0.03F);
                    break;
                case 2:
                    this.great++;
                    this.hp = Math.min(1.0F, this.hp + 0.02F);
                    break;
                case 3:
                    this.good++;
                    this.hp = Math.min(1.0F, this.hp + 0.005F);
                    break;
                default:
                    this.miss++;
                    this.hp -= 0.08F;
            }

            if (j == 4) {
                this.combo = 0;
            } else {
                this.maxCombo = Math.max(this.maxCombo, ++this.combo);
            }

            if (this.hp <= 0.0F && !this.noFail) {
                this.hp = 0.0F;
                this.failed = true;
            }

            this.lastJudge = j;
            this.lastOffset = off;
            this.lastJudgeAt = t;
        }

        public int press(int lane, double t) {
            if (!this.failed && lane >= 0 && lane < 4) {
                if (this.holding[lane] >= 0) {
                    this.release(lane, t);
                }

                int i = this.nextIn(lane);
                if (i < 0) {
                    return 0;
                }

                double off = t - this.chart.time()[i];
                if (off < -0.16) {
                    return 0;
                }

                int j = off < -0.12 ? 4 : judgeFor(off);
                this.head[i] = (byte)j;
                this.count(j, t, off);
                if (this.chart.end()[i] > this.chart.time()[i]) {
                    if (j == 4) {
                        this.tail[i] = 4;
                        this.count(4, t, 0.0);
                    } else {
                        this.holding[lane] = i;
                    }
                }

                return j;
            } else {
                return 0;
            }
        }

        public void release(int lane, double t) {
            if (lane >= 0 && lane < 4) {
                int i = this.holding[lane];
                if (i >= 0) {
                    this.holding[lane] = -1;
                    double off = t - this.chart.end()[i];
                    int j = off >= -0.04 ? 1 : judgeFor(off);
                    this.tail[i] = (byte)j;
                    this.count(j, t, off);
                }
            }
        }

        public void update(double t) {
            if (!this.failed) {
                for (int l = 0; l < 4; l++) {
                    int h = this.holding[l];
                    if (h >= 0 && t >= this.chart.end()[h]) {
                        this.holding[l] = -1;
                        this.tail[h] = 1;
                        this.count(1, t, 0.0);
                    }

                    int i;
                    while ((i = this.nextIn(l)) >= 0 && t - this.chart.time()[i] > 0.12) {
                        this.head[i] = 4;
                        this.count(4, t, t - this.chart.time()[i]);
                        if (this.chart.end()[i] > this.chart.time()[i]) {
                            this.tail[i] = 4;
                            this.count(4, t, 0.0);
                        }
                    }
                }
            }
        }

        public int judged() {
            return this.perfect + this.great + this.good + this.miss;
        }

        public boolean done() {
            return this.failed || this.judged() >= this.chart.judgements();
        }

        public int score() {
            return Proto.rhythmScore(this.perfect, this.great, this.good, this.miss);
        }

        public double accuracy() {
            return Rhythm.accuracy(this.perfect, this.great, this.good, this.miss);
        }
    }

    public record Song(String id, String name, String mood, int bpm, long seed, int level, boolean minor, int root, int progression) {
        public String difficulty() {
            return Rhythm.DIFFICULTIES[Math.max(1, Math.min(8, this.level)) - 1];
        }
    }
}
