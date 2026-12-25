package dev.thephonemod.proto;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public final class Proto {
    // The phonelink names in here are part of the protocol, phones and relays already out there need them as they are
    public static final int VERSION = 10;
    public static final String VERSION_NAME = "1.10.0";
    public static final int DEFAULT_PORT = 25590;
    public static final String RELEASE_KEY = "302a300506032b657003210026b80bb9c6e1bab52742456fafd713e51c4d19a499d41765d2e7c59903dfd8d1";
    public static final String COSMETICS_KEY = "302a300506032b657003210026438780628b68859972311196220e1abd3fd077e4a235e701f203d0bb0b6054";
    public static final String[][] SIGNATURES = new String[][]{
        {"kagaries", "Kagaries", "ab9e7e51-4617-4b14-9bc3-7fe5c31b3dfe"},
        {"larza", "Larza_", "98f780b3-9105-44a4-99d8-16e0314672e8"},
        {"sethialrald", "SethialRald", "adca3977-f712-44ed-940e-f313577ef07b"},
        {"pandapookey", "PandaPookey", "dc6c0046-1327-44cb-80fc-81a18f653b23"},
        {"cheese659", "cheese659", "768c25b9-7724-415e-a190-8c69024ffd07"},
        {"strikerlpb", "StrikerLPB", "3d050733-f293-42a7-8f69-1c113ccb06e9"},
        {"potatermc", "PotaterMC", "6adfd70c-2524-47fc-bcb9-9acc1ed72843"},
        {"tvski", "Tvski", "a7f99e7d-95fb-499a-9533-786b36dc095b"},
        {"apolloaxo", "ApolloAxo", "50a33773-a326-4488-9503-8660b7ebf20b"},
        {"blitztango", "BlitzTango", "34c3c1f9-2379-420c-baeb-3d6834682df1"}
    };
    public static final String[][] SPECIALS = new String[][]{{"special_fifty_case", "50 case"}};
    public static final int MAX_FRAME = 1048576;
    public static final int MAX_TEXT = 500;
    public static final int MAX_IMAGE = 524288;
    public static final byte C_LOGIN = 1;
    public static final byte C_LOOKUP = 2;
    public static final byte C_TEXT = 3;
    public static final byte C_CALL_INVITE = 4;
    public static final byte C_CALL_ACCEPT = 5;
    public static final byte C_CALL_DECLINE = 6;
    public static final byte C_CALL_END = 7;
    public static final byte C_AUDIO = 8;
    public static final byte C_VIDEO = 9;
    public static final byte C_STATUS = 10;
    public static final byte C_PING = 11;
    public static final byte C_GROUP_CREATE = 13;
    public static final byte C_GROUP_ADD = 14;
    public static final byte C_GROUP_LEAVE = 15;
    public static final byte C_GROUP_RENAME = 16;
    public static final byte C_GROUP_TEXT = 17;
    public static final byte C_GROUP_CALL = 18;
    public static final byte C_CONTACT_ADD = 19;
    public static final byte C_CONTACT_REMOVE = 20;
    public static final byte C_PRIVACY = 21;
    public static final byte C_HISTORY = 23;
    public static final byte C_UPDATE_CHECK = 24;
    public static final byte C_UPDATE_GET = 25;
    public static final byte C_SHARE = 26;
    public static final byte C_BLOCK = 27;
    public static final byte C_UNBLOCK = 28;
    public static final byte C_AVATAR = 29;
    public static final byte C_AVATAR_GET = 30;
    public static final byte C_BATTLE_INVITE = 31;
    public static final byte C_BATTLE_JOIN = 32;
    public static final byte C_BATTLE_LEAVE = 33;
    public static final byte C_BATTLE_START = 34;
    public static final byte C_BATTLE_DATA = 35;
    public static final byte C_BLOG_LIST = 36;
    public static final byte C_BLOG_GET = 37;
    public static final byte C_BLOG_POST = 38;
    public static final byte C_BLOG_DELETE = 39;
    public static final byte C_PROFILE_SAVE = 40;
    public static final byte C_BLOG_COMMENT = 41;
    public static final byte C_BLOG_COMMENT_DELETE = 42;
    public static final byte C_PRESENCE = 44;
    public static final byte C_ONLINE_COUNT = 45;
    public static final byte C_COUNT_ME = 46;
    public static final byte C_LIVE_START = 47;
    public static final byte C_LIVE_STOP = 48;
    public static final byte C_LIVE_FRAME = 49;
    public static final byte C_LIVE_LIST = 50;
    public static final byte C_LIVE_WATCH = 51;
    public static final byte C_LIVE_LEAVE = 52;
    public static final byte C_LIVE_CHAT = 53;
    public static final byte C_LIVE_MOD = 54;
    public static final byte C_REPORT = 55;
    public static final byte C_EMOJI_UPLOAD = 56;
    public static final byte C_EMOJI_GET = 57;
    public static final byte C_MINE_POST = 58;
    public static final byte C_MINE_FEED = 59;
    public static final byte C_MINE_GET = 60;
    public static final byte C_MINE_LIKE = 61;
    public static final byte C_MINE_DELETE = 62;
    public static final byte C_CALL_SOUNDS = 63;
    public static final byte C_FOLLOW = -1;
    public static final byte C_FOLLOWING = -2;
    public static final byte C_CARD_SET = -3;
    public static final byte C_CARD_GET = -4;
    public static final byte C_MINE_COMMENTS = -5;
    public static final byte C_MINE_COMMENT = -6;
    public static final byte C_MINE_COMMENT_DELETE = -7;
    public static final byte C_LIVE_AUDIO = -8;
    public static final byte C_ADMIN = -9;
    public static final byte C_RHYTHM_SCORE = -10;
    public static final byte C_RHYTHM_TOP = -11;
    public static final byte C_WORLD = -12;
    public static final byte C_LOOK = -13;
    public static final byte C_DIRECTORY = -14;
    public static final byte C_LISTED = -15;
    public static final byte C_MINE_UPLOAD_BEGIN = -16;
    public static final byte C_MINE_UPLOAD_CHUNK = -17;
    public static final byte C_MINE_UPLOAD_END = -18;
    public static final byte C_MINE_UPLOAD_CANCEL = -19;
    public static final byte C_MINE_BIG_OK = -20;
    public static final byte C_GOOGLE = 43;
    public static final byte C_HELLO = 22;
    public static final byte S_CHALLENGE = 64;
    public static final byte S_WELCOME = 65;
    public static final byte S_ERROR = 66;
    public static final byte S_LOOKUP = 67;
    public static final byte S_TEXT = 68;
    public static final byte S_TEXT_ACK = 69;
    public static final byte S_CALL_INCOMING = 70;
    public static final byte S_CALL_PARTICIPANTS = 71;
    public static final byte S_CALL_ENDED = 72;
    public static final byte S_AUDIO = 73;
    public static final byte S_VIDEO = 74;
    public static final byte S_PRESENCE = 75;
    public static final byte S_PONG = 76;
    public static final byte S_GROUP = 77;
    public static final byte S_GROUP_REMOVED = 78;
    public static final byte S_GROUP_TEXT = 79;
    public static final byte S_GROUP_CALL_INCOMING = 80;
    public static final byte S_GROUP_CALL_STATE = 81;
    public static final byte S_CONTACT = 82;
    public static final byte S_TEXT_REJECTED = 83;
    public static final byte S_ANNOUNCEMENT = 84;
    public static final byte S_HISTORY = 85;
    public static final byte S_HISTORY_DONE = 86;
    public static final byte S_TEXT_SENT = 87;
    public static final byte S_SHARE = 91;
    public static final byte S_BLOCKS = 92;
    public static final byte S_AVATAR = 93;
    public static final byte S_BATTLE_INVITE = 94;
    public static final byte S_BATTLE_ROOM = 95;
    public static final byte S_BATTLE_START = 96;
    public static final byte S_BATTLE_DATA = 97;
    public static final byte S_BATTLE_CLOSED = 98;
    public static final byte S_BLOG_LIST = 99;
    public static final byte S_BLOG_POST = 100;
    public static final byte S_BLOG_NEW = 101;
    public static final byte S_BLOG_DELETED = 102;
    public static final byte S_PROFILE = 103;
    public static final byte S_PROFILE_SAVED = 104;
    public static final byte S_BLOG_COMMENTS = 105;
    public static final byte S_BLOG_COMMENTED = 106;
    public static final byte S_SERVICES = 107;
    public static final byte S_LIVE_LIST = 110;
    public static final byte S_LIVE_STATE = 111;
    public static final byte S_LIVE_FRAME = 112;
    public static final byte S_LIVE_CHAT = 113;
    public static final byte S_LIVE_EVENT = 114;
    public static final byte S_LIVE_RULES = 115;
    public static final byte S_EMOJI_ADDED = 116;
    public static final byte S_EMOJI = 117;
    public static final byte S_MINE_FEED = 118;
    public static final byte S_MINE_VIDEO = 119;
    public static final byte S_MINE_LIKES = 120;
    public static final byte S_MINE_DELETED = 121;
    public static final byte S_MINE_POSTED = 122;
    public static final byte S_CALL_SOUNDS = 123;
    public static final byte S_FOLLOWING = -64;
    public static final byte S_CARD = -65;
    public static final byte S_MINE_COMMENTS = -66;
    public static final byte S_LIVE_AUDIO = -67;
    public static final byte S_FOLLOWED = -68;
    public static final byte S_ADMIN_STATE = -69;
    public static final byte S_ADMIN_OUT = -70;
    public static final byte S_RHYTHM_TOP = -71;
    public static final byte S_COSMETICS = -72;
    public static final byte S_LOOK = -73;
    public static final byte S_DIRECTORY_INFO = -74;
    public static final byte S_DIRECTORY = -75;
    public static final byte S_RESUME_INFO = -76;
    public static final byte S_RELAY_RESTARTING = -77;
    public static final byte S_MINE_REPLIED = -78;
    public static final byte S_MINE_UPLOAD = -79;
    public static final byte S_MINE_VIDEO_PART = -80;
    public static final int DIRECTORY_PAGE = 50;
    public static final int MAX_LOOK = 3000;
    public static final byte S_ONLINE_COUNT = 109;
    public static final byte S_GOOGLE = 108;
    public static final byte S_UPDATE = 88;
    public static final byte S_UPDATE_CHUNK = 89;
    public static final byte S_UPDATE_END = 90;
    public static final byte CONTACT_NONE = 0;
    public static final byte CONTACT_OUTGOING = 1;
    public static final byte CONTACT_INCOMING = 2;
    public static final byte CONTACT_MUTUAL = 3;
    public static final byte PRIVACY_EVERYONE = 0;
    public static final byte PRIVACY_CONTACTS = 1;
    public static final int MAX_GROUP_MEMBERS = 16;
    public static final int MAX_AVATAR = 32768;
    public static final int MAX_BATTLE_PLAYERS = 8;
    public static final int MAX_BATTLE_DATA = 2048;
    public static final int MAX_BLOG_TITLE = 80;
    public static final int MAX_BLOG_BODY = 4000;
    public static final int MAX_BLOG_PREVIEW = 120;
    public static final UUID NO_ONE = new UUID(0L, 0L);
    public static final int LIVE_DELETE = 1;
    public static final int LIVE_TIMEOUT = 2;
    public static final int LIVE_BAN = 3;
    public static final int LIVE_UNBAN = 4;
    public static final int LIVE_ADD_MOD = 5;
    public static final int LIVE_REMOVE_MOD = 6;
    public static final int LIVE_ADD_FILTER = 7;
    public static final int LIVE_REMOVE_FILTER = 8;
    public static final int LIVE_RULES = 9;
    public static final int LIVE_EVENT_DELETED = 1;
    public static final int LIVE_EVENT_NOTICE = 2;
    public static final int LIVE_EVENT_REMOVED = 3;
    public static final int LIVE_EVENT_ENDED = 4;
    public static final int ROLE_VIEWER = 0;
    public static final int ROLE_MOD = 1;
    public static final int ROLE_STREAMER = 2;
    public static final int REPORT_MESSAGE = 1;
    public static final int REPORT_GROUP_MESSAGE = 2;
    public static final int REPORT_BLOG_POST = 3;
    public static final int REPORT_BLOG_COMMENT = 4;
    public static final int REPORT_LIVE_CHAT = 5;
    public static final int REPORT_STREAM = 6;
    public static final int REPORT_MINE_VIDEO = 7;
    public static final int MAX_EMOJI = 12000;
    public static final int MAX_MINE_VIDEO = 900000;
    public static final int MAX_MINE_CAPTION = 150;
    public static final int MAX_MINE_SECONDS = 21;
    public static final int MAX_MINE_SOUND = 250000;
    public static final int MAX_CALL_SOUNDS = 8000;
    public static final int MINE_BIG_BYTES = 6000000;
    public static final int MINE_BIG_SECONDS = 60;
    public static final int MINE_BIG_W = 288;
    public static final int MINE_BIG_H = 512;
    public static final int MINE_BIG_FPS = 24;
    public static final int MAX_MINE_BIG_VIDEO = 6500000;
    public static final int MAX_MINE_BIG_SECONDS = 61;
    public static final int MAX_MINE_BIG_SOUND = 600000;
    public static final int MAX_MINE_BIG_FPS = 30;
    public static final int MINE_CHUNK = 65536;
    public static final int MAX_MINE_CHUNK = 262144;
    public static final int MAX_LIVE_TITLE = 60;
    public static final int MAX_LIVE_CHAT = 200;
    public static final int MAX_LIVE_FILTERS = 100;
    public static final int PRESENCE_ONLINE = 0;
    public static final int PRESENCE_IDLE = 1;
    public static final int PRESENCE_DND = 2;
    public static final int PRESENCE_INVISIBLE = 3;
    public static final UUID FOLLOWING = new UUID(0L, 1L);
    public static final int MAX_BIO = 200;
    public static final int MAX_PRONOUNS = 24;
    public static final int MAX_LINK = 80;
    public static final int MAX_FOLLOWS = 1000;
    public static final int MAX_ADMIN_COMMAND = 300;
    public static final int MAX_ADMIN_LINES = 200;
    public static final List<String> RHYTHM_SONGS = List.of("sunrise", "lanterns", "redstone", "caves", "islands", "nether", "midnight", "overclock");
    public static final int RHYTHM_TOP = 50;
    public static final int MAX_RHYTHM_JUDGEMENTS = 20000;
    public static final int MAX_MINE_COMMENT = 200;
    public static final int MAX_MINE_COMMENTS = 200;
    public static final int LIVE_AUDIO_VOICE = 1;
    public static final int LIVE_AUDIO_SOUNDS = 2;
    public static final int REPORT_MINE_COMMENT = 8;
    public static final int REPORT_CARD = 9;
    public static final int MAX_BLOG_COMMENT = 500;
    public static final int MAX_BLOG_COMMENTS = 200;
    public static final byte GOOGLE_DEVICE = 0;
    public static final byte GOOGLE_POLL = 1;
    public static final byte GOOGLE_REFRESH = 2;
    public static final byte YOUTUBE_API = 3;
    public static final byte KLIPY_SEARCH = 4;
    public static final byte GOOGLE_BROWSER_CODE = 5;
    public static final byte GOOGLE_BROWSER_REFRESH = 6;
    public static final Set<String> YOUTUBE_PATHS = Set.of("search", "videos", "videoCategories", "channels", "playlistItems", "liveChat/messages");
    public static final String YOUTUBE_SCOPE = "https://www.googleapis.com/auth/youtube";
    public static final String YOUTUBE_COMMENTS_SCOPE = "https://www.googleapis.com/auth/youtube.force-ssl";
    public static final int MAX_CALL_PARTICIPANTS = 8;
    public static final int MAX_PROFILE = 65536;
    public static final int MAX_SHARE = 16384;
    public static final int MAX_SHARE_RECIPIENTS = 64;

    public static List<String> signatureItems() {
        List<String> l = new ArrayList<>();

        for (String[] s : SIGNATURES) {
            l.add("sig_" + s[0] + "_case");
            l.add("sig_" + s[0] + "_head");
        }

        for (String[] s : SPECIALS) {
            l.add(s[0]);
        }

        return l;
    }

    public static byte[] cosmeticsGrant(UUID to, long issued, Collection<String> items) {
        Writer w = w().s("phonelink-cosmetics").u(to).l(issued).i(items.size());

        for (String i : items) {
            w.s(i);
        }

        return w.done();
    }

    public static int compareVersions(String a, String b) {
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");

        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0;
            int q = i < y.length ? num(y[i]) : 0;
            if (p != q) {
                return Integer.compare(p, q);
            }
        }

        return 0;
    }

    private static int num(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static boolean validVersion(String v) {
        return v.matches("[0-9]{1,4}(\\.[0-9]{1,4}){0,3}");
    }

    public static int rhythmScore(int perfect, int great, int good, int miss) {
        long total = (long)perfect + great + good + miss;
        return total <= 0L ? 0 : (int)Math.round(1000000.0 * (perfect + 0.75 * great + 0.35 * good) / total);
    }

    private Proto() {
    }

    public static String authServerId(String nonce) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(("phonelink-auth:" + nonce).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();

            for (byte b : d) {
                sb.append(String.format("%02x", b));
            }

            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static void writeFrame(DataOutputStream out, byte type, byte[] payload) throws IOException {
        out.writeInt(payload.length + 1);
        out.writeByte(type);
        out.write(payload);
        out.flush();
    }

    public static Frame readFrame(DataInputStream in) throws IOException {
        return readFrame(in, 1048576);
    }

    public static Frame readFrame(DataInputStream in, int max) throws IOException {
        int len = in.readInt();
        if (len >= 1 && len <= max) {
            byte type = in.readByte();
            byte[] payload = new byte[len - 1];
            in.readFully(payload);
            return new Frame(type, payload);
        } else {
            throw new IOException("bad frame length " + len);
        }
    }

    public static Writer w() {
        return new Writer();
    }

    public static String clean(String s) {
        StringBuilder sb = null;

        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean bad = c == 167
                || c < ' ' && c != '\n'
                || c >= 127 && c <= 159
                || c >= 8203 && c <= 8207
                || c >= 8234 && c <= 8238
                || c >= 8288 && c <= 8303
                || c == '\ufeff'
                || c >= '\ufff9' && c <= '\ufffb';
            if (bad) {
                if (sb == null) {
                    sb = new StringBuilder(s.length()).append(s, 0, i);
                }
            } else if (sb != null) {
                sb.append(c);
            }
        }

        return sb == null ? s : sb.toString();
    }

    public static Reader read(byte[] payload) {
        return new Reader(payload);
    }

    public static byte[] loginKeyPayload(String serverId, UUID id) {
        return ("PhoneLink login " + serverId + " " + id).getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] mojangKeyPayload(UUID id, long expiresAt, byte[] key) {
        return ByteBuffer.allocate(24 + key.length)
            .putLong(id.getMostSignificantBits())
            .putLong(id.getLeastSignificantBits())
            .putLong(expiresAt)
            .put(key)
            .array();
    }

    public static final class Channel {
        private final DataInputStream in;
        private final DataOutputStream out;
        private final SecretKeySpec sendKey;
        private final SecretKeySpec recvKey;
        private final Cipher sendCipher;
        private final Cipher recvCipher;
        private long sendCount;
        private long recvCount;
        public final byte[] transcript;

        Channel(DataInputStream in, DataOutputStream out, byte[] sendKey, byte[] recvKey, byte[] transcript) throws GeneralSecurityException {
            this.in = in;
            this.out = out;
            this.sendKey = new SecretKeySpec(sendKey, "AES");
            this.recvKey = new SecretKeySpec(recvKey, "AES");
            this.sendCipher = Cipher.getInstance("AES/GCM/NoPadding");
            this.recvCipher = Cipher.getInstance("AES/GCM/NoPadding");
            this.transcript = transcript;
        }

        public String authServerId() {
            return Proto.authServerId(Secure.hex(this.transcript));
        }

        private static GCMParameterSpec iv(long n) {
            byte[] iv = new byte[12];

            for (int i = 0; i < 8; i++) {
                iv[4 + i] = (byte)(n >>> 56 - 8 * i);
            }

            return new GCMParameterSpec(128, iv);
        }

        public synchronized void writeTyped(byte[] typed) throws IOException {
            byte[] ct;
            try {
                this.sendCipher.init(1, this.sendKey, iv(this.sendCount++));
                ct = this.sendCipher.doFinal(typed);
            } catch (GeneralSecurityException e) {
                throw new IOException("encryption failed", e);
            }

            this.out.writeInt(ct.length);
            this.out.write(ct);
        }

        public void writeFrame(byte type, byte[] payload) throws IOException {
            byte[] f = new byte[payload.length + 1];
            f[0] = type;
            System.arraycopy(payload, 0, f, 1, payload.length);
            synchronized (this) {
                this.writeTyped(f);
                this.out.flush();
            }
        }

        public void flush() throws IOException {
            this.out.flush();
        }

        public Frame readFrame() throws IOException {
            int len = this.in.readInt();
            if (len >= 17 && len <= 1048592) {
                byte[] ct = new byte[len];
                this.in.readFully(ct);

                byte[] pt;
                try {
                    this.recvCipher.init(2, this.recvKey, iv(this.recvCount++));
                    pt = this.recvCipher.doFinal(ct);
                } catch (GeneralSecurityException e) {
                    throw new IOException("connection tampered with (bad encryption tag)");
                }

                return new Frame(pt[0], Arrays.copyOfRange(pt, 1, pt.length));
            } else {
                throw new IOException("bad frame length " + len);
            }
        }
    }

    public record Frame(byte type, byte[] payload) {
        public Reader reader() {
            return new Reader(this.payload);
        }
    }

    public static final class Reader {
        private final DataInputStream in;

        Reader(byte[] payload) {
            this.in = new DataInputStream(new ByteArrayInputStream(payload));
        }

        public int i() throws IOException {
            return this.in.readInt();
        }

        public long l() throws IOException {
            return this.in.readLong();
        }

        public boolean z() throws IOException {
            return this.in.readBoolean();
        }

        public double d() throws IOException {
            double v = this.in.readDouble();
            return Double.isFinite(v) ? v : 0.0;
        }

        public float f() throws IOException {
            float v = this.in.readFloat();
            return Float.isFinite(v) ? v : 0.0F;
        }

        public String s() throws IOException {
            return Proto.clean(this.in.readUTF());
        }

        public UUID u() throws IOException {
            return new UUID(this.in.readLong(), this.in.readLong());
        }

        public boolean more() throws IOException {
            return this.in.available() > 0;
        }

        public byte[] b() throws IOException {
            int n = this.in.readInt();
            if (n >= 0 && n <= 1048576) {
                byte[] a = new byte[n];
                this.in.readFully(a);
                return a;
            } else {
                throw new EOFException("bad blob length " + n);
            }
        }
    }

    public static final class Secure {
        private static final int MAX_KEY = 128;
        private static final SecureRandom RANDOM = new SecureRandom();

        private Secure() {
        }

        public static KeyPair newEphemeral() throws GeneralSecurityException {
            return KeyPairGenerator.getInstance("X25519").generateKeyPair();
        }

        public static KeyPair newIdentity() throws GeneralSecurityException {
            return KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        }

        public static String newNonce() {
            byte[] n = new byte[16];
            RANDOM.nextBytes(n);
            return hex(n);
        }

        private static PublicKey publicKey(String alg, byte[] enc) throws IOException {
            if (enc.length != 0 && enc.length <= 128) {
                try {
                    return KeyFactory.getInstance(alg).generatePublic(new X509EncodedKeySpec(enc));
                } catch (GeneralSecurityException | RuntimeException e) {
                    throw new IOException("bad key", e);
                }
            } else {
                throw new IOException("bad key");
            }
        }

        private static byte[] signed(byte[] eph, String nonce) {
            return digest("phonelink-relay-v5", eph, nonce.getBytes(StandardCharsets.UTF_8));
        }

        public static byte[] sign(PrivateKey identity, byte[] eph, String nonce) throws GeneralSecurityException {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(identity);
            sig.update(signed(eph, nonce));
            return sig.sign();
        }

        public static boolean verifies(byte[] identity, byte[] eph, String nonce, byte[] signature) throws IOException {
            try {
                Signature sig = Signature.getInstance("Ed25519");
                sig.initVerify(publicKey("Ed25519", identity));
                sig.update(signed(eph, nonce));
                return signature.length == 64 && sig.verify(signature);
            } catch (GeneralSecurityException e) {
                return false;
            }
        }

        static byte[] digest(String label, byte[]... parts) {
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] l = label.getBytes(StandardCharsets.UTF_8);
                md.update(l);

                for (byte[] p : parts) {
                    md.update(new byte[]{(byte)(p.length >> 24), (byte)(p.length >> 16), (byte)(p.length >> 8), (byte)p.length});
                    md.update(p);
                }

                return md.digest();
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
        }

        public static byte[] transcript(byte[] identity, byte[] serverEph, byte[] clientEph, String nonce) {
            return digest("phonelink-v5", identity, serverEph, clientEph, nonce.getBytes(StandardCharsets.UTF_8));
        }

        public static String fingerprint(byte[] identity) {
            return hex(digest("phonelink-identity", identity));
        }

        public static String shortFingerprint(String fp) {
            String up = fp.toUpperCase(Locale.ROOT);
            StringBuilder sb = new StringBuilder();

            for (int i = 0; i < 16 && i < up.length(); i += 4) {
                sb.append(i == 0 ? "" : " ").append(up, i, Math.min(up.length(), i + 4));
            }

            return sb.toString();
        }

        public static String hex(byte[] b) {
            StringBuilder sb = new StringBuilder(b.length * 2);

            for (byte x : b) {
                sb.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
            }

            return sb.toString();
        }

        private static byte[] hmac(byte[] key, byte[] data) throws GeneralSecurityException {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac.doFinal(data);
        }

        public static Channel channel(DataInputStream in, DataOutputStream out, PrivateKey myEph, byte[] theirEph, byte[] transcript, boolean server) throws IOException {
            try {
                KeyAgreement ka = KeyAgreement.getInstance("X25519");
                ka.init(myEph);
                ka.doPhase(publicKey("X25519", theirEph), true);
                byte[] shared = ka.generateSecret();
                int zero = 0;

                for (byte b : shared) {
                    zero |= b;
                }

                if (zero == 0) {
                    throw new IOException("bad key exchange");
                }

                byte[] prk = hmac(transcript, shared);
                byte[] c2s = hmac(prk, "phonelink c2s\u0001".getBytes(StandardCharsets.UTF_8));
                byte[] s2c = hmac(prk, "phonelink s2c\u0001".getBytes(StandardCharsets.UTF_8));
                Arrays.fill(shared, (byte)0);
                return new Channel(in, out, server ? s2c : c2s, server ? c2s : s2c, transcript);
            } catch (GeneralSecurityException e) {
                throw new IOException("key exchange failed", e);
            }
        }

        private static byte[] releaseMessage(String mc, String version, byte[] sha256) {
            return digest("phonelink-release-v1", mc.getBytes(StandardCharsets.UTF_8), version.getBytes(StandardCharsets.UTF_8), sha256);
        }

        public static byte[] signRelease(PrivateKey key, String mc, String version, byte[] sha256) throws GeneralSecurityException {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(key);
            sig.update(releaseMessage(mc, version, sha256));
            return sig.sign();
        }

        public static boolean verifyRelease(byte[] publicKey, String mc, String version, byte[] sha256, byte[] signature) {
            try {
                Signature sig = Signature.getInstance("Ed25519");
                sig.initVerify(publicKey("Ed25519", publicKey));
                sig.update(releaseMessage(mc, version, sha256));
                return signature.length == 64 && sig.verify(signature);
            } catch (GeneralSecurityException | IOException e) {
                return false;
            }
        }

        public static byte[] signCosmetics(PrivateKey identity, byte[] grant) throws GeneralSecurityException {
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(identity);
            sig.update(digest("phonelink-cosmetics-v1", grant));
            return sig.sign();
        }

        public static boolean verifyCosmetics(byte[] publicKey, byte[] grant, byte[] signature) {
            try {
                Signature sig = Signature.getInstance("Ed25519");
                sig.initVerify(publicKey("Ed25519", publicKey));
                sig.update(digest("phonelink-cosmetics-v1", grant));
                return signature != null && signature.length == 64 && sig.verify(signature);
            } catch (GeneralSecurityException | IOException e) {
                return false;
            }
        }

        public static byte[] sha256(byte[] data) {
            try {
                return MessageDigest.getInstance("SHA-256").digest(data);
            } catch (NoSuchAlgorithmException e) {
                throw new IllegalStateException(e);
            }
        }

        public static byte[] unhex(String s) {
            byte[] out = new byte[s.length() / 2];

            for (int i = 0; i < out.length; i++) {
                out[i] = (byte)Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
            }

            return out;
        }

        public static Secure.Client client(DataInputStream in, DataOutputStream out, Secure.PinCheck pin) throws IOException {
            return client(in, out, pin, false);
        }

        public static Secure.Client client(DataInputStream in, DataOutputStream out, Secure.PinCheck pin, boolean otherVersions) throws IOException {
            Frame challenge = Proto.readFrame(in, 4096);
            if (challenge.type() != 64) {
                throw new IOException("that isn't a phone relay");
            }

            Reader r = challenge.reader();
            int version = r.i();
            if (version < 7 || !otherVersions) {
                if (version < 10) {
                    throw new IOException("the relay needs updating");
                }

                if (version > 10) {
                    throw new IOException("update The Phone Mod to use this relay");
                }
            }

            String nonce = r.s();
            boolean onlineMode = r.z();
            byte[] serverEph = r.b();
            byte[] identity = r.b();
            byte[] signature = r.b();
            if (nonce.length() >= 16 && verifies(identity, serverEph, nonce, signature)) {
                String fp = fingerprint(identity);
                pin.check(fp);

                try {
                    KeyPair eph = newEphemeral();
                    byte[] mine = eph.getPublic().getEncoded();
                    Proto.writeFrame(out, (byte)22, Proto.w().b(mine).done());
                    return new Secure.Client(
                        channel(in, out, eph.getPrivate(), serverEph, transcript(identity, serverEph, mine, nonce), false), onlineMode, fp, version
                    );
                } catch (GeneralSecurityException e) {
                    throw new IOException("key exchange failed", e);
                }
            } else {
                throw new IOException("the relay failed its identity check");
            }
        }

        public record Client(Channel channel, boolean onlineMode, String fingerprint, int relayVersion) {
        }

        public interface PinCheck {
            void check(String fingerprint) throws IOException;
        }
    }

    public static final class Writer {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final DataOutputStream out = new DataOutputStream(this.bytes);

        public Writer i(int v) {
            try {
                this.out.writeInt(v);
                return this;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        public Writer l(long v) {
            try {
                this.out.writeLong(v);
                return this;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        public Writer z(boolean v) {
            try {
                this.out.writeBoolean(v);
                return this;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        public Writer s(String v) {
            try {
                this.out.writeUTF(v == null ? "" : v);
                return this;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        public Writer d(double v) {
            try {
                this.out.writeDouble(v);
                return this;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        public Writer f(float v) {
            try {
                this.out.writeFloat(v);
                return this;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        public Writer u(UUID v) {
            return this.l(v.getMostSignificantBits()).l(v.getLeastSignificantBits());
        }

        public Writer b(byte[] v) {
            try {
                byte[] a = v == null ? new byte[0] : v;
                this.out.writeInt(a.length);
                this.out.write(a);
                return this;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }

        public byte[] done() {
            return this.bytes.toByteArray();
        }
    }
}
