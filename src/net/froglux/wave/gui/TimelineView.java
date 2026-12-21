package net.froglux.wave.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.MouseWheelEvent;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.border.LineBorder;

public class TimelineView extends JPanel {
	private final WaveController controller;
	private final TimelinePanel lanes;
	private final RulerPanel ruler;
	private final TrackHeadersPanel headers;
	private final JScrollPane scrollPane;

	public TimelineView(WaveController controller) {
		super(new BorderLayout());
		this.controller = controller;
		setBackground(Theme.PANEL);

		lanes = new TimelinePanel(controller);
		ruler = new RulerPanel(controller);
		headers = new TrackHeadersPanel(controller);

		scrollPane = new JScrollPane(lanes, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
		scrollPane.setColumnHeaderView(ruler);
		scrollPane.setRowHeaderView(headers);
		scrollPane.setBorder(new LineBorder(Theme.BORDER));
		scrollPane.getVerticalScrollBar().setUnitIncrement(16);
		scrollPane.getHorizontalScrollBar().setUnitIncrement(48);

		add(scrollPane, BorderLayout.CENTER);

		lanes.addMouseWheelListener(this::onWheel);
		ruler.addMouseWheelListener(this::onWheel);

		controller.addChangeListener(this::refreshSizes);
		controller.addPositionListener(() -> {
			lanes.repaint();
			ruler.repaint();
		});
		refreshSizes();
	}

	public TimelinePanel lanes() {
		return lanes;
	}

	public JScrollPane scrollPane() {
		return scrollPane;
	}

	public void fitToView() {
		int width = scrollPane.getViewport().getWidth();
		if (width > 0) {
			controller.fitZoom(width);
		}
	}

	private void onWheel(MouseWheelEvent e) {
		if (!e.isControlDown()) {
			return;
		}

		JViewport viewport = scrollPane.getViewport();
		int oldViewX = viewport.getViewPosition().x;
		int contentX = e.getX();
		long pointerMs = Math.round(contentX / controller.pxPerMs());
		int screenX = contentX - oldViewX;

		double factor = e.getWheelRotation() < 0 ? 1.1 : 1.0 / 1.1;
		controller.setPxPerMs(controller.pxPerMs() * factor);

		double newZoom = controller.pxPerMs();
		int y = viewport.getViewPosition().y;
		SwingUtilities.invokeLater(() -> {
			int newX = Math.max(0, (int) Math.round(pointerMs * newZoom - screenX));
			viewport.setViewPosition(new Point(newX, y));
		});
	}

	private void refreshSizes() {
		long displayMs = Math.max(controller.durationMs() + 2_000, 10_000);
		int width = (int) Math.ceil(displayMs * controller.pxPerMs());
		int trackCount = Math.max(1, controller.project().tracks().size());
		int height = trackCount * TimelinePanel.ROW_HEIGHT;

		lanes.setPreferredSize(new Dimension(width, height));
		ruler.setPreferredSize(new Dimension(width, TimelinePanel.RULER_HEIGHT));
		headers.setPreferredSize(new Dimension(TimelinePanel.HEADER_WIDTH, height));

		lanes.revalidate();
		ruler.revalidate();
		headers.revalidate();
		scrollPane.revalidate();
		repaint();
	}
}
