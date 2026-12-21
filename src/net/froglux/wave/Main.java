package net.froglux.wave;

import javax.swing.SwingUtilities;

import net.froglux.wave.gui.Theme;
import net.froglux.wave.gui.WaveController;
import net.froglux.wave.gui.WaveFrame;

public class Main {
	public static void main(String[] args) {
		SwingUtilities.invokeLater(() -> {
			Theme.apply();
			WaveController controller = new WaveController();
			WaveFrame frame = new WaveFrame(controller);
			frame.setVisible(true);
		});
	}
}
