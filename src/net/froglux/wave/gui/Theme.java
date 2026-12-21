package net.froglux.wave.gui;

import java.awt.Color;
import java.awt.Font;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSlider;
import javax.swing.JToggleButton;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

public class Theme {
	public static final Color BG = new Color(0x242424);
	public static final Color PANEL = new Color(0x2e2e2e);
	public static final Color PANEL_LIGHT = new Color(0x383838);
	public static final Color FIELD = new Color(0x1f1f1f);
	public static final Color BORDER = new Color(0x4a4a4a);
	public static final Color TEXT = new Color(0xd8d8d8);
	public static final Color TEXT_DIM = new Color(0x9a9a9a);
	public static final Color ACCENT = new Color(0xc08a3e);
	public static final Color BUTTON = new Color(0x3a3a3a);
	public static final Color BUTTON_SELECTED = new Color(0x6b532f);

	public static final Font UI_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
	public static final Font MONO_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 12);

	private Theme() {}

	public static void apply() {
		try {
			UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
		} catch (Exception _) {}

		UIManager.put("Panel.background", PANEL);
		UIManager.put("Label.background", PANEL);
		UIManager.put("Label.foreground", TEXT);
		UIManager.put("Label.font", UI_FONT);

		UIManager.put("Button.background", BUTTON);
		UIManager.put("Button.foreground", TEXT);
		UIManager.put("Button.font", UI_FONT);
		UIManager.put("ToggleButton.background", BUTTON);
		UIManager.put("ToggleButton.foreground", TEXT);
		UIManager.put("ToggleButton.font", UI_FONT);

		UIManager.put("TextField.background", FIELD);
		UIManager.put("TextField.foreground", TEXT);
		UIManager.put("TextField.font", UI_FONT);
		UIManager.put("TextField.caretForeground", TEXT);
		UIManager.put("Spinner.background", FIELD);
		UIManager.put("Spinner.foreground", TEXT);
		UIManager.put("Spinner.font", UI_FONT);
		UIManager.put("ComboBox.background", FIELD);
		UIManager.put("ComboBox.foreground", TEXT);
		UIManager.put("ComboBox.font", UI_FONT);
		UIManager.put("ComboBox.selectionBackground", PANEL_LIGHT);
		UIManager.put("ComboBox.selectionForeground", TEXT);

		UIManager.put("MenuBar.background", PANEL);
		UIManager.put("Menu.background", PANEL);
		UIManager.put("Menu.foreground", TEXT);
		UIManager.put("Menu.font", UI_FONT);
		UIManager.put("MenuItem.background", PANEL);
		UIManager.put("MenuItem.foreground", TEXT);
		UIManager.put("MenuItem.font", UI_FONT);

		UIManager.put("Slider.background", PANEL);
		UIManager.put("Slider.foreground", TEXT_DIM);
		UIManager.put("ScrollPane.background", PANEL);
		UIManager.put("Viewport.background", PANEL);
	}

	public static Border lineBorder() {
		return new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(2, 4, 2, 4));
	}

	public static void styleButton(AbstractButton button) {
		button.setFocusable(false);
		button.setFont(UI_FONT);
		button.setBackground(BUTTON);
		button.setForeground(TEXT);
		button.setBorder(lineBorder());
		button.setFocusPainted(false);
	}

	public static void refreshToggle(AbstractButton button) {
		boolean selected = button instanceof JToggleButton toggle && toggle.isSelected();
		button.setBackground(selected ? BUTTON_SELECTED : BUTTON);
		button.setForeground(TEXT);
	}

	public static void styleToggle(JToggleButton button) {
		styleButton(button);
		refreshToggle(button);
	}

	public static void styleField(JComponent field) {
		field.setFont(UI_FONT);
		field.setBackground(FIELD);
		field.setForeground(TEXT);
		field.setBorder(new LineBorder(BORDER));
	}

	public static void styleSlider(JSlider slider) {
		slider.setFocusable(false);
		slider.setBackground(PANEL);
		slider.setForeground(TEXT_DIM);
	}

	public static JLabel dimLabel(String text) {
		JLabel label = new JLabel(text);
		label.setFont(UI_FONT);
		label.setForeground(TEXT_DIM);
		return label;
	}

	public static JLabel monoLabel(String text) {
		JLabel label = new JLabel(text);
		label.setFont(MONO_FONT);
		label.setForeground(TEXT);
		return label;
	}
}
