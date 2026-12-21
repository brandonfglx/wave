package net.froglux.wave.playback;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import javax.sound.sampled.LineUnavailableException;

import net.froglux.wave.composer.MixSnapshot;
import net.froglux.wave.composer.TimelineRenderer;
import net.froglux.wave.sound.PcmCodec;
import net.froglux.wave.sound.PcmFormat;

public class PlaybackEngine implements AutoCloseable {
	private static final class Command<T> {
		private Callable<T> action;
		private boolean close;
		private CompletableFuture<T> result = new CompletableFuture<>();

		public Command(Callable<T> action, boolean close) {
			this.action = action;
			this.close = close;
		}

		public void run() {
			try {
				result.complete(action.call());
			} catch (Throwable e) {
				result.completeExceptionally(e);
			}
		}

		public T await() {
			try {
				return result.get();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException("Interrupted while waiting for playback", e);
			} catch (ExecutionException e) {
				Throwable cause = e.getCause();
				if (cause instanceof RuntimeException runtime) {
					throw runtime;
				}
				if (cause instanceof Error error) {
					throw error;
				}
				throw new IllegalStateException("Playback command failed", cause);
			}
		}
	}

	private static final int CHUNK_FRAMES = 512;
	private static final long POLL_WAIT_MS = 2L;

	private final Object lock = new Object();
	private final Deque<Command<?>> commands = new ArrayDeque<>();
	private final CopyOnWriteArrayList<PlaybackListener> listeners = new CopyOnWriteArrayList<>();
	private final AudioSink sink;
	private final ExecutorService notifier = Executors.newSingleThreadExecutor(runnable -> {
		Thread thread = new Thread(runnable, "wave-playback-events");
		thread.setDaemon(true);
		return thread;
	});
	private final Thread worker;

	private final float[] mixBuffer = new float[CHUNK_FRAMES];
	private final byte[] byteBuffer = new byte[CHUNK_FRAMES * 4];

	private volatile PlaybackState state = PlaybackState.STOPPED;
	private volatile long positionFrames;
	private volatile MixSnapshot snapshot = MixSnapshot.EMPTY;

	// Locked
	private boolean closeRequested;
	private Command<Void> closeCommand;

	// Worker thread state
	private PcmFormat openFormat;
	private boolean lineOpen;
	private boolean lineStarted;
	private long baseFrame;
	private long sessionFramesWritten;
	private long timelineEndFrame;

	public PlaybackEngine() {
		this(new SourceDataLineSink());
	}

	public PlaybackEngine(AudioSink sink) {
		this.sink = Objects.requireNonNull(sink, "sink");
		this.worker = new Thread(this::runWorker, "wave-playback");
		this.worker.setDaemon(true);
		this.worker.start();
	}

	public PlaybackState state() {
		return state;
	}

	public long positionMs() {
		MixSnapshot curr = snapshot;
		return Math.round(positionFrames * 1000.0 / curr.outputFormat().sampleRate());
	}

	public long durationMs() {
		return snapshot.durationMs();
	}

	/// Starts playin gfrom the current position. Resumes if paused or does nothing if already playing.
	public void play() {
		submit(this::playCommand);
	}

	/// Pauses playback. Does nothing if already paused.
	public void pause() {
		submit(this::pauseCommand);
	}

	/// Stop playback and resets the position to zero.
	public void stop() {
		submit(this::stopCommand);
	}

	/// Moves the playhead without changing whether it's currently playing or paused.
	public void seek(long positionMs) {
		submit(() -> seekCommand(positionMs));
	}

	/// Replaces the mixed, irrespective of playing or paused, with playback continuing afterwards.
	public void setSnapshot(MixSnapshot snapshot) {
		Objects.requireNonNull(snapshot, "snapshot");
		submit(() -> setSnapshotCommand(snapshot));
	}

	public void addListener(PlaybackListener listener) {
		listeners.add(Objects.requireNonNull(listener, "listener"));
	}

	public void removeListener(PlaybackListener listener) {
		listeners.remove(listener);
	}

	@Override
	public void close() {
		Command<Void> command;
		synchronized (lock) {
			if (closeCommand == null) {
				closeRequested = true;
				closeCommand = new Command<>(this::shutdownCommand, true);
				commands.addLast(closeCommand);
				lock.notifyAll();
			}
			command = closeCommand;
		}

		try {
			command.await();
		} catch (Exception _) {
		} finally {
			notifier.shutdown();
		}
	}

	private <T> T submit(Callable<T> action) {
		Command<T> command = new Command<>(action, false);
		synchronized (lock) {
			if (closeRequested) {
				return null;
			}

			commands.addLast(command);
			lock.notifyAll();
		}

		return command.await();
	}

	private void runWorker() {
		while (true) {
			Command<?> command;
			synchronized (lock) {
				command = commands.pollFirst();
			}

			if (command != null) {
				command.run();
				if (command.close) {
					return;
				}
				continue;
			}

			if (state == PlaybackState.PLAYING) {
				try {
					pumpAudio();
				} catch (RuntimeException e) {
					failPlayback(e);
				}
				continue;
			}

			synchronized (lock) {
				while (commands.isEmpty() && !closeRequested) {
					try {
						lock.wait();
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
						return;
					}
				}
			}
		}
	}

	private Void playCommand() {
		if (state == PlaybackState.PLAYING) {
			return null;
		}

		if (snapshot.isEmpty() || timelineEndFrame == 0) {
			return null;
		}

		long start = state == PlaybackState.PAUSED ? baseFrame : positionFrames;
		if (start < 0 || start >= timelineEndFrame) {
			start = 0;
		}

		try {
			restartLine(start);
		} catch (Exception e) {
			failPlayback(e);
			return null;
		}

		setState(PlaybackState.PLAYING);
		return null;
	}

	private Void pauseCommand() {
		if (state != PlaybackState.PLAYING) {
			return null;
		}

		long pausedAt = audibleFrame();
		if (lineOpen) {
			sink.flush();
		}

		lineStarted = false;
		baseFrame = pausedAt;
		sessionFramesWritten = 0;
		positionFrames = pausedAt;

		setState(PlaybackState.PAUSED);
		return null;
	}

	private Void stopCommand() {
		if (lineOpen) {
			sink.flush();
		}

		lineStarted = false;
		baseFrame = 0;
		sessionFramesWritten = 0;
		positionFrames = 0;

		setState(PlaybackState.STOPPED);
		return null;
	}

	private Void seekCommand(long positionMs) {
		long clampedMs = Math.clamp(positionMs, 0L, snapshot.durationMs());
		PcmFormat format = snapshot.outputFormat();
		long target = TimelineRenderer.frameAtMs(clampedMs, format.sampleRate());
		if (target > timelineEndFrame) {
			target = timelineEndFrame;
		}

		PlaybackState curr = state;

		if (curr == PlaybackState.PLAYING) {
			if (target >= timelineEndFrame) {
				if (lineOpen) {
					sink.flush();
				}

				lineStarted = false;
				baseFrame = target;
				sessionFramesWritten = 0;
				positionFrames = target;
				setState(PlaybackState.STOPPED);
			} else {
				try {
					restartLine(target);
				} catch (Exception e) {
					failPlayback(e);
					return null;
				}
			}
		} else if (curr == PlaybackState.PAUSED) {
			if (lineOpen) {
				sink.flush();
			}

			lineStarted = false;
			baseFrame = target;
			sessionFramesWritten = 0;
			positionFrames = target;

			if (target >= timelineEndFrame) {
				setState(PlaybackState.STOPPED);
			}
		} else {
			baseFrame = target;
			sessionFramesWritten = 0;
			positionFrames = target;
		}

		return null;
	}

	private Void setSnapshotCommand(MixSnapshot newSnapshot) {
		PlaybackState prev = state;
		PcmFormat oldFormat = snapshot.outputFormat();

		long currentFrame = prev == PlaybackState.PLAYING ? audibleFrame() : positionFrames;
		long currentMs = Math.round(currentFrame * 1000.0 / oldFormat.sampleRate());

		PcmFormat newFormat = newSnapshot.outputFormat();
		boolean formatChanged = !newFormat.equals(oldFormat);

		snapshot = newSnapshot;
		timelineEndFrame = TimelineRenderer.frameAtMs(newSnapshot.durationMs(), newFormat.sampleRate());

		long target = TimelineRenderer.frameAtMs(Math.min(currentMs, newSnapshot.durationMs()), newFormat.sampleRate());
		if (target > timelineEndFrame) {
			target = timelineEndFrame;
		}

		if (lineOpen) {
			sink.flush();
		}
		lineStarted = false;
		if (formatChanged) {
			closeLineQuietly();
		}

		baseFrame = target;
		sessionFramesWritten = 0;
		positionFrames = target;

		if (prev == PlaybackState.PLAYING) {
			if (target >= timelineEndFrame) {
				setState(PlaybackState.STOPPED);
			} else {
				try {
					restartLine(target);
				} catch (Exception e) {
					failPlayback(e);
					return null;
				}
			}
		} else if (prev == PlaybackState.PAUSED && target >= timelineEndFrame) {
			setState(PlaybackState.STOPPED);
		}

		return null;
	}

	private Void shutdownCommand() {
		PlaybackState prev = state;
		closeLineQuietly();
		lineStarted = false;
		baseFrame = 0;
		sessionFramesWritten = 0;
		positionFrames = 0;
		state = PlaybackState.STOPPED;

		if (prev != PlaybackState.STOPPED) {
			stateChanged(PlaybackState.STOPPED);
		}
		return null;
	}

	private void pumpAudio() {
		if (state != PlaybackState.PLAYING) {
			return;
		}

		if (!lineOpen) {
			try {
				ensureLine(snapshot.outputFormat());
				sink.flush();
				baseFrame = positionFrames;
				sessionFramesWritten = 0;
				lineStarted = false;
			} catch (Exception e) {
				failPlayback(e);
				return;
			}
		}

		PcmFormat format = snapshot.outputFormat();
		int frameSize = format.frameSize();
		long remaining = timelineEndFrame - (baseFrame + sessionFramesWritten);

		if (remaining <= 0) {
			updatePositionFromSink();
			if (positionFrames >= timelineEndFrame) {
				finish();
			} else {
				waitBriefly();
			}
			return;
		}

		int availableFrames = sink.availableBytes() / frameSize;
		if (availableFrames <= 0) {
			updatePositionFromSink();
			waitBriefly();
			return;
		}

		int frames = (int) Math.min(Math.min(availableFrames, CHUNK_FRAMES), remaining);
		long startFrame = baseFrame + sessionFramesWritten;

		TimelineRenderer.render(snapshot, startFrame, mixBuffer, 0, frames);
		int bytes = PcmCodec.encode(mixBuffer, 0, frames, format, byteBuffer, 0);
		int written = sink.write(byteBuffer, 0, bytes);

		if (written > 0) {
			sessionFramesWritten += written / frameSize;
			if (!lineStarted) {
				sink.start();
				lineStarted = true;
			}
		}

		updatePositionFromSink();

		if (written <= 0) {
			waitBriefly();
		}
	}

	private void finish() {
		if (lineOpen) {
			sink.flush();
		}

		lineStarted = false;
		baseFrame = timelineEndFrame;
		sessionFramesWritten = 0;
		positionFrames = timelineEndFrame;

		setState(PlaybackState.STOPPED);
	}

	private void restartLine(long targetFrame) throws LineUnavailableException {
		ensureLine(snapshot.outputFormat());
		sink.flush();

		baseFrame = targetFrame;
		sessionFramesWritten = 0;
		positionFrames = targetFrame;
		lineStarted = false;
	}

	private void ensureLine(PcmFormat format) throws LineUnavailableException {
		if (lineOpen && format.equals(openFormat)) {
			return;
		}

		closeLineQuietly();
		sink.open(format);
		openFormat = format;
		lineOpen = true;
		lineStarted = false;
	}

	private void closeLineQuietly() {
		if (!lineOpen) {
			return;
		}

		try {
			sink.close();
		} catch (RuntimeException _) {}

		lineOpen = false;
		openFormat = null;
		lineStarted = false;
	}

	private long audibleFrame() {
		updatePositionFromSink();
		return positionFrames;
	}

	private void updatePositionFromSink() {
		if (!lineOpen) {
			return;
		}

		long played = sink.playedFrames();
		if (played < 0) {
			played = 0;
		}

		long pos = baseFrame + played;
		if (pos < baseFrame) {
			pos = baseFrame;
		}
		if (pos > timelineEndFrame) {
			pos = timelineEndFrame;
		}
		positionFrames = pos;
	}

	private void failPlayback(Throwable error) {
		long pos = positionFrames;
		if (lineOpen) {
			try {
				pos = baseFrame + Math.max(0L, sink.playedFrames());
			} catch (RuntimeException _) {}
		}
		pos = Math.max(0L, Math.min(pos, timelineEndFrame));

		closeLineQuietly();
		lineStarted = false;
		baseFrame = pos;
		sessionFramesWritten = 0;
		positionFrames = pos;

		PlaybackState prev = state;
		state = PlaybackState.STOPPED;
		error(error);
		if (prev != PlaybackState.STOPPED) {
			stateChanged(PlaybackState.STOPPED);
		}
	}

	private void waitBriefly() {
		synchronized (lock) {
			if (commands.isEmpty() && !closeRequested && state == PlaybackState.PLAYING) {
				try {
					lock.wait(POLL_WAIT_MS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			}
		}
	}

	private void setState(PlaybackState state) {
		if (this.state == state) {
			return;
		}

		this.state = state;
		stateChanged(state);
	}

	private void stateChanged(PlaybackState state) {
		for (PlaybackListener listener : listeners) {
			try {
				notifier.execute(() -> {
					try {
						listener.onStateChanged(state);
					} catch (RuntimeException _) {}
				});
			} catch (RejectedExecutionException _) {}
		}
	}

	private void error(Throwable error) {
		for (PlaybackListener listener : listeners) {
			try {
				notifier.execute(() -> {
					try {
						listener.onError(error);
					} catch (RuntimeException _) {}
				});
			} catch (RejectedExecutionException _) {}
		}
	}
}
