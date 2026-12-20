package net.froglux.wave.sound;

public class ClipRenderer {
	public static long outputFrameCount(Clip clip, int outputSampleRate) {
		return Math.max(1L, Math.round(clip.durationMs() * (double) outputSampleRate / 1000));
	}

	public static Sampler sampler(Clip clip, int outputSampleRate) {
		return new Sampler(clip, outputSampleRate);
	}

	public static Sampler sampler(Clip clip, int outputSampleRate, long sourceOffsetMs) {
		return new Sampler(clip, outputSampleRate, sourceOffsetMs);
	}
}