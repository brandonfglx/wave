package net.froglux.wave.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;

import javax.swing.Icon;

import net.froglux.wave.sound.Wave;
import net.froglux.wave.sound.Wave.WaveType;

public class Icons {
	private enum Kind {
		PLAY,
		PAUSE,
		STOP,
		POINTER,
		SNIP,
		MAGNET,
		FIT,
		ZOOM_IN,
		ZOOM_OUT
	}

	private Icons() {}

	public static Icon play(Color color) {
		return new SimpleIcon(Kind.PLAY, color);
	}

	public static Icon pause(Color color) {
		return new SimpleIcon(Kind.PAUSE, color);
	}

	public static Icon stop(Color color) {
		return new SimpleIcon(Kind.STOP, color);
	}

	public static Icon pointer(Color color) {
		return new SimpleIcon(Kind.POINTER, color);
	}

	public static Icon snip(Color color) {
		return new SimpleIcon(Kind.SNIP, color);
	}

	public static Icon magnet(Color color) {
		return new SimpleIcon(Kind.MAGNET, color);
	}

	public static Icon fit(Color color) {
		return new SimpleIcon(Kind.FIT, color);
	}

	public static Icon zoomIn(Color color) {
		return new SimpleIcon(Kind.ZOOM_IN, color);
	}

	public static Icon zoomOut(Color color) {
		return new SimpleIcon(Kind.ZOOM_OUT, color);
	}

	public static Icon wave(WaveType type, Color color) {
		return new WaveIcon(type, color);
	}

	private static final class SimpleIcon implements Icon {
		private static final int SIZE = 16;

		private final Kind kind;
		private final Color color;

		public SimpleIcon(Kind kind, Color color) {
			this.kind = kind;
			this.color = color;
		}

		@Override
		public int getIconWidth() {
			return SIZE;
		}

		@Override
		public int getIconHeight() {
			return SIZE;
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2d = (Graphics2D) g.create();

			try {
				g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2d.setColor(color);
				g2d.setColor(color);
				g2d.setStroke(new BasicStroke(1.5f));

				switch (kind) {
					case PLAY -> {
						Polygon p = new Polygon(
								new int[] { x + 4, x + 4, x + 13 },
								new int[] { y + 3, y + 13, y + 8 }, 3);
						g2d.fillPolygon(p);
					}
					case PAUSE -> {
						g2d.fillRect(x + 3, y + 3, 3, 10);
						g2d.fillRect(x + 10, y + 3, 3, 10);
					}
					case STOP -> g2d.fillRect(x + 3, y + 3, 10, 10);
					case POINTER -> {
						Polygon p = new Polygon(
								new int[] { x + 4, x + 4, x + 12, x + 8 },
								new int[] { y + 2, y + 13, y + 9, y + 8 }, 4);
						g2d.fillPolygon(p);
					}
					case SNIP -> {
						g2d.drawOval(x + 2, y + 2, 5, 5);
						g2d.drawOval(x + 2, y + 9, 5, 5);
						g2d.drawLine(x + 6, y + 6, x + 14, y + 12);
						g2d.drawLine(x + 6, y + 11, x + 14, y + 4);
					}
					case MAGNET -> {
						g2d.drawArc(x + 3, y + 2, 10, 10, 180, 180);
						g2d.drawLine(x + 3, y + 7, x + 3, y + 13);
						g2d.drawLine(x + 13, y + 7, x + 13, y + 13);
					}
					case FIT -> {
						g2d.drawLine(x + 2, y + 6, x + 2, y + 2);
						g2d.drawLine(x + 2, y + 2, x + 6, y + 2);
						g2d.drawLine(x + 10, y + 2, x + 14, y + 2);
						g2d.drawLine(x + 14, y + 2, x + 14, y + 6);
						g2d.drawLine(x + 14, y + 10, x + 14, y + 14);
						g2d.drawLine(x + 14, y + 14, x + 10, y + 14);
						g2d.drawLine(x + 6, y + 14, x + 2, y + 14);
						g2d.drawLine(x + 2, y + 14, x + 2, y + 10);
					}
					case ZOOM_IN, ZOOM_OUT -> {
						g2d.drawOval(x + 2, y + 2, 8, 8);
						g2d.drawLine(x + 9, y + 9, x + 14, y + 14);
						g2d.drawLine(x + 4, y + 6, x + 8, y + 6);
						if (kind == Kind.ZOOM_IN) {
							g2d.drawLine(x + 6, y + 4, x + 6, y + 8);
						}
					}
				}
			} finally {
				g2d.dispose();
			}
		}
	}

	private static final class WaveIcon implements Icon {
		private final WaveType type;
		private final Color color;

		public WaveIcon(WaveType type, Color color) {
			this.type = type;
			this.color = color;
		}

		@Override
		public int getIconWidth() {
			return 28;
		}

		@Override
		public int getIconHeight() {
			return 16;
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2d = (Graphics2D) g.create();

			try {
				g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2d.setColor(color);
				g2d.setStroke(new BasicStroke(1.2f));

				int mid = y + 8;
				int amp = 6;
				int prevX = x;
				int prevY = mid;

				for (int px = 0; px < getIconWidth(); px++) {
					double phase = (px * 2.0) / getIconWidth();
					double v = Wave.sample(type, phase);
					int curY = mid - (int) Math.round(v * amp);
					if (px > 0) {
						g2d.drawLine(prevX, prevY, x + px, curY);
					}
					prevX = x + px;
					prevY = curY;
				}
			} finally {
				g2d.dispose();
			}
		}
	}
}
