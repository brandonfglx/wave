package net.froglux.wave.sound;

import net.froglux.wave.sound.Wave.WaveType;

public record Clip(WaveType type, int durationMs, double volume, int fadeInMs, int fadeOutMs, float sampleRate, int bitRate, double freq) {
	public Clip {
		long totalFade = (long) fadeInMs + fadeOutMs;
		if (totalFade > durationMs) {
			double scale = (double) durationMs / totalFade;
			fadeInMs = (int) Math.floor(fadeInMs * scale);
			fadeOutMs = (int) Math.floor(fadeOutMs * scale);
		}
	}

	public static boolean isSupportedBitDepth(int bitDepth) {
		return bitDepth > 0 && bitDepth <= 32 && bitDepth % 8 == 0;
	}
}
