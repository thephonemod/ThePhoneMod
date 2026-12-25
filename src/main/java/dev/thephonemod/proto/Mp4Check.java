package dev.thephonemod.proto;

import java.nio.ByteBuffer;
import org.jcodec.codecs.h264.H264Utils;
import org.jcodec.codecs.h264.io.model.SeqParameterSet;
import org.jcodec.common.Codec;
import org.jcodec.common.DemuxerTrack;
import org.jcodec.common.DemuxerTrackMeta;
import org.jcodec.common.VideoCodecMeta;
import org.jcodec.common.io.ByteBufferSeekableByteChannel;
import org.jcodec.common.model.Packet;
import org.jcodec.containers.mp4.demuxer.MP4Demuxer;

public final class Mp4Check {
    public static final int MAX_PACKETS = 5000;

    private Mp4Check() {
    }

    public static String problem(byte[] mp4, int maxW, int maxH) {
        if (mp4 != null && mp4.length > 12 && mp4[4] == 102 && mp4[5] == 116 && mp4[6] == 121 && mp4[7] == 112) {
            try {
                MP4Demuxer d = MP4Demuxer.createMP4Demuxer(new ByteBufferSeekableByteChannel(ByteBuffer.wrap(mp4), mp4.length));
                DemuxerTrack track = d.getVideoTrack();
                if (track == null) {
                    return "no video track";
                }

                DemuxerTrackMeta meta = track.getMeta();
                VideoCodecMeta vm = meta == null ? null : meta.getVideoCodecMeta();
                if (vm != null && vm.getSize() != null) {
                    int w = vm.getSize().getWidth();
                    int h = vm.getSize().getHeight();
                    if (w > 0 && h > 0 && w <= maxW && h <= maxH) {
                        if (meta.getCodec() != Codec.H264) {
                            return null;
                        }

                        long codedW = (maxW + 15L) / 16L * 16L;
                        long codedH = (maxH + 15L) / 16L * 16L;
                        ByteBuffer priv = meta.getCodecPrivate();
                        if (priv != null && !spsFits(priv.duplicate(), codedW, codedH)) {
                            return "video too large";
                        }

                        int n = 0;

                        Packet p;
                        while ((p = track.nextFrame()) != null) {
                            if (++n > 5000) {
                                return "video too long";
                            }

                            ByteBuffer data = p.getData();
                            if (data != null && !spsFits(data.duplicate(), codedW, codedH)) {
                                return "video too large";
                            }
                        }

                        return null;
                    } else {
                        return "video too large (" + w + "x" + h + ")";
                    }
                } else {
                    return "unknown video size";
                }
            } catch (Exception | StackOverflowError e) {
                return "unreadable video";
            }
        } else {
            return "not an MP4";
        }
    }

    private static boolean spsFits(ByteBuffer annexB, long maxW, long maxH) {
        for (ByteBuffer nal : H264Utils.splitFrame(annexB)) {
            if (nal.hasRemaining() && (nal.get(nal.position()) & 31) == 7) {
                ByteBuffer body = nal.duplicate();
                body.get();
                SeqParameterSet sps = H264Utils.readSPS(body);
                long w = (sps.picWidthInMbsMinus1 + 1L) * 16L;
                long h = (sps.picHeightInMapUnitsMinus1 + 1L) * 16L * (sps.frameMbsOnlyFlag ? 1 : 2);
                if (sps.picWidthInMbsMinus1 < 0 || sps.picHeightInMapUnitsMinus1 < 0 || w > maxW || h > maxH) {
                    return false;
                }
            }
        }

        return true;
    }
}
