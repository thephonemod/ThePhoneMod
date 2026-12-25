package dev.thephonemod.call;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import io.github.jaredmdobson.concentus.OpusSignal;

public final class VoiceCodec {
    public static final int RATE = 48000;
    public static final int FRAME = 960;
    public static final int BITRATE = 40000;

    private VoiceCodec() {
    }

    public static int seq(byte[] packet) {
        return (packet[0] & 0xFF) << 8 | packet[1] & 0xFF;
    }

    public static boolean isEndMarker(byte[] packet) {
        return packet.length == 2;
    }

    public static final class Encoder {
        private final OpusEncoder opus;
        private final byte[] buf = new byte[1275];
        private int seq;

        public Encoder() {
            try {
                this.opus = new OpusEncoder(48000, 1, OpusApplication.OPUS_APPLICATION_VOIP);
            } catch (OpusException e) {
                throw new IllegalStateException(e);
            }

            this.opus.setBitrate(40000);
            this.opus.setUseVBR(true);
            this.opus.setComplexity(8);
            this.opus.setSignalType(OpusSignal.OPUS_SIGNAL_VOICE);
            this.opus.setUseInbandFEC(true);
            this.opus.setPacketLossPercent(5);
        }

        public byte[] encode(short[] pcm) {
            int n;
            try {
                n = this.opus.encode(pcm, 0, 960, this.buf, 0, this.buf.length);
            } catch (OpusException e) {
                throw new IllegalStateException(e);
            }

            byte[] out = new byte[n + 2];
            out[0] = (byte)(this.seq >> 8);
            out[1] = (byte)this.seq;
            System.arraycopy(this.buf, 0, out, 2, n);
            this.seq = this.seq + 1 & 65535;
            return out;
        }

        public byte[] endMarker() {
            byte[] out = new byte[]{(byte)(this.seq >> 8), (byte)this.seq};
            this.seq = this.seq + 1 & 65535;
            return out;
        }
    }
}
