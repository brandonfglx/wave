package net.froglux.wave.sound;

public class PcmCodec {

	/// Returns the size of the encoded frame
	public static int encodedSize(int frameCount, PcmFormat format) {
		return frameCount * format.frameSize();
	}

	/// Encodes samples clamped to [-1, 1]. Returns number of bytes written
	/// Pre-condition: 
	public static int encode(float[] samples, int sampleOffset, int frameCount, PcmFormat format, byte[] dest, int destOffset) {
		int bytesWritten = frameCount * format.frameSize();
		long max = (1L << (format.bitDepth() - 1)) - 1;
		int out = destOffset;

		for (int i = 0; i < frameCount; i++) {
			double val = Math.clamp(samples[sampleOffset + i], -1, 1);
			long scaled = Math.round(val * max);

			switch (format.frameSize()) {
				case 1 -> dest[out++] = (byte) scaled;
				case 2 -> {
					dest[out++] = (byte) scaled;
					dest[out++] = (byte) (scaled >>> 8);
				}
				case 3 -> {
					dest[out++] = (byte) scaled;
					dest[out++] = (byte) (scaled >>> 8);
					dest[out++] = (byte) (scaled >>> 16);
				}
				case 4 -> {
					dest[out++] = (byte) scaled;
					dest[out++] = (byte) (scaled >>> 8);
					dest[out++] = (byte) (scaled >>> 16);
					dest[out++] = (byte) (scaled >>> 24);
				}
			}
		}

		return bytesWritten;
	}
}
