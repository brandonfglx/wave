package net.froglux.wave.composer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import net.froglux.wave.sound.Clip;

public class Track {
	private static final AtomicLong NEXT_TRACK_ID = new AtomicLong(1);
	private static final AtomicLong NEXT_CLIP_ID = new AtomicLong(1);
	private static final Comparator<TrackClip> BY_START = Comparator.comparingLong(TrackClip::startMs).thenComparingLong(TrackClip::id);

	private final long id;
	private String name;
	private double volume;
	private boolean muted;
	private boolean solo;
	private final List<TrackClip> clips;
	private Runnable changeListener;

	public Track(String name) {
		this.id = NEXT_TRACK_ID.getAndIncrement();
		this.name = name;
		this.volume = 1;
		this.clips = new ArrayList<>();
	}

	public void attach(Runnable changeListener) {
		this.changeListener = changeListener;
	}

	public void detach() {
		this.changeListener = null;
	}

	public long id() {
		return id;
	}

	public String name() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
		changed();
	}

	public double volume() {
		return volume;
	}

	public void setVolume(double volume) {
		this.volume = volume;
		changed();
	}

	public boolean muted() {
		return muted;
	}

	public void setMuted(boolean muted) {
		this.muted = muted;
		changed();
	}

	public boolean solo() {
		return solo;
	}

	public void setSolo(boolean solo) {
		this.solo = solo;
		changed();
	}

	/// Returns an immutable copy of clips
	public List<TrackClip> clips() {
		return List.copyOf(clips);
	}

	public long endMs() {
		long end = 0;
		for (TrackClip clip : clips) {
			end = Math.max(end, clip.endMs());
		}
		return end;
	}

	/// Adds a TrackClip with the given startMs and clip; return null (fails) if the given clip overlaps with another clip in this track
	public TrackClip addClip(long startMs, Clip clip) {
		TrackClip c = new TrackClip(NEXT_CLIP_ID.getAndIncrement(), startMs, clip);
		if (hasOverlap(c)) {
			return null;
		}

		clips.add(c);
		clips.sort(BY_START);
		changed();
		return c;
	}

	public TrackClip addClip(long startMs, long sourceOffsetMs, Clip clip) {
		TrackClip c = new TrackClip(NEXT_CLIP_ID.getAndIncrement(), startMs, sourceOffsetMs, clip);
		if (hasOverlap(c)) {
			return null;
		}

		clips.add(c);
		clips.sort(BY_START);
		changed();
		return c;
	}

	public TrackClip updateClip(long id, long startMs, Clip clip) {
		int ind = findClipIndex(id);
		if (ind < 0) {
			return null;
		}

		return updateClip(id, startMs, clips.get(ind).sourceOffsetMs(), clip);
	}

	public TrackClip updateClip(long id, long startMs, long sourceOffsetMs, Clip clip) {
		int ind = findClipIndex(id);
		if (ind < 0) {
			return null;
		}

		TrackClip old = clips.get(ind);
		TrackClip newClip = new TrackClip(old.id(), startMs, sourceOffsetMs, clip);
		if (hasOverlap(newClip)) {
			return null;
		}

		clips.set(ind, newClip);
		clips.sort(BY_START);
		changed();
		return newClip;
	}

	/// Splits a clip at splitMs and returns the new right clip or null if invalid
	public TrackClip splitClip(long id, long splitMs) {
		int ind = findClipIndex(id);
		if (ind < 0) {
			return null;
		}

		TrackClip old = clips.get(ind);
		if (splitMs <= old.startMs() || splitMs >= old.endMs()) {
			return null;
		}

		Clip c = old.clip();
		long leftDur = splitMs - old.startMs();
		long rightDur = old.endMs() - splitMs;

		Clip leftClip = new Clip(c.type(), (int) leftDur, c.volume(), c.fadeInMs(), 0, c.sampleRate(), c.bitRate(), c.freq());
		Clip rightClip = new Clip(c.type(), (int) rightDur, c.volume(), 0, c.fadeOutMs(), c.sampleRate(), c.bitRate(), c.freq());

		TrackClip left = new TrackClip(old.id(), old.startMs(), old.sourceOffsetMs(), leftClip);
		TrackClip right = new TrackClip(NEXT_CLIP_ID.getAndIncrement(), splitMs, old.sourceOffsetMs() + leftDur, rightClip);

		clips.set(ind, left);
		clips.add(right);
		clips.sort(BY_START);
		changed();
		return right;
	}

	/// Trims a clip from the left. Returns the trimmed clip or null if failed.
	public TrackClip trimStart(long id, long newStartMs) {
		TrackClip old = getClip(id).orElse(null);
		if (old == null || newStartMs <= old.startMs() || newStartMs >= old.endMs()) {
			return null;
		}

		Clip c = old.clip();
		long delta = newStartMs - old.startMs();
		int newFadeIn = (int) Math.max(0, c.fadeInMs() - delta);
		Clip nc = new Clip(c.type(), (int) (c.durationMs() - delta), c.volume(), newFadeIn, c.fadeOutMs(), c.sampleRate(), c.bitRate(), c.freq());
		return updateClip(id, newStartMs, old.sourceOffsetMs() + delta, nc);
	}

	/// Trims a clip from the right. Returns the trimmed clip or null if failed.
	public TrackClip trimEnd(long id, long newEndMs) {
		TrackClip old = getClip(id).orElse(null);
		if (old == null || newEndMs <= old.startMs() || newEndMs >= old.endMs()) {
			return null;
		}

		Clip c = old.clip();
		long newDur = newEndMs - old.startMs();
		long trimmed = c.durationMs() - newDur;
		int newFadeOut = (int) Math.max(0, c.fadeOutMs() - trimmed);
		Clip nc = new Clip(c.type(), (int) newDur, c.volume(), c.fadeInMs(), newFadeOut, c.sampleRate(), c.bitRate(), c.freq());
		return updateClip(id, old.startMs(), old.sourceOffsetMs(), nc);
	}

	public TrackClip replaceClip(long id, Clip clip) {
		TrackClip old = getClip(id).orElse(null);
		if (old == null) {
			return null;
		}
		return updateClip(id, old.startMs(), clip);
	}

	public boolean removeClip(long id) {
		int ind = findClipIndex(id);
		if (ind < 0) {
			return false;
		}

		clips.remove(ind);
		changed();

		return true;
	}

	public Optional<TrackClip> getClip(long id) {
		return findClipIndex(id) < 0 ? Optional.empty() : Optional.of(clips.get(findClipIndex(id)));
	}

	public void clearClips() {
		clips.clear();
		changed();
	}

	private int findClipIndex(long id) {
		for (int i = 0; i < clips.size(); i++) {
			if (clips.get(i).id() == id) {
				return i;
			}
		}

		return -1;
	}

	private boolean hasOverlap(TrackClip clip) {
		for (TrackClip c : clips) {
			if (c.id() != clip.id() && clip.startMs() < c.endMs() && c.startMs() < clip.endMs()) {
				return true;
			}
		}

		return false;
	}

	private void changed() {
		if (changeListener != null) {
			changeListener.run();
		}
	}
}
