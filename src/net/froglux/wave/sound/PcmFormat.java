package net.froglux.wave.sound;

import javax.sound.sampled.AudioFormat;

public record PcmFormat(int sampleRate, int bitDepth) {
	public static final PcmFormat DEFAULT = new PcmFormat(48000, 16);

	public PcmFormat {
		if (!Clip.isSupportedBitDepth(bitDepth)) {
			throw new IllegalArgumentException("PcmFormat: invalid bit depth: " + bitDepth);
		}
	}

	/// Returns number of bytes inside one sample frame
	public int frameSize() {
		return bitDepth / 8;
	}

	public AudioFormat toAudioFormat() {
		return new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, sampleRate, bitDepth, 1, frameSize(), sampleRate, false);
	}
}
