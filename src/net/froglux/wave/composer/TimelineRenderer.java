package net.froglux.wave.composer;

import java.util.Arrays;

import net.froglux.wave.sound.ClipRenderer;
import net.froglux.wave.sound.Sampler;

public class TimelineRenderer {
	public static long frameAtMs(long timeMs, int sampleRate) {
		return Math.round(timeMs * (double) sampleRate / 1000);
	}

	public static float[] render(MixSnapshot snapshot, long startFrame, int frameCount) {
		float[] result = new float[frameCount];
		render(snapshot, startFrame, result, 0, frameCount);
		return result;
	}

	public static void render(MixSnapshot snapshot, long startFrame, float[] dest, int offset, int frameCount) {
		int outEnd = offset + frameCount;
		Arrays.fill(dest, offset, outEnd, 0f);

		if (frameCount <= 0) {
			return;
		}

		int sampleRate = snapshot.outputFormat().sampleRate();
		long timelineEndFrame = frameAtMs(snapshot.durationMs(), sampleRate);
		if (startFrame >= timelineEndFrame) {
			return;
		}

		long endFrame = Math.min(startFrame + frameCount, timelineEndFrame);

		boolean anySolo = false;
		for (TrackSnapshot track : snapshot.tracks()) {
			if (track.solo()) {
				anySolo = true;
				break;
			}
		}

		for (TrackSnapshot track : snapshot.tracks()) {
			if (track.muted() || (anySolo && !track.solo()) || track.volume() == 0) {
				continue;
			}

			for (TrackClip trackClip : track.clips()) {
				long clipStart = frameAtMs(trackClip.startMs(), sampleRate);
				long clipEnd = frameAtMs(trackClip.endMs(), sampleRate);

				long from = Math.max(startFrame, clipStart);
				long to = Math.min(endFrame, clipEnd);
				if (from >= to) {
					continue;
				}

				Sampler sampler = ClipRenderer.sampler(trackClip.clip(), sampleRate, trackClip.sourceOffsetMs());
				for (long frame = from; frame < to; frame++) {
					int index = offset + (int) (frame - startFrame);
					dest[index] += (float) (sampler.sampleAt(frame - clipStart) * track.volume());
				}
			}
		}

		double masterGain = snapshot.masterVolume();
		if (masterGain != 1) {
			for (int i = offset; i < outEnd; i++) {
				dest[i] *= (float) masterGain;
			}
		}
	}
}
