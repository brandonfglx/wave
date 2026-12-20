package net.froglux.wave.composer;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

import net.froglux.wave.sound.PcmFormat;

@FunctionalInterface
interface Listener {
	void projectChanged(Project project);
}

public class Project {
	private final List<Track> tracks = new ArrayList<>();
	private final CopyOnWriteArrayList<Listener> listeners = new CopyOnWriteArrayList<>();

	private String name;
	private PcmFormat outputFormat;
	private double masterVolume;

	public Project(String name) {
		this(name, PcmFormat.DEFAULT);
	}

	public Project(String name, PcmFormat outputFormat) {
		this.name = name;
		this.outputFormat = outputFormat;
		this.masterVolume = 1;
	}

	public List<Track> tracks() {
		return List.copyOf(tracks);
	}

	public String name() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
		changed();
	}

	public PcmFormat outputFormat() {
		return outputFormat;
	}

	public void setOutputFormat(PcmFormat outputFormat) {
		this.outputFormat = outputFormat;
		changed();
	}

	public double masterVolume() {
		return masterVolume;
	}

	public void setMasterVolume(double masterVolume) {
		this.masterVolume = masterVolume;
		changed();
	}

	public Track addTrack(String name) {
		Track track = new Track(name);
		track.attach(this::changed);
		tracks.add(track);
		changed();
		return track;
	}

	public boolean removeTrack(long id) {
		int ind = findTrackIndex(id);
		if (ind < 0) {
			return false;
		}

		tracks.remove(ind).detach();
		changed();
		return true;
	}

	/// Moves the track with the given id to the newIndex. Returns the moved track or null if a track cannot be found with id.
	public Track moveTrack(long id, int newIndex) {
		int oldIndex = findTrackIndex(id);
		if (oldIndex < 0) {
			return null;
		}

		Track track = tracks.remove(oldIndex);
		tracks.add(newIndex, track);
		changed();
		return track;
	}

	public Optional<Track> findTrack(long id) {
		int ind = findTrackIndex(id);
		return ind < 0 ? Optional.empty() : Optional.of(tracks.get(ind));
	}

	public MixSnapshot snapshot() {
		List<TrackSnapshot> snapshots = new ArrayList<>(tracks.size());
		for (Track track : tracks) {
			snapshots.add(new TrackSnapshot(track.id(), track.name(), track.volume(), track.muted(), track.solo(), track.clips()));
		}
		return new MixSnapshot(outputFormat, masterVolume, snapshots);
	}

	public void addListener(Listener listener) {
		listeners.add(listener);
	}

	public void removeListener(Listener listener) {
		listeners.remove(listener);
	}

	public void changed() {
		for (Listener listener : listeners) {
			listener.projectChanged(this);
		}
	}

	private int findTrackIndex(long id) {
		for (int i = 0; i < tracks.size(); i++) {
			if (tracks.get(i).id() == id) {
				return i;
			}
		}

		return -1;
	}
}
