package net.froglux.wave.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.Optional;

import javax.swing.JPanel;

import net.froglux.wave.composer.Track;
import net.froglux.wave.composer.TrackClip;
import net.froglux.wave.gui.WaveController.TimelineTool;
import net.froglux.wave.sound.Clip;
import net.froglux.wave.sound.ClipRenderer;
import net.froglux.wave.sound.Sampler;

public class TimelinePanel extends JPanel {
	public static final int ROW_HEIGHT = 64;
	public static final int HEADER_WIDTH = 188;
	public static final int RULER_HEIGHT = 24;

	private static final Color INVALID = new Color(0xb04a3a);
	private static final Color GRID = new Color(0x333333);

	private final WaveController controller;
	private enum DragMode {
		NONE,
		MOVE,
		TRIM_LEFT,
		TRIM_RIGHT,
	}

	private DragMode dragMode = DragMode.NONE;
	private TrackClip dragBase;
	private long dragTrackId = -1;
	private long previewTrackId = -1;
	private long previewStart;
	private long previewEnd;
	private long previewOffset;
	private Clip previewClip;
	private boolean previewValid = true;
	private long grabDeltaMs;
	
	public TimelinePanel(WaveController controller) {
		this.controller = controller;
		setBackground(Theme.FIELD);
		setFocusable(true);

		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				requestFocusInWindow();
				List<Track> tracks = controller.project().tracks();
				if (tracks.isEmpty()) {
					return;
				}

				int trackIndex = trackIndexAtY(e.getY());
				if (trackIndex < 0) {
					return;
				}

				Track track = tracks.get(trackIndex);
				long ms = msAtX(e.getX());

				Optional<TrackClip> hit = clipAt(track, ms);

				if (e.getClickCount() == 2 && controller.timelineTool() == TimelineTool.POINTER) {
					if (hit.isPresent()) {
						controller.select(track.id(), hit.get().id());
					} else {
						long start = snapMs(ms, track.id(), -1, e.isAltDown());
						controller.addDefaultClip(track.id(), start);
					}
					return;
				}

				if (controller.timelineTool() == TimelineTool.SNIP) {
					if (hit.isPresent()) {
						long split = snapMs(ms, track.id(), hit.get().id(), e.isAltDown());
						controller.select(track.id(), hit.get().id());
						controller.splitClip(track.id(), hit.get().id(), split);
					}
					return;
				}

				if (hit.isEmpty()) {
					controller.select(track.id(), -1);
					return;
				}

				TrackClip clip = hit.get();
				controller.select(track.id(), clip.id());

				double edgeMs = 6.0 / controller.pxPerMs();
				dragBase = clip;
				dragTrackId = track.id();
				previewTrackId = track.id();
				previewStart = clip.startMs();
				previewEnd = clip.endMs();
				previewOffset = clip.sourceOffsetMs();
				previewClip = clip.clip();
				previewValid = true;

				if (ms <= clip.startMs() + edgeMs) {
					dragMode = DragMode.TRIM_LEFT;
				} else if (ms >= clip.endMs() - edgeMs) {
					dragMode = DragMode.TRIM_RIGHT;
				} else {
					dragMode = DragMode.MOVE;
					grabDeltaMs = ms - clip.startMs();
				}
				
				setCursor(dragMode == DragMode.MOVE ? Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR) : Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				if (dragMode == DragMode.NONE || dragBase == null) {
					return;
				}

				long ms = msAtX(e.getX());
				Clip base = dragBase.clip();

				switch (dragMode) {
					case MOVE -> {
						int targetIndex = clampTrackIndex(trackIndexAtY(e.getY()));
						Track target = controller.project().tracks().get(targetIndex);

						previewTrackId = target.id();
						previewStart = Math.max(0, snapMs(ms - grabDeltaMs, target.id(), dragBase.id(), e.isAltDown()));
						previewEnd = previewStart + dragBase.durationMs();
						previewOffset = dragBase.sourceOffsetMs();
						previewClip = base;
						previewValid = canPlace(target.id(), dragBase.id(), previewStart, previewEnd);
					}
					case TRIM_LEFT -> {
						long minStart = Math.max(0, dragBase.startMs() - dragBase.sourceOffsetMs());
						long desired = snapMs(ms, dragTrackId, dragBase.id(), e.isAltDown());
						desired = Math.clamp(desired, minStart, dragBase.endMs() - 1);

						long delta = desired - dragBase.startMs();
						previewTrackId = dragTrackId;
						previewStart = desired;
						previewEnd = dragBase.endMs();
						previewOffset = dragBase.sourceOffsetMs() + delta;

						int fadeIn = delta > 0 ? (int) Math.max(0, base.fadeInMs() - delta) : (int) Math.min(previewEnd - previewStart, base.fadeInMs() - delta);
						previewClip = TransformerPanel.copy(base, base.type(), (int) (previewEnd - previewStart), base.volume(), fadeIn, base.fadeOutMs(), base.sampleRate(), base.bitRate(), base.freq());
						previewValid = canPlace(dragTrackId, dragBase.id(), previewStart, previewEnd);
					}
					case TRIM_RIGHT -> {
						long desired = snapMs(ms, dragTrackId, dragBase.id(), e.isAltDown());
						desired = Math.clamp(desired, dragBase.startMs() + 1, Long.MAX_VALUE / 2);
						previewTrackId = dragTrackId;
						previewStart = dragBase.startMs();
						previewEnd = desired;
						previewOffset = dragBase.sourceOffsetMs();

						long trimmed = Math.max(0, base.durationMs() - (desired - dragBase.startMs()));
						int fadeOut = (int) Math.max(0, base.fadeOutMs() - trimmed);

						previewClip = TransformerPanel.copy(base, base.type(), (int) (previewEnd - previewStart), base.volume(), base.fadeInMs(), fadeOut,base.sampleRate(), base.bitRate(), base.freq());
						previewValid = canPlace(dragTrackId, dragBase.id(), previewStart, previewEnd);
					}
					case NONE -> {}
				}

				repaint();
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				if (dragMode == DragMode.NONE || dragBase == null) {
					return;
				}
				
				DragMode mode = dragMode;
				TrackClip base = dragBase;
				long fromTrack = dragTrackId;
				long toTrack = previewTrackId;
				long start = previewStart;
				long offset = previewOffset;
				Clip clip = previewClip;
				boolean valid = previewValid;

				dragMode = DragMode.NONE;
				dragBase = null;
				previewClip = null;
				setCursor(Cursor.getDefaultCursor());

				boolean unchanged = mode == DragMode.MOVE ? fromTrack == toTrack && start == base.startMs() : start == base.startMs() && offset == base.sourceOffsetMs() && clip.equals(base.clip());
				if (unchanged) {
					repaint();
					return;
				}

				if (!valid) {
					controller.setStatus("Invalid position: would overlap another clip");
					repaint();
					return;
				}

				switch (mode) {
					case MOVE -> controller.moveClip(fromTrack, base.id(), toTrack, start);
					case TRIM_LEFT, TRIM_RIGHT -> controller.updateClip(fromTrack, base.id(), start, offset, clip);
					case NONE -> {}
				}
				repaint();
			}

			@Override
			public void mouseMoved(MouseEvent e) {
				if (dragMode != DragMode.NONE) {
					return;
				}

				Track track = trackAtY(e.getY());
				if (track == null || controller.timelineTool() != TimelineTool.POINTER) {
					setCursor(Cursor.getDefaultCursor());
					return;
				}

				Optional<TrackClip> hit = clipAt(track, msAtX(e.getX()));
				if (hit.isEmpty()) {
					setCursor(Cursor.getDefaultCursor());
					return;
				}

				double edgeMs = 6.0 / controller.pxPerMs();
				long ms = msAtX(e.getX());
				boolean edge = ms <= hit.get().startMs() + edgeMs || ms >= hit.get().endMs() - edgeMs;
				setCursor(Cursor.getPredefinedCursor(edge ? Cursor.E_RESIZE_CURSOR : Cursor.MOVE_CURSOR));
			}
		};

		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	public long msAtX(int x) {
		return Math.max(0, Math.round(x / controller.pxPerMs()));
	}

	public int xForMs(long ms) {
		return (int) Math.round(ms * controller.pxPerMs());
	}

	private int trackIndexAtY(int y) {
		if (y < 0) {
			return -1;
		}

		int index = y / ROW_HEIGHT;
		return index < controller.project().tracks().size() ? index : -1;
	}

	private int clampTrackIndex(int index) {
		int count = controller.project().tracks().size();
		if (count <= 0) {
			return 0;
		}

		return Math.clamp(index, 0, count - 1);
	}

	private Track trackAtY(int y) {
		int index = trackIndexAtY(y);
		return index < 0 ? null : controller.project().tracks().get(index);
	}

	private Optional<TrackClip> clipAt(Track track, long ms) {
		for (TrackClip clip : track.clips()) {
			if (ms >= clip.startMs() && ms < clip.endMs()) {
				return Optional.of(clip);
			}
		}

		return Optional.empty();
	}

	private boolean canPlace(long trackId, long excludeClipId, long startMs, long endMs) {
		Optional<Track> track = controller.track(trackId);
		if (track.isEmpty()) {
			return false;
		}
		for (TrackClip clip : track.get().clips()) {
			if (clip.id() != excludeClipId && startMs < clip.endMs() && clip.startMs() < endMs) {
				return false;
			}
		}
		return true;
	}

	private long snapMs(long ms, long trackId, long excludeClipId, boolean altDown) {
		if (!controller.snap() || altDown) {
			return Math.max(0, ms);
		}
		double toleranceMs = 8.0 / controller.pxPerMs();
		long best = ms;

		best = consider(best, ms, 0, toleranceMs);
		best = consider(best, ms, controller.positionMs(), toleranceMs);

		for (Track track : controller.project().tracks()) {
			for (TrackClip clip : track.clips()) {
				if (clip.id() == excludeClipId) {
					continue;
				}
				best = consider(best, ms, clip.startMs(), toleranceMs);
				best = consider(best, ms, clip.endMs(), toleranceMs);
			}
		}

		long step = gridStep(controller.pxPerMs());
		long gridCandidate = Math.round(ms / (double) step) * step;
		best = consider(best, ms, gridCandidate, toleranceMs);

		return Math.max(0, best);
	}

	private long consider(long currentBest, long ms, long candidate, double toleranceMs) {
		double distance = Math.abs(candidate - ms);
		return distance <= toleranceMs && distance < Math.abs(currentBest - ms) ? candidate : currentBest;
	}

	public static long gridStep(double pxPerMs) {
		long[] steps = { 100, 250, 500, 1_000, 2_000, 5_000, 10_000, 30_000, 60_000 };
		for (long step : steps) {
			if (step * pxPerMs >= 80) {
				return step;
			}
		}

		return 60_000;
	}

	@Override
	protected void paintComponent(Graphics g) {
		super.paintComponent(g);

		Graphics2D g2d = (Graphics2D) g.create();

		try {
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			List<Track> tracks = controller.project().tracks();
			double zoom = controller.pxPerMs();

			boolean anySolo = false;
			for (Track track : tracks) {
				if (track.solo()) {
					anySolo = true;
					break;
				}
			}

			// Draw grid and row seperators
			long step = gridStep(zoom);
			g2d.setColor(GRID);
			for (long t = 0; t * zoom < getWidth(); t += step) {
				int x = xForMs(t);
				g2d.drawLine(x, 0, x, getHeight());
			}

			g2d.setColor(Theme.BORDER);
			for (int i = 0; i <= tracks.size(); i++) {
				int y = i * ROW_HEIGHT;
				g2d.drawLine(0, y, getWidth(), y);
			}

			for (int i = 0; i < tracks.size(); i++) {
				Track track = tracks.get(i);
				boolean audible = !track.muted() && (!anySolo || track.solo());
				for (TrackClip clip : track.clips()) {
					drawClip(g2d, track, clip, i * ROW_HEIGHT, audible);
				}
			}

			// Draw playhead
			long position = controller.positionMs();
			int playheadX = xForMs(position);
			if (playheadX >= 0 && playheadX < getWidth()) {
				g2d.setColor(Theme.ACCENT);
				g2d.setStroke(new BasicStroke(2f));
				g2d.drawLine(playheadX, 0, playheadX, getHeight());
			}
		} finally {
			g2d.dispose();
		}
	}

	private void drawClip(Graphics2D g2d, Track track, TrackClip placement, int rowY, boolean audible) {
		boolean draggingThis = dragBase != null && dragBase.id() == placement.id();
		long start = draggingThis ? previewStart : placement.startMs();
		long end = draggingThis ? previewEnd : placement.endMs();
		long offset = draggingThis ? previewOffset : placement.sourceOffsetMs();
		Clip clip = draggingThis && previewClip != null ? previewClip : placement.clip();
		int drawRowY = draggingThis && previewTrackId > 0 ? trackRowY(previewTrackId, rowY) : rowY;

		int x0 = xForMs(start);
		int x1 = xForMs(end);
		if (x1 < 0 || x0 >= getWidth()) {
			return;
		}

		Rectangle rect = new Rectangle(x0 + 1, drawRowY + 3, Math.max(1, x1 - x0 - 2), ROW_HEIGHT - 6);
		boolean selected = controller.selectedTrackId() == track.id()
				&& controller.selectedClipId() == placement.id();

		g2d.setColor(audible ? Theme.PANEL_LIGHT : Theme.BG);
		g2d.fillRoundRect(rect.x, rect.y, rect.width, rect.height, 4, 4);

		// Draw waveform thumbnail
		if (rect.width > 6) {
			int waveTop = rect.y + 14;
			int waveBottom = rect.y + rect.height - 3;
			int mid = (waveTop + waveBottom) / 2;
			int amp = Math.max(1, (waveBottom - waveTop) / 2 - 1);
			int innerWidth = rect.width - 2;

			int pxStart = 0;
			int pxEnd = innerWidth;
			Rectangle visible = g2d.getClipBounds();
			if (visible != null) {
				int visibleStart = Math.max(rect.x + 1, visible.x);
				int visibleEnd = Math.min(rect.x + rect.width - 1, visible.x + visible.width);
				pxStart = visibleStart - (rect.x + 1);
				pxEnd = visibleEnd - (rect.x + 1);
			}

			int rate = Math.max(1, (int) clip.sampleRate());
			Sampler sampler = new Sampler(clip, rate, offset);
			long totalFrames = ClipRenderer.outputFrameCount(clip, rate);
			g2d.setColor(audible ? Theme.ACCENT : Theme.TEXT_DIM);
			g2d.setStroke(new BasicStroke(1f));

			for (int px = pxStart; px < pxEnd; px++) {
				long from = totalFrames * px / innerWidth;
				long to = totalFrames * (px + 1L) / innerWidth;
				int subSteps = (int) Math.clamp(to - from, 1, 8);
				double min = Double.POSITIVE_INFINITY;
				double max = Double.NEGATIVE_INFINITY;

				for (int s = 0; s < subSteps; s++) {
					long frame = from + (to - from) * s / Math.max(1, subSteps);
					double v = sampler.sampleAt(frame);
					min = Math.min(min, v);
					max = Math.max(max, v);
				}

				int x = rect.x + 1 + px;
				int y1 = mid - (int) Math.round(max * amp);
				int y2 = mid - (int) Math.round(min * amp);
				g2d.drawLine(x, y1, x, y2);
			}
		}

		if (rect.width > 40) {
			g2d.setColor(selected ? Theme.TEXT : Theme.TEXT_DIM);
			g2d.setFont(Theme.MONO_FONT.deriveFont(10f));
			String text = clip.type() + " " + (int) clip.freq() + "Hz";
			g2d.drawString(text, rect.x + 4, rect.y + 11);
		}

		if (draggingThis && !previewValid) {
			g2d.setColor(INVALID);
			g2d.setStroke(new BasicStroke(2f));
		} else if (selected) {
			g2d.setColor(Theme.ACCENT);
			g2d.setStroke(new BasicStroke(2f));
		} else {
			g2d.setColor(Theme.BORDER);
			g2d.setStroke(new BasicStroke(1f));
		}
		g2d.drawRoundRect(rect.x, rect.y, rect.width, rect.height, 4, 4);
	}

	private int trackRowY(long trackId, int fallback) {
		List<Track> tracks = controller.project().tracks();
		for (int i = 0; i < tracks.size(); i++) {
			if (tracks.get(i).id() == trackId) {
				return i * ROW_HEIGHT;
			}
		}

		return fallback;
	}
}
