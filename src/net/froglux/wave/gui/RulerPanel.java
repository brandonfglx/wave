package net.froglux.wave.gui;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JPanel;
import javax.swing.border.MatteBorder;

import net.froglux.wave.playback.PlaybackState;

public class RulerPanel extends JPanel {
	private final WaveController controller;

	public RulerPanel(WaveController controller) {
		this.controller = controller;
		setBackground(Theme.PANEL_LIGHT);
		setBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER));
		setPreferredSize(new Dimension(1000, TimelinePanel.RULER_HEIGHT));

		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				seekAt(e.getX());
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				seekAt(e.getX());
			}
		};

		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	private void seekAt(int contextX) {
		long ms = Math.max(0, Math.round(contextX / controller.pxPerMs()));
		controller.seek(ms);
	}

	@Override
	protected void paintComponent(Graphics g) {
		super.paintComponent(g);

		Graphics2D g2d = (Graphics2D) g.create();

		try {
			g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			double zoom = controller.pxPerMs();
			long step = TimelinePanel.gridStep(zoom);

			g2d.setFont(Theme.MONO_FONT.deriveFont(10f));
			for (long t = 0; ; t += step) {
				int x = (int) Math.round(t * zoom);
				if (x >= getWidth()) {
					break;
				}
				g2d.setColor(Theme.BORDER);
				g2d.drawLine(x, getHeight() - 7, x, getHeight());
				g2d.setColor(Theme.TEXT_DIM);
				g2d.drawString(WaveController.formatTime(t), x + 3, 12);
			}

			int playheadX = (int) Math.round(controller.positionMs() * zoom);
			if (playheadX >= 0 && playheadX < getWidth()) {
				g2d.setColor(Theme.ACCENT);
				g2d.fillPolygon(new Polygon(new int[] { playheadX - 5, playheadX + 5, playheadX }, new int[] { 0, 0, 7 }, 3));
				g2d.drawLine(playheadX, 6, playheadX, getHeight());
			}

			if (controller.playbackState() == PlaybackState.PLAYING) {
				g2d.setColor(Theme.TEXT_DIM);
				String right = WaveController.formatTime(controller.durationMs());
				int tw = g2d.getFontMetrics().stringWidth(right);
				g2d.drawString(right, getWidth() - tw - 4, 12);
			}
		} finally {
			g2d.dispose();
		}
	}
}
