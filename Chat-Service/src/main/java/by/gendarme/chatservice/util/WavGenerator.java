package by.gendarme.chatservice.util;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Generates a short, valid PCM WAV tone so the mock TTS provider returns
 * something the browser can actually play.
 */
public final class WavGenerator {

    private static final int SAMPLE_RATE = 16_000;
    private static final int CHANNELS = 1;
    private static final int BITS_PER_SAMPLE = 16;

    private WavGenerator() {
    }

    public static byte[] tone(double seconds) {
        int samples = (int) (SAMPLE_RATE * Math.max(0.1, seconds));
        ByteArrayOutputStream pcm = new ByteArrayOutputStream(samples * 2);
        for (int i = 0; i < samples; i++) {
            double t = (double) i / SAMPLE_RATE;
            double frequency = 440.0 + 110.0 * Math.sin(2 * Math.PI * 1.5 * t);
            double envelope = Math.min(1.0, Math.min(t * 8, (seconds - t) * 8));
            double value = Math.sin(2 * Math.PI * frequency * t) * 0.25 * Math.max(0, envelope);
            short sample = (short) (value * Short.MAX_VALUE);
            pcm.write(sample & 0xff);
            pcm.write((sample >> 8) & 0xff);
        }
        byte[] audio = pcm.toByteArray();

        int dataSize = audio.length;
        int byteRate = SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8;
        int blockAlign = CHANNELS * BITS_PER_SAMPLE / 8;

        ByteBuffer buffer = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN);
        buffer.put("RIFF".getBytes());
        buffer.putInt(36 + dataSize);
        buffer.put("WAVE".getBytes());
        buffer.put("fmt ".getBytes());
        buffer.putInt(16);
        buffer.putShort((short) 1);
        buffer.putShort((short) CHANNELS);
        buffer.putInt(SAMPLE_RATE);
        buffer.putInt(byteRate);
        buffer.putShort((short) blockAlign);
        buffer.putShort((short) BITS_PER_SAMPLE);
        buffer.put("data".getBytes());
        buffer.putInt(dataSize);
        buffer.put(audio);
        return buffer.array();
    }
}
