package net.froglux.wave.sound;

import java.util.Objects;

import net.froglux.wave.sound.Wave.WaveType;

public record Clip(WaveType type, int durationMs, double volume, int fadeInMs, int fadeOutMs, float sampleRate, int bitRate, double freq) {
	public Clip {
		Objects.requireNonNull(type, "type");
		if (durationMs <= 0) {
			throw new IllegalArgumentException("durationMs must be positive");
		}
		if (!Double.isFinite(volume) || volume < 0 || volume > 1) {
			throw new IllegalArgumentException("volume must be between 0 and 1");
		}
		if (fadeInMs < 0 || fadeOutMs < 0) {
			throw new IllegalArgumentException("fade times must not be negative");
		}
		if (!Float.isFinite(sampleRate) || sampleRate < 8_000 || sampleRate > 384_000) {
			throw new IllegalArgumentException("sampleRate must be between 8000 and 384000");
		}
		if (!isSupportedBitDepth(bitRate)) {
			throw new IllegalArgumentException("bitRate must be 8, 16, 24, or 32");
		}
		if (!Double.isFinite(freq) || freq <= 0) {
			throw new IllegalArgumentException("freq must be positive");
		}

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
