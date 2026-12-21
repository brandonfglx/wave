package net.froglux.wave.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

import net.froglux.wave.composer.Track;

public class TrackHeadersPanel extends JPanel {
	private final class HeaderRow extends JPanel {
		private final long trackId;
		private final JLabel nameLabel;
		private final JToggleButton muteButton;
		private final JToggleButton soloButton;
		private final JSlider volumeSlider;
		private final JPanel topPanel;
		private final JPanel buttonsPanel;
		private boolean updating;

		public HeaderRow(Track track) {
			super(new BorderLayout(6, 2));
			
			this.trackId = track.id();
			setPreferredSize(new Dimension(TimelinePanel.HEADER_WIDTH, TimelinePanel.ROW_HEIGHT));
			setMaximumSize(new Dimension(Integer.MAX_VALUE, TimelinePanel.ROW_HEIGHT));
			setBorder(BorderFactory.createCompoundBorder(new MatteBorder(0, 0, 1, 0, Theme.BORDER), new EmptyBorder(4, 6, 4, 6)));

			nameLabel = new JLabel(track.name());
			nameLabel.setFont(Theme.UI_FONT.deriveFont(Font.BOLD));
			nameLabel.setForeground(Theme.TEXT);

			muteButton = new JToggleButton("M");
			soloButton = new JToggleButton("S");
			for (JToggleButton button : new JToggleButton[] { muteButton, soloButton }) {
				Theme.styleToggle(button);
				button.setPreferredSize(new Dimension(26, 20));
				button.setFont(Theme.MONO_FONT.deriveFont(java.awt.Font.BOLD));
			}
			muteButton.setToolTipText("Mute");
			soloButton.setToolTipText("Solo");
			muteButton.addActionListener(e -> controller.setTrackMuted(trackId, muteButton.isSelected()));
			soloButton.addActionListener(e -> controller.setTrackSolo(trackId, soloButton.isSelected()));

			topPanel = new JPanel(new BorderLayout(6, 0));
			buttonsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 3, 0));
			buttonsPanel.add(muteButton);
			buttonsPanel.add(soloButton);
			topPanel.add(nameLabel, BorderLayout.CENTER);
			topPanel.add(buttonsPanel, BorderLayout.EAST);

			volumeSlider = new JSlider(0, 100, (int) Math.round(track.volume() * 100));
			Theme.styleSlider(volumeSlider);
			volumeSlider.setToolTipText("Track Volume");
			volumeSlider.addChangeListener(e -> {
				if (!updating) {
					controller.setTrackVolume(trackId, volumeSlider.getValue() / 100.0);
				}
			});

			add(topPanel, BorderLayout.NORTH);
			add(volumeSlider, BorderLayout.CENTER);

			MouseAdapter select = new MouseAdapter() {
				@Override
				public void mousePressed(MouseEvent e) {
					if (controller.selectedTrackId() == trackId) {
						return;
					}

					controller.select(trackId, -1);
				}
			};

			addMouseListener(select);
			topPanel.addMouseListener(select);
			nameLabel.addMouseListener(select);
		}

		public void update(Track track) {
			updating = true;

			try {
				Color bg = controller.selectedTrackId() == trackId ? Theme.PANEL_LIGHT : Theme.PANEL;
				setBackground(bg);

				topPanel.setBackground(bg);
				buttonsPanel.setBackground(bg);
				nameLabel.setText(track.name());
				muteButton.setSelected(track.muted());
				soloButton.setSelected(track.solo());

				Theme.refreshToggle(muteButton);
				Theme.refreshToggle(soloButton);

				int value = (int) Math.round(track.volume() * 100);
				if (volumeSlider.getValue() != value) {
					volumeSlider.setValue(value);
				}
			} finally {
				updating = false;
			}
		}
	}

	private final WaveController controller;
	private final Map<Long, HeaderRow> rows = new LinkedHashMap<>();

	public TrackHeadersPanel(WaveController controller) {
		this.controller = controller;

		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(Theme.PANEL);
		setBorder(new MatteBorder(0, 0, 0, 1, Theme.BORDER));

		controller.addChangeListener(this::sync);
		sync();
	}

	private void sync() {
		List<Track> tracks = controller.project().tracks();
		List<Long> ids = new ArrayList<>();
		for (Track track : tracks) {
			ids.add(track.id());
		}

		if (!ids.equals(new ArrayList<>(rows.keySet()))) {
			rows.clear();
			removeAll();
			for (Track track : tracks) {
				HeaderRow row = new HeaderRow(track);
				rows.put(track.id(), row);
				add(row);
			}
			add(Box.createVerticalGlue());
		}

		for (Track track : tracks) {
			HeaderRow row = rows.get(track.id());
			if (row != null) {
				row.update(track);
			}
		}
		revalidate();
		repaint();
	}
}
