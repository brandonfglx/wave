package net.froglux.wave.playback;

public interface PlaybackListener {
	void onStateChanged(PlaybackState state);
	void onError(Throwable error);
}
