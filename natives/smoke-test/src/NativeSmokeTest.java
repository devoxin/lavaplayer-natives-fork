import com.sedmelluq.discord.lavaplayer.natives.aac.AacDecoderLibrary;
import com.sedmelluq.discord.lavaplayer.natives.mp3.Mp3DecoderLibrary;
import com.sedmelluq.discord.lavaplayer.natives.opus.OpusDecoderLibrary;
import com.sedmelluq.discord.lavaplayer.natives.opus.OpusEncoderLibrary;
import com.sedmelluq.discord.lavaplayer.natives.samplerate.SampleRateLibrary;
import com.sedmelluq.discord.lavaplayer.natives.statistics.CpuStatisticsLibrary;
import com.sedmelluq.discord.lavaplayer.natives.vorbis.VorbisDecoderLibrary;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;

/**
 * Loads a built connector library and calls into every native library it bundles, including the fork specific
 * functions (OpusEncoderLibrary.configure, AacDecoderLibrary.configure with a byte array).
 * <p>
 * Usage: java NativeSmokeTest &lt;directory containing the natives of one target&gt;
 * <p>
 * The JNI classes in com.sedmelluq.* mirror the native method declarations of the lavaplayer versions using
 * these natives. Plain Java without dependencies, so it runs on any JRE >= 8 (also in Alpine/i386/ARM containers).
 */
public class NativeSmokeTest {
    // opus_defines.h
    private static final int OPUS_OK = 0;
    private static final int OPUS_BAD_ARG = -1;
    private static final int OPUS_APPLICATION_AUDIO = 2049;
    private static final int OPUS_SET_BITRATE_REQUEST = 4002;
    private static final int OPUS_SET_INBAND_FEC_REQUEST = 4012;
    private static final int OPUS_SET_PACKET_LOSS_PERC_REQUEST = 4014;

    private static int failures = 0;

    public static void main(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java NativeSmokeTest <natives directory>");
            System.exit(2);
        }

        File directory = new File(args[0]).getAbsoluteFile();
        String os = System.getProperty("os.name").toLowerCase();
        boolean windows = os.startsWith("windows");
        boolean mac = os.contains("mac") || os.contains("darwin");

        System.out.println("Java " + System.getProperty("java.version") + " on " + System.getProperty("os.name") +
            " " + System.getProperty("os.arch") + ", loading natives from " + directory);

        File connector = new File(directory, windows ? "connector.dll" : mac ? "libconnector.dylib" : "libconnector.so");
        System.load(connector.getPath());
        System.out.println("Loaded " + connector.getName());

        run("opus encode/configure/decode", NativeSmokeTest::testOpus);
        run("aac configure", NativeSmokeTest::testAac);
        run("mp3 decode", NativeSmokeTest::testMp3);
        run("vorbis create/destroy", NativeSmokeTest::testVorbis);
        run("samplerate", NativeSmokeTest::testSampleRate);
        if (!mac) {
            run("cpu statistics", NativeSmokeTest::testStatistics);
        }

        if (failures > 0) {
            System.err.println(failures + " check(s) failed");
            System.exit(1);
        }

        System.out.println("All checks passed");
    }

    private static void testOpus() {
        OpusEncoderLibrary encoder = new OpusEncoderLibrary();
        OpusDecoderLibrary decoder = new OpusDecoderLibrary();
        int frameSize = 960;

        long encoderInstance = encoder.create(48000, 2, OPUS_APPLICATION_AUDIO, 10);
        check("encoder created", encoderInstance != 0);

        // The fork's custom encoder settings go through OpusEncoderLibrary.configure (opus_encoder_ctl)
        check("configure bitrate", encoder.configure(encoderInstance, OPUS_SET_BITRATE_REQUEST, 96000) == OPUS_OK);
        check("configure inband FEC", encoder.configure(encoderInstance, OPUS_SET_INBAND_FEC_REQUEST, 1) == OPUS_OK);
        check("configure packet loss", encoder.configure(encoderInstance, OPUS_SET_PACKET_LOSS_PERC_REQUEST, 10) == OPUS_OK);
        check("configure rejects invalid value",
            encoder.configure(encoderInstance, OPUS_SET_PACKET_LOSS_PERC_REQUEST, 1000) == OPUS_BAD_ARG);
        check("configure without instance", encoder.configure(0, OPUS_SET_BITRATE_REQUEST, 96000) == 0);

        ShortBuffer pcm = directShorts(frameSize * 2);
        for (int i = 0; i < frameSize; i++) {
            short sample = (short) (Short.MAX_VALUE * 0.5 * Math.sin(2 * Math.PI * 440 * i / 48000.0));
            pcm.put(i * 2, sample);
            pcm.put(i * 2 + 1, sample);
        }

        ByteBuffer packet = ByteBuffer.allocateDirect(4096);
        int packetSize = encoder.encode(encoderInstance, pcm, frameSize, packet, packet.capacity());
        check("encoded packet (" + packetSize + " bytes)", packetSize > 0);
        encoder.destroy(encoderInstance);

        long decoderInstance = decoder.create(48000, 2);
        check("decoder created", decoderInstance != 0);
        ShortBuffer decoded = directShorts(frameSize * 2);
        int decodedSamples = decoder.decode(decoderInstance, packet, Math.max(packetSize, 0), decoded, frameSize);
        check("decoded " + decodedSamples + " samples", decodedSamples == frameSize);
        decoder.destroy(decoderInstance);
    }

    private static void testAac() {
        AacDecoderLibrary aac = new AacDecoderLibrary();
        long instance = aac.create(0); // TT_MP4_RAW
        check("decoder created", instance != 0);
        // AudioSpecificConfig: AAC LC, 44100 Hz, stereo
        check("configure", aac.configure(instance, new byte[] { 0x12, 0x10 }) == 0);
        aac.destroy(instance);
    }

    private static void testMp3() {
        Mp3DecoderLibrary mp3 = new Mp3DecoderLibrary();
        long instance = mp3.create();
        check("decoder created", instance != 0);

        // MPEG 1 layer III, 128 kbps, 44100 Hz, stereo frames without data: decode to silence
        int frameLength = 417;
        int frames = 8;
        ByteBuffer input = ByteBuffer.allocateDirect(frameLength * frames);
        for (int i = 0; i < frames; i++) {
            input.put(i * frameLength, (byte) 0xFF);
            input.put(i * frameLength + 1, (byte) 0xFB);
            input.put(i * frameLength + 2, (byte) 0x90);
            input.put(i * frameLength + 3, (byte) 0x00);
        }

        ShortBuffer output = directShorts(1152 * 2 * frames);
        int outputBytes = output.capacity() * 2;
        int produced = 0;
        int result = mp3.decode(instance, input, input.capacity(), output, outputBytes);
        for (int i = 0; i < 16 && produced == 0; i++) {
            if (result > 0) {
                produced = result;
            } else if (result != -10 && result != -11) { // MPG123_NEED_MORE, MPG123_NEW_FORMAT
                break;
            } else {
                result = mp3.decode(instance, input, 0, output, outputBytes);
            }
        }

        check("decoded " + produced + " bytes (last result " + result + ")", produced > 0);
        mp3.destroy(instance);
    }

    private static void testVorbis() {
        VorbisDecoderLibrary vorbis = new VorbisDecoderLibrary();
        long instance = vorbis.create();
        check("decoder created", instance != 0);
        vorbis.destroy(instance);
    }

    private static void testSampleRate() {
        SampleRateLibrary sampleRate = new SampleRateLibrary();

        // SRC_SINC_BEST_QUALITY, SRC_SINC_MEDIUM_QUALITY, SRC_SINC_FASTEST, SRC_ZERO_ORDER_HOLD, SRC_LINEAR
        for (int type = 0; type <= 4; type++) {
            long instance = sampleRate.create(type, 2);
            check("converter " + type + " created", instance != 0);

            float[] in = new float[4410 * 2];
            for (int i = 0; i < 4410; i++) {
                in[i * 2] = in[i * 2 + 1] = (float) Math.sin(2 * Math.PI * 440 * i / 44100.0);
            }

            float[] out = new float[4800 * 2 + 256];
            int[] progress = new int[2];
            // lengths are in frames
            int result = sampleRate.process(instance, in, 0, in.length / 2, out, 0, out.length / 2, true, 48000.0 / 44100.0, progress);
            check("converter " + type + " processed (result " + result + ", used " + progress[0] +
                ", generated " + progress[1] + ")", result == 0 && progress[0] > 0 && progress[1] > 0);

            sampleRate.reset(instance);
            sampleRate.destroy(instance);
        }
    }

    private static void testStatistics() {
        long[] times = new long[5];
        new CpuStatisticsLibrary().getSystemTimes(times);
        check("system times", times[0] > 0); // SYSTEM_TOTAL
    }

    private static ShortBuffer directShorts(int count) {
        return ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder()).asShortBuffer();
    }

    private static void run(String name, Runnable test) {
        System.out.println("[" + name + "]");
        try {
            test.run();
        } catch (Throwable e) {
            failures++;
            System.out.println("  FAIL: " + e);
            e.printStackTrace(System.out);
        }
    }

    private static void check(String what, boolean ok) {
        System.out.println("  " + (ok ? "ok  " : "FAIL") + "  " + what);
        if (!ok) {
            failures++;
        }
    }
}
