package net.froglux.wave.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

import net.froglux.wave.playback.PlaybackState;

public class TransportBar extends JPanel {
	private final WaveController controller;
	private final JButton playButton;
	private final JLabel timeLabel;
	private final JSlider masterSlider;
	private final JLabel masterValue;
	private boolean updating;

	public TransportBar(WaveController controller) {
		super(new BorderLayout(8, 0));

		this.controller = controller;
		setBackground(Theme.PANEL);
		setBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER));

		JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
		left.setBackground(Theme.PANEL);

		playButton = new JButton(Icons.play(Theme.TEXT));
		Theme.styleButton(playButton);
		playButton.setToolTipText("Play / pause (Space)");
		playButton.addActionListener(e -> controller.togglePlay());
		left.add(playButton);

		JButton stopButton = new JButton(Icons.stop(Theme.TEXT));
		Theme.styleButton(stopButton);
		stopButton.setToolTipText("Stop");
		stopButton.addActionListener(e -> controller.stop());
		left.add(stopButton);

		timeLabel = Theme.monoLabel("00:00.000 / 00:00.000");
		left.add(timeLabel);

		add(left, BorderLayout.WEST);

		JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
		right.setBackground(Theme.PANEL);
		right.add(Theme.dimLabel("Master"));

		masterSlider = new JSlider(0, 100, (int) Math.round(controller.masterVolume() * 100));
		Theme.styleSlider(masterSlider);
		masterSlider.setPreferredSize(new Dimension(140, 20));
		masterSlider.setToolTipText("Master Volume");
		masterSlider.addChangeListener(e -> {
			if (!updating) {
				controller.setMasterVolume(masterSlider.getValue() / 100.0);
			}
		});
		right.add(masterSlider);

		masterValue = Theme.monoLabel("100%");
		masterValue.setBorder(new EmptyBorder(0, 0, 0, 4));
		right.add(masterValue);

		add(right, BorderLayout.EAST);

		controller.addChangeListener(this::sync);
		controller.addPositionListener(this::updateTime);
		sync();
	}

	private void sync() {
		updating = true;

		try {
			boolean playing = controller.playbackState() == PlaybackState.PLAYING;
			playButton.setIcon(playing ? Icons.pause(Theme.TEXT) : Icons.play(Theme.TEXT));
			int value = (int) Math.round(controller.masterVolume() * 100);
			masterSlider.setValue(value);
			masterValue.setText(value + "%");
		} finally {
			updating = false;
		}

		updateTime();
	}

	private void updateTime() {
		timeLabel.setText(WaveController.formatTime(controller.positionMs()) + " / " + WaveController.formatTime(controller.durationMs()));
	}
}
