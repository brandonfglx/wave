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
	public static final Color BG = new Color(0x171615);
	public static final Color PANEL = new Color(0x242220);
	public static final Color PANEL_LIGHT = new Color(0x322f2c);
	public static final Color FIELD = new Color(0x141312);
	public static final Color BORDER = new Color(0x554e47);
	public static final Color TEXT = new Color(0xf2eee8);
	public static final Color TEXT_DIM = new Color(0xbdb2a4);
	public static final Color ACCENT = new Color(0xe0a33e);
	public static final Color BUTTON = new Color(0x35322e);
	public static final Color BUTTON_SELECTED = new Color(0x85611f);

	public static final Font UI_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
	public static final Font MONO_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 12);

	private Theme() {}

	public static void apply() {
		try {
			UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
		} catch (Exception _) {}

		// Base Metal palette: replace the blue Ocean defaults with warm neutrals
		// so highlights, borders, thumbs, and arrows have no blue cast.
		UIManager.put("primary1", FIELD);
		UIManager.put("primary2", new Color(0x403c37));
		UIManager.put("primary3", new Color(0x6f675d));
		UIManager.put("secondary1", new Color(0x171615));
		UIManager.put("secondary2", new Color(0x2c2a27));
		UIManager.put("secondary3", new Color(0x8d8478));

		UIManager.put("control", BUTTON);
		UIManager.put("controlText", TEXT);
		UIManager.put("controlHighlight", PANEL_LIGHT);
		UIManager.put("controlLightHighlight", new Color(0x59534c));
		UIManager.put("controlShadow", new Color(0x3d3935));
		UIManager.put("controlDarkShadow", BG);

		UIManager.put("textText", TEXT);
		UIManager.put("textBackground", FIELD);
		UIManager.put("textHighlight", BUTTON_SELECTED);
		UIManager.put("textInactiveText", TEXT_DIM);

		UIManager.put("window", PANEL);
		UIManager.put("windowText", TEXT);
		UIManager.put("windowBorder", BORDER);
		UIManager.put("windowTitleBackground", PANEL_LIGHT);
		UIManager.put("windowTitleForeground", TEXT);
		UIManager.put("windowTitleInactiveBackground", PANEL);
		UIManager.put("windowTitleInactiveForeground", TEXT_DIM);

		UIManager.put("info", PANEL_LIGHT);
		UIManager.put("infoText", TEXT);
		UIManager.put("menu", PANEL);
		UIManager.put("menuText", TEXT);
		UIManager.put("menuBar", PANEL);
		UIManager.put("menuForeground", TEXT);

		UIManager.put("Panel.background", PANEL);
		UIManager.put("Label.background", PANEL);
		UIManager.put("Label.foreground", TEXT);
		UIManager.put("Label.font", UI_FONT);

		UIManager.put("Button.background", BUTTON);
		UIManager.put("Button.foreground", TEXT);
		UIManager.put("Button.font", UI_FONT);
		UIManager.put("Button.select", BUTTON_SELECTED);
		UIManager.put("ToggleButton.background", BUTTON);
		UIManager.put("ToggleButton.foreground", TEXT);
		UIManager.put("ToggleButton.font", UI_FONT);
		UIManager.put("ToggleButton.select", BUTTON_SELECTED);

		UIManager.put("TextField.background", FIELD);
		UIManager.put("TextField.foreground", TEXT);
		UIManager.put("TextField.font", UI_FONT);
		UIManager.put("TextField.caretForeground", TEXT);
		UIManager.put("TextField.selectionBackground", BUTTON_SELECTED);
		UIManager.put("TextField.selectionForeground", TEXT);
		UIManager.put("TextArea.background", FIELD);
		UIManager.put("TextArea.foreground", TEXT);
		UIManager.put("TextArea.selectionBackground", BUTTON_SELECTED);
		UIManager.put("TextArea.selectionForeground", TEXT);
		UIManager.put("PasswordField.background", FIELD);
		UIManager.put("PasswordField.foreground", TEXT);
		UIManager.put("PasswordField.selectionBackground", BUTTON_SELECTED);
		UIManager.put("PasswordField.selectionForeground", TEXT);
		UIManager.put("EditorPane.background", FIELD);
		UIManager.put("EditorPane.foreground", TEXT);
		UIManager.put("EditorPane.selectionBackground", BUTTON_SELECTED);
		UIManager.put("EditorPane.selectionForeground", TEXT);

		UIManager.put("Spinner.background", FIELD);
		UIManager.put("Spinner.foreground", TEXT);
		UIManager.put("Spinner.font", UI_FONT);

		UIManager.put("FormattedTextField.background", FIELD);
		UIManager.put("FormattedTextField.foreground", TEXT);
		UIManager.put("FormattedTextField.selectionBackground", BUTTON_SELECTED);
		UIManager.put("FormattedTextField.selectionForeground", TEXT);

		UIManager.put("ComboBox.background", FIELD);
		UIManager.put("ComboBox.foreground", TEXT);
		UIManager.put("ComboBox.font", UI_FONT);
		UIManager.put("ComboBox.buttonBackground", BUTTON);
		UIManager.put("ComboBox.buttonShadow", BORDER);
		UIManager.put("ComboBox.selectionBackground", BUTTON_SELECTED);
		UIManager.put("ComboBox.selectionForeground", TEXT);
		UIManager.put("ComboBox.disabledBackground", PANEL_LIGHT);

		UIManager.put("List.background", FIELD);
		UIManager.put("List.foreground", TEXT);
		UIManager.put("List.font", UI_FONT);
		UIManager.put("List.selectionBackground", BUTTON_SELECTED);
		UIManager.put("List.selectionForeground", TEXT);

		UIManager.put("MenuBar.background", PANEL);
		UIManager.put("Menu.background", PANEL);
		UIManager.put("Menu.foreground", TEXT);
		UIManager.put("Menu.font", UI_FONT);
		UIManager.put("Menu.selectionBackground", BUTTON_SELECTED);
		UIManager.put("Menu.selectionForeground", TEXT);
		UIManager.put("MenuItem.background", PANEL);
		UIManager.put("MenuItem.foreground", TEXT);
		UIManager.put("MenuItem.font", UI_FONT);
		UIManager.put("MenuItem.selectionBackground", BUTTON_SELECTED);
		UIManager.put("MenuItem.selectionForeground", TEXT);
		UIManager.put("MenuItem.acceleratorForeground", TEXT_DIM);

		UIManager.put("PopupMenu.background", PANEL);
		UIManager.put("PopupMenu.foreground", TEXT);
		UIManager.put("PopupMenu.font", UI_FONT);

		UIManager.put("Slider.background", PANEL);
		UIManager.put("Slider.foreground", TEXT_DIM);
		UIManager.put("Slider.highlight", PANEL_LIGHT);
		UIManager.put("Slider.footer", PANEL);

		UIManager.put("ScrollBar.background", FIELD);
		UIManager.put("ScrollBar.foreground", PANEL_LIGHT);
		UIManager.put("ScrollBar.thumb", PANEL_LIGHT);
		UIManager.put("ScrollBar.thumbHighlight", new Color(0x59534c));
		UIManager.put("ScrollBar.thumbShadow", BORDER);
		UIManager.put("ScrollBar.thumbDarkShadow", BG);
		UIManager.put("ScrollBar.track", FIELD);
		UIManager.put("ScrollBar.trackHighlight", PANEL);
		UIManager.put("ScrollPane.background", PANEL);
		UIManager.put("Viewport.background", PANEL);

		UIManager.put("SplitPane.background", PANEL);
		UIManager.put("SplitPane.shadow", BORDER);
		UIManager.put("SplitPane.darkShadow", BG);
		UIManager.put("SplitPane.highlight", PANEL_LIGHT);
		UIManager.put("SplitPane.divider", new Color(0x403c37));

		UIManager.put("Separator.background", PANEL);
		UIManager.put("Separator.foreground", BORDER);
		UIManager.put("TitledBorder.font", UI_FONT);
		UIManager.put("TitledBorder.titleColor", TEXT_DIM);

		UIManager.put("OptionPane.background", PANEL);
		UIManager.put("OptionPane.foreground", TEXT);
		UIManager.put("OptionPane.font", UI_FONT);
		UIManager.put("FileChooser.background", PANEL);
		UIManager.put("FileChooser.foreground", TEXT);

		UIManager.put("ProgressBar.background", FIELD);
		UIManager.put("ProgressBar.foreground", ACCENT);
		UIManager.put("ProgressBar.selectionBackground", TEXT);
		UIManager.put("ProgressBar.selectionForeground", TEXT);

		UIManager.put("TabbedPane.background", PANEL);
		UIManager.put("TabbedPane.foreground", TEXT);
		UIManager.put("TabbedPane.selected", PANEL_LIGHT);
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