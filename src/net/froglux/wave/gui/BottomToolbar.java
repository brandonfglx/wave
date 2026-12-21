package net.froglux.wave.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

import net.froglux.wave.gui.WaveController.TimelineTool;

public class BottomToolbar extends JPanel {
	private final WaveController controller;
	private final JToggleButton pointerButton;
	private final JToggleButton snipButton;
	private final JToggleButton snapButton;
	private final JLabel statusLabel;

	public BottomToolbar(WaveController controller, TimelineView timelineView) {
		super(new BorderLayout());
		this.controller = controller;
		setBackground(Theme.PANEL);
		setBorder(new MatteBorder(1, 0, 0, 0, Theme.BORDER));

		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		left.setBackground(Theme.PANEL);

		pointerButton = new JToggleButton(Icons.pointer(Theme.TEXT));
		Theme.styleToggle(pointerButton);
		pointerButton.setToolTipText("Pointer (V)");
		pointerButton.addActionListener(e -> controller.setTimelineTool(TimelineTool.POINTER));

		snipButton = new JToggleButton(Icons.snip(Theme.TEXT));
		Theme.styleToggle(snipButton);
		snipButton.setToolTipText("Snip (B)");
		snipButton.addActionListener(e -> controller.setTimelineTool(TimelineTool.SNIP));

		ButtonGroup toolGroup = new ButtonGroup();
		toolGroup.add(pointerButton);
		toolGroup.add(snipButton);
		left.add(pointerButton);
		left.add(snipButton);
		left.add(separator());

		JButton addClipButton = textButton("Add Clip");
		addClipButton.addActionListener(e -> {
			if (controller.selectedTrack().isEmpty()) {
				controller.setStatus("Select a track first");
			} else {
				controller.addDefaultClip(controller.selectedTrackId(), controller.positionMs());
			}
		});
		left.add(addClipButton);

		JButton addTrackButton = textButton("Add Track");
		addTrackButton.addActionListener(e -> controller.addTrack());
		left.add(addTrackButton);

		JButton deleteButton = textButton("Delete");
		deleteButton.setToolTipText("Delete selected clip (Del)");
		deleteButton.addActionListener(e -> controller.deleteSelected());
		left.add(deleteButton);
		left.add(separator());

		snapButton = new JToggleButton(Icons.magnet(Theme.TEXT));
		Theme.styleToggle(snapButton);
		snapButton.setToolTipText("Snap to edges, playhead, and grid (hold Alt to disable temporarily)");
		snapButton.addActionListener(e -> controller.setSnap(snapButton.isSelected()));
		left.add(snapButton);
		left.add(separator());

		JButton zoomOutButton = iconButton(Icons.zoomOut(Theme.TEXT), "Zoom Out");
		zoomOutButton.addActionListener(e -> controller.zoomOut());
		left.add(zoomOutButton);

		JButton zoomInButton = iconButton(Icons.zoomIn(Theme.TEXT), "Zoom In");
		zoomInButton.addActionListener(e -> controller.zoomIn());
		left.add(zoomInButton);

		JButton fitButton = textButton("Fit");
		fitButton.setToolTipText("Fit project to width");
		fitButton.addActionListener(e -> timelineView.fitToView());
		left.add(fitButton);

		add(left, BorderLayout.WEST);

		statusLabel = Theme.dimLabel(controller.status());
		statusLabel.setBorder(new EmptyBorder(0, 8, 0, 8));
		add(statusLabel, BorderLayout.EAST);

		controller.addStatusListener(statusLabel::setText);
		controller.addChangeListener(this::sync);
		sync();
	}

	private JButton textButton(String text) {
		JButton button = new JButton(text);
		Theme.styleButton(button);
		return button;
	}

	private JButton iconButton(Icon icon, String tooltip) {
		JButton button = new JButton(icon);
		Theme.styleButton(button);
		button.setToolTipText(tooltip);
		return button;
	}

	private JPanel separator() {
		JPanel separator = new JPanel();
		separator.setPreferredSize(new Dimension(1, 18));
		separator.setBackground(Theme.BORDER);
		return separator;
	}

	private void sync() {
		pointerButton.setSelected(controller.timelineTool() == TimelineTool.POINTER);
		pointerButton.setSelected(controller.timelineTool() == TimelineTool.SNIP);
		snapButton.setSelected(controller.snap());
		
		Theme.refreshToggle(pointerButton);
		Theme.refreshToggle(snipButton);
		Theme.refreshToggle(snapButton);
	}
}
