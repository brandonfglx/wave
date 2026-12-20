package net.froglux.wave.composer;

import java.util.List;

public record TrackSnapshot(long id, String name, double volume, boolean muted, boolean solo, List<TrackClip> clips) {
	public TrackSnapshot {
		clips = List.copyOf(clips);
	}

	public long endMs() {
		long end = 0;
		for (TrackClip clip : clips) {
			end = Math.max(end, clip.endMs());
		}
		return end;
	}
}
