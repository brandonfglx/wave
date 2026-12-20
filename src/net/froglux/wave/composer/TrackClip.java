package net.froglux.wave.composer;

import net.froglux.wave.sound.Clip;

public record TrackClip(long id, long startMs, long sourceOffsetMs, Clip clip) {
	public TrackClip(long id, long startMs, Clip clip) {
		this(id, startMs, 0, clip);
	}
	
	public long durationMs() {
		return clip.durationMs();
	}

	public long endMs() {
		return startMs + clip.durationMs();
	}
}
