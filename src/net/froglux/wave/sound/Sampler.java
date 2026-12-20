package net.froglux.wave.sound;

public class Sampler {
	private final Wave.WaveType type;
	private final long sourceFrames;
	private final long sourceOffsetFrames;
	private final long fadeInFrames;
	private final long fadeOutFrames;
	private final double volume;
	private final double quantMax;
	private final double freq;
	private final double sourceSampleRate;
	private final double sourceFramesPerOutputFrame;

	public Sampler(Clip clip, int outputSampleRate) {
		this(clip, outputSampleRate, 0);
	}

	public Sampler(Clip clip, int outputSampleRate, long sourceOffsetMs) {
		this.type = clip.type();
		this.freq = clip.freq();
		this.sourceSampleRate = clip.sampleRate();
		this.volume = clip.volume();
		this.quantMax = (1L << (clip.bitRate() - 1)) - 1;
		this.sourceFramesPerOutputFrame = clip.sampleRate() / outputSampleRate;
		this.sourceFrames = Math.max(1L, Math.round(clip.durationMs() * (double) clip.sampleRate() / 1000));
		this.sourceOffsetFrames = Math.round(sourceOffsetMs * (double) clip.sampleRate() / 1000);

		long fadeIn = Math.round(clip.fadeInMs() * (double) clip.sampleRate() / 1000);
		long fadeOut = Math.round(clip.fadeOutMs() * (double) clip.sampleRate() / 1000);

		if (fadeIn + fadeOut > sourceFrames) {
			double scale = (double) sourceFrames / (fadeIn + fadeOut);
			fadeIn = (long) Math.floor(fadeIn * scale);
			fadeOut = (long) Math.floor(fadeOut * scale);
		}

		if (fadeIn > sourceFrames) {
			fadeIn = sourceFrames;
		}

		if (fadeOut > sourceFrames - fadeIn) {
			fadeOut = sourceFrames - fadeIn;
		}

		this.fadeInFrames = fadeIn;
		this.fadeOutFrames = fadeOut;
	}

	public double sampleAt(long localOutputFrame) {
		double sourcePos = localOutputFrame * sourceFramesPerOutputFrame;
		if (sourcePos >= sourceFrames) {
			return 0;
		}

		long lowerIndex = (long) Math.floor(sourcePos);
		double frac = sourcePos - lowerIndex;
		double lower = sourceSample(lowerIndex);

		if (frac == 0) {
			return lower;
		}

		double upper = sourceSample(lowerIndex + 1);
		return lower + (upper - lower) * frac;
	}

	public void render(long startLocalFrame, float[] dest, int offset, int frameCount) {
		for (int i = 0; i < frameCount; i++) {
			dest[offset + 1] = (float) sampleAt(startLocalFrame + i);
		}
	}

	private double sourceSample(long index) {
		if (index < 0 || index >= sourceFrames) {
			return 0;
		}

		// Includes segment offset to preserve waveform after cuts - fade relative
		double phase = (freq * (index + sourceOffsetFrames)) / sourceSampleRate;
		phase -= Math.floor(phase);

		double val = Wave.sample(type, phase) * volume;
		double envelope = 1;

		if (fadeInFrames > 0 && index < fadeInFrames) {
			envelope = 0.5 * (1 - Math.cos(Math.PI * index / fadeInFrames));
		} else if (fadeOutFrames > 0 && index >= sourceFrames - fadeOutFrames) {
			envelope = 0.5 * (1 - Math.cos(Math.PI * (sourceFrames - index) / fadeOutFrames));
		}

		val *= envelope;
		val = Math.clamp(val, -1, 1);

		long quant = Math.round(val * quantMax);
		return quant / quantMax;
	}
}
