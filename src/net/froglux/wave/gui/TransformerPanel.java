package net.froglux.wave.gui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

import net.froglux.wave.composer.TrackClip;
import net.froglux.wave.gui.WaveController.TransformerTool;
import net.froglux.wave.sound.Clip;
import net.froglux.wave.sound.ClipRenderer;
import net.froglux.wave.sound.Sampler;
import net.froglux.wave.sound.Wave.WaveType;

public class TransformerPanel extends JPanel {
	private enum DragKind {
		NONE,
		FADE_IN,
		FADE_OUT,
		VOLUME,
		TRIM_LEFT,
		TRIM_RIGHT
	}

	private final class TransformerCanvas extends JPanel {
		private DragKind dragKind = DragKind.NONE;
		private TrackClip dragBase;
		private long dragTrackId = -1;
		private Clip previewClip;
		private long previewStart;
		private long previewOffset;

		public TransformerCanvas() {
			setBackground(Theme.FIELD);
			setBorder(new EmptyBorder(0, 0, 0, 0));

			MouseAdapter mouse = new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					Optional<TrackClip> selected = controller.selectedClip();
					if (selected.isEmpty()) {
						return;
					}

					DragKind hit = hitTest(e, selected.get().clip());
					if (hit == DragKind.NONE) {
						return;
					}

						dragKind = hit;
					dragBase = selected.get();
					dragTrackId = controller.selectedTrackId();
					previewClip = dragBase.clip();
					previewStart = dragBase.startMs();
					previewOffset = dragBase.sourceOffsetMs();
					updatePreview(e);
					setCursor(hit == DragKind.VOLUME ? Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR) : Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR));
					repaint();
				}

				@Override
				public void mouseDragged(MouseEvent e) {
					if (dragKind != DragKind.NONE) {
						updatePreview(e);
						repaint();
					}
				}

				@Override
				public void mouseReleased(MouseEvent e) {
					if (dragKind == DragKind.NONE) {
						return;
					}
					DragKind kind = dragKind;
					TrackClip base = dragBase;
					Clip clip = previewClip;
					long start = previewStart;
					long offset = previewOffset;
					long trackId = dragTrackId;

					dragKind = DragKind.NONE;
					dragBase = null;
					previewClip = null;
					setCursor(Cursor.getDefaultCursor());

					if (clip == null || base == null) {
						repaint();
						return;
					}
					if (kind == DragKind.TRIM_LEFT || kind == DragKind.TRIM_RIGHT) {
						controller.updateClip(trackId, base.id(), start, offset, clip);
					} else {
						controller.replaceClip(trackId, base.id(), clip);
					}
					repaint();
				}

				@Override
				public void mouseMoved(MouseEvent e) {
					if (dragKind != DragKind.NONE) {
						return;
					}
					Optional<TrackClip> selected = controller.selectedClip();
					if (selected.isEmpty()) {
						setCursor(Cursor.getDefaultCursor());
						return;
					}
					DragKind hit = hitTest(e, selected.get().clip());
					setCursor(switch (hit) {
						case NONE -> Cursor.getDefaultCursor();
						case VOLUME -> Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR);
						default -> Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR);
					});
				}
			};
			addMouseListener(mouse);
			addMouseMotionListener(mouse);
		}

		private Rectangle plot() {
			return new Rectangle(14, 14, Math.max(1, getWidth() - 28), Math.max(1, getHeight() - 44));
		}

		private int xForMs(Rectangle plot, long localMs, long durationMs) {
			double fraction = durationMs <= 0 ? 0 : (double) localMs / durationMs;
			return plot.x + (int) Math.round(fraction * plot.width);
		}

		private long msForX(Rectangle plot, int x, long durationMs) {
			double fraction = Math.clamp((x - plot.x) / (double) plot.width, 0, 1);
			return Math.round(fraction * durationMs);
		}

		private int volumeY(Rectangle plot, double volume) {
			int mid = plot.y + plot.height / 2;
			int amp = plot.height / 2 - 4;
			return mid - (int) Math.round(volume * amp);
		}

		private DragKind hitTest(MouseEvent e, Clip clip) {
			Rectangle plot = plot();
			int mid = plot.y + plot.height / 2;
			int amp = plot.height / 2 - 4;

			return switch (controller.transformerTool()) {
				case FADE -> {
					int inX = xForMs(plot, clip.fadeInMs(), clip.durationMs());
					int outX = xForMs(plot, clip.durationMs() - clip.fadeOutMs(), clip.durationMs());
					int handleY = mid - (int) Math.round(clip.volume() * amp);
					if (Math.hypot(e.getX() - inX, e.getY() - handleY) <= 10) {
						yield DragKind.FADE_IN;
					}
					if (Math.hypot(e.getX() - outX, e.getY() - handleY) <= 10) {
						yield DragKind.FADE_OUT;
					}
					yield DragKind.NONE;
				}
				case VOLUME -> Math.abs(e.getY() - volumeY(plot, clip.volume())) <= 8
						&& e.getX() >= plot.x && e.getX() <= plot.x + plot.width
						? DragKind.VOLUME
						: DragKind.NONE;
				case TRIM -> {
					if (Math.abs(e.getX() - plot.x) <= 8) {
						yield DragKind.TRIM_LEFT;
					}
					if (Math.abs(e.getX() - (plot.x + plot.width)) <= 8) {
						yield DragKind.TRIM_RIGHT;
					}
					yield DragKind.NONE;
				}
			};
		}

		private void updatePreview(MouseEvent e) {
			if (dragBase == null || previewClip == null) {
				return;
			}

			Clip base = dragBase.clip();
			Rectangle plot = plot();
			int mid = plot.y + plot.height / 2;
			int amp = plot.height / 2 - 4;

			switch (dragKind) {
				case FADE_IN -> {
					long local = msForX(plot, e.getX(), base.durationMs());
					int fadeIn = (int) Math.clamp(local, 0, Math.max(0, base.durationMs() - base.fadeOutMs()));
					previewClip = copy(base, base.type(), base.durationMs(), base.volume(), fadeIn,
							base.fadeOutMs(), base.sampleRate(), base.bitRate(), base.freq());
				}
				case FADE_OUT -> {
					long local = msForX(plot, e.getX(), base.durationMs());
					int fadeOut = (int) Math.clamp(base.durationMs() - local, 0,
							Math.max(0, base.durationMs() - base.fadeInMs()));
					previewClip = copy(base, base.type(), base.durationMs(), base.volume(),
							base.fadeInMs(), fadeOut, base.sampleRate(), base.bitRate(), base.freq());
				}
				case VOLUME -> {
					double volume = amp <= 0 ? 0 : Math.clamp((mid - e.getY()) / (double) amp, 0.0, 1.0);
					previewClip = copy(base, base.type(), base.durationMs(), volume, base.fadeInMs(),
							base.fadeOutMs(), base.sampleRate(), base.bitRate(), base.freq());
				}
				case TRIM_LEFT -> {
					long local = msForX(plot, e.getX(), base.durationMs());
					local = Math.min(local, Math.max(0, base.durationMs() - 1));
					previewStart = dragBase.startMs() + local;
					previewOffset = dragBase.sourceOffsetMs() + local;
					int fadeIn = (int) Math.max(0, base.fadeInMs() - local);
					previewClip = copy(base, base.type(), (int) (base.durationMs() - local), base.volume(),
							fadeIn, base.fadeOutMs(), base.sampleRate(), base.bitRate(), base.freq());
				}
				case TRIM_RIGHT -> {
					long local = msForX(plot, e.getX(), base.durationMs());
					local = Math.max(1, local);
					long trimmed = base.durationMs() - local;
					int fadeOut = (int) Math.max(0, base.fadeOutMs() - trimmed);
					previewStart = dragBase.startMs();
					previewOffset = dragBase.sourceOffsetMs();
					previewClip = copy(base, base.type(), (int) local, base.volume(), base.fadeInMs(),
							fadeOut, base.sampleRate(), base.bitRate(), base.freq());
				}
				case NONE -> {}
			}
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			Graphics2D g2d = (Graphics2D) g.create();

			try {
				g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

				Optional<TrackClip> selected = controller.selectedClip();
				Rectangle plot = plot();
				int mid = plot.y + plot.height / 2;
				int amp = plot.height / 2 - 4;

				g2d.setColor(Theme.BORDER);
				g2d.drawRect(plot.x, plot.y, plot.width, plot.height);

				if (selected.isEmpty()) {
					g2d.setColor(Theme.TEXT_DIM);
					g2d.setFont(Theme.UI_FONT);
					String text = "No clip selected";
					int tw = g2d.getFontMetrics().stringWidth(text);
					g2d.drawString(text, plot.x + (plot.width - tw) / 2, mid);
					return;
				}

				TrackClip placement = selected.get();
				Clip clip = previewClip != null ? previewClip : placement.clip();
				long startMs = previewClip != null ? previewStart : placement.startMs();
				long offsetMs = previewClip != null ? previewOffset : placement.sourceOffsetMs();
				long duration = Math.max(1, clip.durationMs());
				
				boolean trimming = previewClip != null && dragBase != null
						&& (dragKind == DragKind.TRIM_LEFT || dragKind == DragKind.TRIM_RIGHT);
				long plotDuration = trimming ? Math.max(1, dragBase.clip().durationMs()) : duration;
				long segmentStartLocal = trimming ? previewStart - dragBase.startMs() : 0;
				long segmentEndLocal = segmentStartLocal + duration;

				g2d.setColor(new Color(0x3a3a3a));
				for (double val : new double[] { -0.5, 0.5 }) {
					int y = mid + (int) Math.round(val * amp);
					g2d.drawLine(plot.x, y, plot.x + plot.width, y);
				}
				g2d.setColor(Theme.BORDER);
				g2d.drawLine(plot.x, mid, plot.x + plot.width, mid);

				long step = gridStep(plotDuration, plot.width);
				g2d.setFont(Theme.MONO_FONT.deriveFont(10f));
				for (long t = 0; t <= plotDuration; t += step) {
					int x = xForMs(plot, t, plotDuration);
					g2d.setColor(new Color(0x3a3a3a));
					g2d.drawLine(x, plot.y, x, plot.y + plot.height);
					g2d.setColor(Theme.TEXT_DIM);
					String label = step < 1_000 ? t + "ms" : (t / 1_000.0) + "s";
					g2d.drawString(label, x + 2, plot.y + plot.height + 14);
				}

				int rate = Math.max(1, (int) clip.sampleRate());
				Sampler sampler = new Sampler(clip, rate, offsetMs);
				long totalFrames = ClipRenderer.outputFrameCount(clip, rate);
				g2d.setColor(Theme.ACCENT);
				g2d.setStroke(new BasicStroke(1f));
				for (int px = 0; px < plot.width; px++) {
					long localFrom = plotDuration * px / plot.width;
					long localTo = plotDuration * (px + 1L) / plot.width;
					if (trimming && (localTo <= segmentStartLocal || localFrom >= segmentEndLocal)) {
						continue;
					}
					long segFrom = Math.clamp(localFrom - segmentStartLocal, 0, duration);
					long segTo = Math.clamp(localTo - segmentStartLocal, 0, duration);
					long from = totalFrames * segFrom / duration;
					long to = totalFrames * segTo / duration;
					int subSteps = (int) Math.clamp(to - from, 1, 16);
					double min = Double.POSITIVE_INFINITY;
					double max = Double.NEGATIVE_INFINITY;
					for (int s = 0; s < subSteps; s++) {
						long frame = from + (to - from) * s / Math.max(1, subSteps);
						double v = sampler.sampleAt(frame);
						min = Math.min(min, v);
						max = Math.max(max, v);
					}
					int x = plot.x + px;
					int y1 = mid - (int) Math.round(max * amp);
					int y2 = mid - (int) Math.round(min * amp);
					g2d.drawLine(x, y1, x, y2);
				}

				g2d.setColor(Theme.TEXT);
				if (clip.fadeInMs() > 0) {
					drawFade(g2d, plot, mid, amp, clip, true, segmentStartLocal, plotDuration);
				}
				if (clip.fadeOutMs() > 0) {
					drawFade(g2d, plot, mid, amp, clip, false, segmentStartLocal, plotDuration);
				}

				switch (controller.transformerTool()) {
					case FADE -> {
						int handleY = mid - (int) Math.round(clip.volume() * amp);
						handle(g2d, xForMs(plot, segmentStartLocal + clip.fadeInMs(), plotDuration), handleY);
						handle(g2d, xForMs(plot, segmentStartLocal + duration - clip.fadeOutMs(), plotDuration), handleY);
					}
					case VOLUME -> {
						int y = volumeY(plot, clip.volume());
						g2d.setColor(Theme.ACCENT);
						g2d.drawLine(plot.x, y, plot.x + plot.width, y);
						handle(g2d, plot.x + plot.width / 2, y);
					}
					case TRIM -> {
						int leftX = xForMs(plot, segmentStartLocal, plotDuration);
						int rightX = xForMs(plot, segmentEndLocal, plotDuration);
						g2d.setColor(Theme.ACCENT);
						g2d.drawLine(leftX, plot.y, leftX, plot.y + plot.height);
						g2d.drawLine(rightX, plot.y, rightX, plot.y + plot.height);
						handle(g2d, leftX, plot.y + 8);
						handle(g2d, rightX, plot.y + 8);
					}
				}

				long position = controller.positionMs();
				if (position >= startMs && position < startMs + duration) {
					long originStart = trimming ? dragBase.startMs() : startMs;
					int x = xForMs(plot, position - originStart, plotDuration);
					g2d.setColor(Theme.TEXT);
					g2d.drawLine(x, plot.y, x, plot.y + plot.height);
				}

				g2d.setColor(Theme.TEXT_DIM);
				g2d.setFont(Theme.MONO_FONT.deriveFont(10f));
				String info = clip.type() + "  " + clip.freq() + " Hz  " + duration + " ms";
				g2d.drawString(info, plot.x + 4, plot.y + 12);
				
				if (offsetMs > 0) {
					String off = "offset " + offsetMs + " ms";
					int tw = g2d.getFontMetrics().stringWidth(off);
					g2d.drawString(off, plot.x + plot.width - tw - 4, plot.y + 12);
				}
			} finally {
				g2d.dispose();
			}
		}

		private void drawFade(Graphics2D g2, Rectangle plot, int mid, int amp, Clip clip, boolean fadeIn,
				long originLocal, long plotDuration) {
			int steps = 40;
			int prevX = 0;
			int prevTop = 0;
			int prevBottom = 0;

			for (int i = 0; i <= steps; i++) {
				double fraction = (double) i / steps;
				double envelope = 0.5 * (1 - Math.cos(Math.PI * fraction));
				long local;

				if (fadeIn) {
					local = Math.round(fraction * clip.fadeInMs());
				} else {
					local = (clip.durationMs() - clip.fadeOutMs()) + Math.round(fraction * clip.fadeOutMs());
					envelope = 0.5 * (1 - Math.cos(Math.PI * (1 - fraction)));
				}

				int x = xForMs(plot, originLocal + local, plotDuration);
				int top = mid - (int) Math.round(envelope * clip.volume() * amp);
				int bottom = mid + (int) Math.round(envelope * clip.volume() * amp);
				
				if (i > 0) {
					g2.drawLine(prevX, prevTop, x, top);
					g2.drawLine(prevX, prevBottom, x, bottom);
				}

				prevX = x;
				prevTop = top;
				prevBottom = bottom;
			}
		}

		private void handle(Graphics2D g2, int x, int y) {
			g2.setColor(Theme.ACCENT);
			g2.fillOval(x - 5, y - 5, 10, 10);
			g2.setColor(Theme.TEXT);
			g2.drawOval(x - 5, y - 5, 10, 10);
		}

		private long gridStep(long durationMs, int widthPx) {
			long[] steps = { 100, 250, 500, 1_000, 2_000, 5_000, 10_000, 30_000, 60_000 };
			double pxPerMs = durationMs <= 0 || widthPx <= 0 ? 1 : widthPx / (double) durationMs;
			for (long step : steps) {
				if (step * pxPerMs >= 80) {
					return step;
				}
			}

			return 60_000;
		}
	}

	private final WaveController controller;
	private final TransformerCanvas canvas;
	private final Map<WaveType, JToggleButton> waveButtons = new EnumMap<>(WaveType.class);
	private final Map<TransformerTool, JToggleButton> toolButtons = new EnumMap<>(TransformerTool.class);
	private boolean updating;

	public TransformerPanel(WaveController controller) {
		super(new BorderLayout());

		this.controller = controller;
		setBackground(Theme.PANEL);
		setBorder(new LineBorder(Theme.BORDER));

		JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		toolbar.setBackground(Theme.PANEL);

		canvas = new TransformerCanvas();
		canvas.setPreferredSize(new Dimension(0, 220));
		add(canvas, BorderLayout.CENTER);

		ButtonGroup waveGroup = new ButtonGroup();
		for (WaveType type : WaveType.values()) {
			JToggleButton button = new JToggleButton(Icons.wave(type, Theme.TEXT));
			Theme.styleToggle(button);
			button.setToolTipText(type.name());
			button.addActionListener(e -> {
				if (updating) {
					return;
				}

				Optional<TrackClip> selected = controller.selectedClip();
				if (selected.isPresent()) {
					Clip c = selected.get().clip();
					if (c.type() != type) {
						controller.replaceSelectedClip(copy(c, type, c.durationMs(), c.volume(), c.fadeInMs(), c.fadeOutMs(), c.sampleRate(), c.bitRate(), c.freq()));
					}
				}
			});
			waveButtons.put(type, button);
			waveGroup.add(button);
			toolbar.add(button);
		}

		toolbar.add(separator());

		ButtonGroup toolGroup = new ButtonGroup();
		for (TransformerTool tool : TransformerTool.values()) {
			JToggleButton button = new JToggleButton(label(tool));
			Theme.styleToggle(button);
			button.addActionListener(e -> controller.setTransformerTool(tool));
			toolButtons.put(tool, button);
			toolGroup.add(button);
			toolbar.add(button);
		}

		toolbar.add(separator());

		JButton fitButton = new JButton("Fit");
		Theme.styleButton(fitButton);
		fitButton.addActionListener(e -> canvas.repaint());
		toolbar.add(fitButton);

		add(toolbar, BorderLayout.NORTH);

		controller.addChangeListener(this::syncToolbar);
		controller.addPositionListener(canvas::repaint);
		syncToolbar();
	}

	private static String label(TransformerTool tool) {
		return switch (tool) {
			case FADE -> "Fade";
			case VOLUME -> "Volume";
			case TRIM -> "Trim";
		};
	}

	private static JPanel separator() {
		JPanel separator = new JPanel();
		separator.setPreferredSize(new Dimension(1, 18));
		separator.setBackground(Theme.BORDER);
		return separator;
	}

	public static Clip copy(Clip c, WaveType type, int durationMs, double volume, int fadeInMs, int fadeOutMs, float sampleRate, int bitRate, double freq) {
		return new Clip(type, durationMs, volume, fadeInMs, fadeOutMs, sampleRate, bitRate, freq);
	}

	private void syncToolbar() {
		updating = true;

		try {
			Optional<TrackClip> selected = controller.selectedClip();
			for (Map.Entry<WaveType, JToggleButton> entry : waveButtons.entrySet()) {
				entry.getValue().setEnabled(selected.isPresent());
				if (selected.isPresent() && selected.get().clip().type() == entry.getKey()) {
					entry.getValue().setSelected(true);
				}
				Theme.refreshToggle(entry.getValue());
			}
			for (Map.Entry<TransformerTool, JToggleButton> entry : toolButtons.entrySet()) {
				entry.getValue().setSelected(controller.transformerTool() == entry.getKey());
				Theme.refreshToggle(entry.getValue());
			}
		} finally {
			updating = false;
		}

		canvas.repaint();
	}
}
