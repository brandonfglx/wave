package net.froglux.wave.composer;

import java.util.List;

import net.froglux.wave.sound.PcmFormat;

public record MixSnapshot(PcmFormat outputFormat, double masterVolume, List<TrackSnapshot> tracks) {
	public static final MixSnapshot EMPTY = new MixSnapshot(PcmFormat.DEFAULT, 1, List.of());

	public MixSnapshot {
		tracks = List.copyOf(tracks);
	}

	public long durationMs() {
		long end = 0;
		for (TrackSnapshot track : tracks) {
			end = Math.max(end, track.endMs());
		}
		return end;
	}

	public boolean isEmpty() {
		for (TrackSnapshot track : tracks) {
			if (!track.clips().isEmpty()) {
				return false;
			}
		}

		return true;
	}
}