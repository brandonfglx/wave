package net.froglux.wave.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.KeyboardFocusManager;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import net.froglux.wave.composer.TrackClip;
import net.froglux.wave.sound.Clip;
import net.froglux.wave.sound.Wave.WaveType;

public class InspectorPanel extends JPanel {
	private static final Integer[] SAMPLE_RATES = { 8_000, 16_000, 22_050, 44_100, 48_000, 96_000, 192_000 };
	private static final Integer[] BIT_RATES = { 8, 16, 24, 32 };

	private final WaveController controller;

	private final JComboBox<WaveType> typeCombo;
	private final JSpinner durationSpinner;
	private final JSpinner freqSpinner;
	private final JSlider volumeSlider;
	private final JLabel volumeValue;
	private final JSpinner fadeInSpinner;
	private final JSpinner fadeOutSpinner;
	private final JComboBox<Integer> sampleRateCombo;
	private final JComboBox<Integer> bitRateCombo;
	private final List<JComponent> editors = new ArrayList<>();

	private final JLabel trackLabel;
	private final JLabel startLabel;
	private final JLabel offsetLabel;

	private boolean updating;
	private long shownClipId = -1;

	public InspectorPanel(WaveController controller) {
		super(new BorderLayout());

		this.controller = controller;
		setBackground(Theme.PANEL);
		setPreferredSize(new Dimension(300, 0));
		setBorder(new EmptyBorder(8, 8, 8, 8));

		JLabel header = new JLabel("Inspector");
		header.setFont(Theme.UI_FONT.deriveFont(Font.BOLD, 13f));
		header.setForeground(Theme.TEXT);
		add(header, BorderLayout.NORTH);

		typeCombo = new JComboBox<>(WaveType.values());
		durationSpinner = new JSpinner(new SpinnerNumberModel(1000, 1, Integer.MAX_VALUE, 10));
		freqSpinner = new JSpinner(new SpinnerNumberModel(440.0, 0.1, 100_000.0, 1.0));
		volumeSlider = new JSlider(0, 100, 80);
		volumeValue = Theme.monoLabel("80%");
		fadeInSpinner = new JSpinner(new SpinnerNumberModel(0, 0, Integer.MAX_VALUE, 5));
		fadeOutSpinner = new JSpinner(new SpinnerNumberModel(0, 0, Integer.MAX_VALUE, 5));

		sampleRateCombo = new JComboBox<>(SAMPLE_RATES);
		sampleRateCombo.setEditable(true);
		bitRateCombo = new JComboBox<>(BIT_RATES);

		trackLabel = Theme.monoLabel("-");
		startLabel = Theme.monoLabel("-");
		offsetLabel = Theme.monoLabel("-");

		Theme.styleField(typeCombo);
		Theme.styleField(durationSpinner);
		Theme.styleField(freqSpinner);
		Theme.styleField(fadeInSpinner);
		Theme.styleField(fadeOutSpinner);
		Theme.styleField(sampleRateCombo);
		Theme.styleField(bitRateCombo);
		Theme.styleSlider(volumeSlider);

		editors.add(typeCombo);
		editors.add(durationSpinner);
		editors.add(freqSpinner);
		editors.add(volumeSlider);
		editors.add(fadeInSpinner);
		editors.add(fadeOutSpinner);
		editors.add(sampleRateCombo);
		editors.add(bitRateCombo);

		JPanel volumeRow = new JPanel(new BorderLayout(6, 0));
		volumeRow.setBackground(Theme.PANEL);
		volumeRow.add(volumeSlider, BorderLayout.CENTER);
		volumeRow.add(volumeValue, BorderLayout.EAST);

		JPanel form = new JPanel(new GridBagLayout());
		form.setBackground(Theme.PANEL);
		int row = 0;
		addRow(form, row++, "Waveform", typeCombo);
		addRow(form, row++, "Duration (ms)", durationSpinner);
		addRow(form, row++, "Frequency (Hz)", freqSpinner);
		addRow(form, row++, "Volume", volumeRow);
		addRow(form, row++, "Fade in (ms)", fadeInSpinner);
		addRow(form, row++, "Fade out (ms)", fadeOutSpinner);
		addRow(form, row++, "Sample rate", sampleRateCombo);
		addRow(form, row++, "Bit depth", bitRateCombo);
		addRow(form, row++, "Track", trackLabel);
		addRow(form, row++, "Start (ms)", startLabel);
		addRow(form, row++, "Source offset (ms)", offsetLabel);

		add(form, BorderLayout.CENTER);

		typeCombo.addActionListener(e -> {
			if (!updating) {
				commit();
			}
		});
		sampleRateCombo.addActionListener(e -> {
			if (!updating) {
				commit();
			}
		});
		bitRateCombo.addActionListener(e -> {
			if (!updating) {
				commit();
			}
		});

		watchSpinner(durationSpinner);
		watchSpinner(freqSpinner);
		watchSpinner(fadeInSpinner);
		watchSpinner(fadeOutSpinner);

		volumeSlider.addChangeListener(e -> {
			int value = volumeSlider.getValue();
			volumeValue.setText(value + "%");
			if (!updating) {
				controller.setSelectedVolume(value / 100.0);
			}
		});

		controller.addChangeListener(() -> populate(false));
		populate(true);
	}

	public void addRow(JPanel form, int row, String labelText, JComponent control) {
		JLabel label = Theme.dimLabel(labelText);

		GridBagConstraints labelConstraints = new GridBagConstraints();
		labelConstraints.gridx = 0;
		labelConstraints.gridy = row;
		labelConstraints.anchor = GridBagConstraints.EAST;
		labelConstraints.insets = new Insets(4, 0, 4, 8);
		form.add(label, labelConstraints);

		GridBagConstraints controlConstraints = new GridBagConstraints();
		controlConstraints.gridx = 1;
		controlConstraints.gridy = row;
		controlConstraints.weightx = 1.0;
		controlConstraints.fill = GridBagConstraints.HORIZONTAL;
		controlConstraints.insets = new Insets(4, 0, 4, 0);
		form.add(control, controlConstraints);
	}

	private void watchSpinner(JSpinner spinner) {
		JTextField textField = findTextField(spinner);
		if (textField == null) {
			return;
		}

		textField.addActionListener(e -> commit());
		textField.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				commit();
			}
		});
	}

	private static JTextField findTextField(Component component) {
		if (component instanceof JTextField textField) {
			return textField;
		}

		if (component instanceof Container container) {
			for (Component child : container.getComponents()) {
				JTextField found = findTextField(child);
				if (found != null) {
					return found;
				}
			}
		}

		return null;
	}

	private boolean isEditingText() {
		Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
		return focus instanceof JTextField && SwingUtilities.isDescendingFrom(focus, this);
	}

	private void populate(boolean force) {
		Optional<TrackClip> selected = controller.selectedClip();
		if (!force && selected.isPresent() && selected.get().id() == shownClipId && isEditingText()) {
			return;
		}

		updating = true;
		try {
			if (selected.isEmpty()) {
				shownClipId = -1;
				trackLabel.setText("-");
				startLabel.setText("-");
				offsetLabel.setText("-");
				setEditorsEnabled(false);
				return;
			}

			TrackClip placement = selected.get();
			Clip clip = placement.clip();
			shownClipId = placement.id();

			typeCombo.setSelectedItem(clip.type());
			durationSpinner.setValue(clip.durationMs());
			freqSpinner.setValue(clip.freq());
			int volumePercent = (int) Math.round(clip.volume() * 100);
			volumeSlider.setValue(volumePercent);
			volumeValue.setText(volumePercent + "%");
			fadeInSpinner.setValue(clip.fadeInMs());
			fadeOutSpinner.setValue(clip.fadeOutMs());
			sampleRateCombo.setSelectedItem(Integer.valueOf((int) clip.sampleRate()));
			bitRateCombo.setSelectedItem(clip.bitRate());

			controller.selectedTrack().ifPresent(track -> trackLabel.setText(track.name()));
			startLabel.setText(Long.toString(placement.startMs()));
			offsetLabel.setText(Long.toString(placement.sourceOffsetMs()));

			setEditorsEnabled(true);
		} finally {
			updating = false;
		}
	}

	private void setEditorsEnabled(boolean enabled) {
		for (JComponent editor : editors) {
			editor.setEnabled(enabled);
		}
	}

	private Clip buildClip() {
		if (typeCombo.getSelectedItem() == null || bitRateCombo.getSelectedItem() == null) {
			return null;
		}

		Double sampleRate = parseNumber(sampleRateCombo.getSelectedItem());
		if (sampleRate == null) {
			return null;
		}

		try {
			return new Clip((WaveType) typeCombo.getSelectedItem(), ((Number) durationSpinner.getValue()).intValue(), volumeSlider.getValue() / 100.0, ((Number) fadeInSpinner.getValue()).intValue(), ((Number) fadeOutSpinner.getValue()).intValue(), sampleRate.floatValue(), ((Number) bitRateCombo.getSelectedItem()).intValue(), ((Number) freqSpinner.getValue()).doubleValue());
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	private static Double parseNumber(Object value) {
		if (value instanceof Number number) {
			return number.doubleValue();
		}
		if (value instanceof String text) {
			try {
				return Double.valueOf(text.trim());
			} catch (NumberFormatException e) {
				return null;
			}
		}
		return null;
	}

	private void commit() {
		if (updating || controller.selectedClip().isEmpty()) {
			return;
		}

		Clip clip = buildClip();
		if (clip == null || !WaveController.validateClip(clip)) {
			controller.setStatus("Invalid clip values");
			populate(true);
			return;
		}

		if (!controller.replaceSelectedClip(clip)) {
			populate(true);
		}
	}
}
