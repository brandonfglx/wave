package net.froglux.wave.gui;

import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import net.froglux.wave.composer.Project;
import net.froglux.wave.composer.Track;
import net.froglux.wave.composer.TrackClip;
import net.froglux.wave.playback.PlaybackEngine;
import net.froglux.wave.playback.PlaybackListener;
import net.froglux.wave.playback.PlaybackState;
import net.froglux.wave.sound.Clip;
import net.froglux.wave.sound.Wave.WaveType;

public class WaveController implements AutoCloseable {
	public enum TimelineTool {
		POINTER,
		SNIP
	}

	public enum TransformerTool {
		FADE,
		VOLUME,
		TRIM
	}

	public static final double MIN_ZOOM = 0.02;
	public static final double MAX_ZOOM = 4;

	private final Project project;
	private final PlaybackEngine playback;
	private final Timer publishTimer;
	private final Timer positionTimer;

	private final CopyOnWriteArrayList<Runnable> changeListeners = new CopyOnWriteArrayList<>();
	private final CopyOnWriteArrayList<Runnable> positionListeners = new CopyOnWriteArrayList<>();
	private final CopyOnWriteArrayList<Consumer<String>> statusListeners = new CopyOnWriteArrayList<>();

	private long selectedTrackId = -1;
	private long selectedClipId = -1;

	private double pxPerMs = 0.15;
	private boolean snap = true;
	private TimelineTool timelineTool = TimelineTool.POINTER;
	private TransformerTool transformerTool = TransformerTool.FADE;

	private String status = "";
	private long lastPositionMs = -1;

	public WaveController() {
		project = new Project("wave");
		Track first = project.addTrack("Track 1");
		selectedTrackId = first.id();

		playback = new PlaybackEngine();
		playback.addListener(new PlaybackListener() {
			@Override
			public void onStateChanged(PlaybackState state) {
				SwingUtilities.invokeLater(WaveController.this::fireChanged);
			}

			@Override
			public void onError(Throwable error) {
				SwingUtilities.invokeLater(() -> setStatus("Playback error: " + error.getMessage()));
			}
		});

		publishTimer = new Timer(120, e -> publishNow());
		publishTimer.setRepeats(false);

		positionTimer = new Timer(33, e -> {
			long position = playback.positionMs();
			if (position != lastPositionMs || playback.state() == PlaybackState.PLAYING) {
				lastPositionMs = position;
				firePositionChanged();
			}
		});
		positionTimer.start();

		playback.setSnapshot(project.snapshot());
	}

	public Project project() {
		return project;
	}

	public PlaybackEngine playback() {
		return playback;
	}

	public long selectedTrackId() {
		return selectedTrackId;
	}

	public long selectedClipId() {
		return selectedClipId;
	}

	public Optional<Track> selectedTrack() {
		return project.findTrack(selectedTrackId);
	}

	public Optional<TrackClip> selectedClip() {
		if (selectedClipId <= 0) {
			return Optional.empty();
		}
		return selectedTrack().flatMap(track -> track.getClip(selectedClipId));
	}

	public Optional<Track> track(long trackId) {
		return project.findTrack(trackId);
	}

	public long durationMs() {
		long end = 0;
		for (Track track : project.tracks()) {
			end = Math.max(end, track.endMs());
		}
		return end;
	}

	public String status() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status == null ? "" : status;
		for (Consumer<String> listener : statusListeners) {
			try {
				listener.accept(this.status);
			} catch (RuntimeException e) {
				e.printStackTrace();
			}
		}
	}

	public void addChangeListener(Runnable listener) {
		changeListeners.add(listener);
	}

	public void addPositionListener(Runnable listener) {
		positionListeners.add(listener);
	}

	public void addStatusListener(Consumer<String> listener) {
		statusListeners.add(listener);
	}

	public void fireChanged() {
		for (Runnable listener : changeListeners) {
			try {
				listener.run();
			} catch (RuntimeException e) {
				e.printStackTrace();
			}
		}
	}

	public void firePositionChanged() {
		for (Runnable listener : positionListeners) {
			try {
				listener.run();
			} catch (RuntimeException e) { e.printStackTrace(); }
		}
	}

	@Override
	public void close() {
		positionTimer.stop();
		publishTimer.stop();
		playback.close();
	}

	public void select(long trackId, long clipId) {
		if (selectedTrackId == trackId && selectedClipId == clipId) {
			return;
		}

		selectedTrackId = trackId;
		selectedClipId = clipId;
		fireChanged();
	}

	public TimelineTool timelineTool() {
		return timelineTool;
	}

	public void setTimelineTool(TimelineTool tool) {
		if (timelineTool != tool) {
			timelineTool = tool;
			fireChanged();
		}
	}

	public TransformerTool transformerTool() {
		return transformerTool;
	}

	public void setTransformerTool(TransformerTool tool) {
		if (transformerTool != tool) {
			transformerTool = tool;
			fireChanged();
		}
	}

	public boolean snap() {
		return snap;
	}

	public void setSnap(boolean snap) {
		if (this.snap != snap) {
			this.snap = snap;
			fireChanged();
		}
	}

	public double pxPerMs() {
		return pxPerMs;
	}

	public void setPxPerMs(double pxPerMs) {
		double clamped = Math.clamp(pxPerMs, MIN_ZOOM, MAX_ZOOM);
		if (Double.compare(clamped, this.pxPerMs) != 0) {
			this.pxPerMs = clamped;
			fireChanged();
		}
	}

	public void zoomIn() {
		setPxPerMs(pxPerMs * 1.25);
	}

	public void zoomOut() {
		setPxPerMs(pxPerMs / 1.25);
	}

	public void fitZoom(int viewportWidthPx) {
		long duration = durationMs();
		if (duration > 0 && viewportWidthPx > 0) {
			setPxPerMs(viewportWidthPx / (double) duration);
		}
	}

	public Track addTrack() {
		Track track = project.addTrack("Track " + (project.tracks().size() + 1));
		selectedTrackId = track.id();
		selectedClipId = -1;
		changed("Track added");
		return track;
	}

	public TrackClip addClip(long trackId, long startMs, Clip clip) {
		Optional<Track> found = project.findTrack(trackId);
		if (found.isEmpty()) {
			setStatus("Track not found");
			return null;
		}
		if (!validateClip(clip)) {
			setStatus("Invalid clip values");
			return null;
		}

		TrackClip added = found.get().addClip(Math.max(0, startMs), clip);
		if (added == null) {
			setStatus("Clip overlaps an existing clip on this track");
			return null;
		}

		selectedTrackId = trackId;
		selectedClipId = added.id();
		changed("Clip added");
		return added;
	}

	public TrackClip addDefaultClip(long trackId, long startMs) {
		return addClip(trackId, startMs, defaultClip());
	}

	public boolean deleteSelected() {
		Optional<Track> track = selectedTrack();
		if (track.isEmpty() || selectedClipId <= 0) {
			setStatus("No clip selected");
			return false;
		}
		if (!track.get().removeClip(selectedClipId)) {
			setStatus("No clip selected");
			return false;
		}
		selectedClipId = -1;
		changed("Clip deleted");
		return true;
	}

	public boolean splitClip(long trackId, long clipId, long splitMs) {
		Optional<Track> found = project.findTrack(trackId);
		if (found.isEmpty()) {
			setStatus("Track not found");
			return false;
		}

		TrackClip right = found.get().splitClip(clipId, splitMs);
		if (right == null) {
			setStatus("Cannot split there");
			return false;
		}

		selectedTrackId = trackId;
		selectedClipId = right.id();
		changed("Clip split");
		return true;
	}

	public boolean moveClip(long trackId, long clipId, long newTrackId, long newStartMs) {
		Optional<Track> source = project.findTrack(trackId);
		Optional<Track> target = project.findTrack(newTrackId);
		if (source.isEmpty() || target.isEmpty()) {
			setStatus("Track not found");
			return false;
		}

		Optional<TrackClip> existing = source.get().getClip(clipId);
		if (existing.isEmpty()) {
			setStatus("Clip not found");
			return false;
		}

		newStartMs = Math.max(0, newStartMs);

		if (trackId == newTrackId) {
			TrackClip moved = source.get().updateClip(clipId, newStartMs, existing.get().clip());
			if (moved == null) {
				setStatus("Move would overlap another clip");
				return false;
			}
		} else {
			TrackClip placed = target.get().addClip(newStartMs, existing.get().sourceOffsetMs(), existing.get().clip());
			if (placed == null) {
				setStatus("Move would overlap another clip");
				return false;
			}
			source.get().removeClip(clipId);
			selectedClipId = placed.id();
		}

		selectedTrackId = newTrackId;
		changed("Clip moved");
		return true;
	}

	public boolean replaceClip(long trackId, long clipId, Clip newClip) {
		Optional<Track> found = project.findTrack(trackId);
		if (found.isEmpty() || !validateClip(newClip)) {
			setStatus("Invalid clip values");
			return false;
		}

		TrackClip updated = found.get().replaceClip(clipId, newClip);
		if (updated == null) {
			setStatus("Edit would overlap another clip");
			return false;
		}

		selectedTrackId = trackId;
		selectedClipId = clipId;
		changed(null);
		return true;
	}

	public boolean replaceSelectedClip(Clip newClip) {
		return replaceClip(selectedTrackId, selectedClipId, newClip);
	}

	public boolean updateClip(long trackId, long clipId, long startMs, long sourceOffsetMs, Clip newClip) {
		Optional<Track> found = project.findTrack(trackId);
		if (found.isEmpty() || !validateClip(newClip)) {
			setStatus("Invalid clip values");
			return false;
		}

		TrackClip updated = found.get().updateClip(clipId, startMs, sourceOffsetMs, newClip);
		if (updated == null) {
			setStatus("Edit would overlap another clip");
			return false;
		}

		selectedTrackId = trackId;
		selectedClipId = clipId;
		changed(null);
		return true;
	}

	public boolean setSelectedVolume(double volume) {
		Optional<TrackClip> selected = selectedClip();
		if (selected.isEmpty()) {
			return false;
		}

		Clip c = selected.get().clip();
		Clip updated = new Clip(c.type(), c.durationMs(), clamp(volume), c.fadeInMs(), c.fadeOutMs(), c.sampleRate(), c.bitRate(), c.freq());
		return replaceSelectedClip(updated);
	}

	public boolean trimStart(long trackId, long clipId, long newStartMs) {
		Optional<Track> found = project.findTrack(trackId);
		if (found.isEmpty() || found.get().trimStart(clipId, newStartMs) == null) {
			setStatus("Cannot trim there");
			return false;
		}

		selectedTrackId = trackId;
		selectedClipId = clipId;
		changed("Clip trimmed");
		return true;
	}

	public boolean trimEnd(long trackId, long clipId, long newEndMs) {
		Optional<Track> found = project.findTrack(trackId);
		if (found.isEmpty() || found.get().trimEnd(clipId, newEndMs) == null) {
			setStatus("Cannot trim there");
			return false;
		}

		selectedTrackId = trackId;
		selectedClipId = clipId;
		changed("Clip trimmed");
		return true;
	}

	public void setTrackVolume(long id, double volume) {
		project.findTrack(id).ifPresent(track -> track.setVolume(clamp(volume)));
		changed(null);
	}

	public void setTrackMuted(long id, boolean muted) {
		project.findTrack(id).ifPresent(track -> track.setMuted(muted));
		changed(null);
	}

	public void setTrackSolo(long id, boolean solo) {
		project.findTrack(id).ifPresent(track -> track.setSolo(solo));
		changed(null);
	}

	public void setTrackName(long id, String name) {
		if (name != null && !name.isBlank()) {
			project.findTrack(id).ifPresent(track -> track.setName(name));
			changed(null);
		}
	}

	public double masterVolume() {
		return project.masterVolume();
	}

	public void setMasterVolume(double volume) {
		project.setMasterVolume(clamp(volume));
		changed(null);
	}

	public PlaybackState playbackState() {
		return playback.state();
	}

	public long positionMs() {
		return playback.positionMs();
	}

	public void play() {
		publishNow();
		playback.play();
		fireChanged();
	}

	public void pause() {
		playback.pause();
		fireChanged();
	}

	public void togglePlay() {
		if (playback.state() == PlaybackState.PLAYING) {
			pause();
		} else {
			play();
		}
	}

	public void stop() {
		playback.stop();
		lastPositionMs = 0;
		fireChanged();
		firePositionChanged();
	}

	public void seek(long positionMs) {
		long clamped = Math.clamp(positionMs, 0, durationMs());
		playback.seek(clamped);
		lastPositionMs = clamped;
		firePositionChanged();
	}

	public void publishNow() {
		publishTimer.stop();
		playback.setSnapshot(project.snapshot());
	}

	private void requestPublish() {
		publishTimer.restart();
	}

	private void changed(String status) {
		if (status != null) {
			setStatus(status);
		}

		fireChanged();
		requestPublish();
	}

	public static Clip defaultClip() {
		return new Clip(WaveType.SINE, 1000, 0.8, 10, 10, 48_000f, 16, 440.0);
	}

	public static boolean validateClip(Clip clip) {
		return clip != null && clip.type() != null && clip.durationMs() > 0 && Double.isFinite(clip.volume()) && clip.volume() >= 0 && clip.volume() <= 1 && clip.fadeInMs() >= 0 && clip.fadeOutMs() >= 0 && Float.isFinite(clip.sampleRate()) && clip.sampleRate() >= 8_000 && clip.sampleRate() <= 384_000 && Clip.isSupportedBitDepth(clip.bitRate()) && Double.isFinite(clip.freq()) && clip.freq() > 0;
	}

	public static double clamp(double val) {
		return Math.clamp(val, 0, 1);
	}

	public static String formatTime(long ms) {
		long clamped = Math.max(0, ms);
		long mins = clamped / 60_000;
		long secs = (clamped % 60_000) / 1_000;
		long millis = clamped % 1_000;
		return "%02d:%02d.%03d".formatted(mins, secs, millis);
	}
}
