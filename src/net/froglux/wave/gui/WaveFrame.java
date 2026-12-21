package net.froglux.wave.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.nio.file.Path;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.filechooser.FileNameExtensionFilter;

import net.froglux.wave.composer.MixSnapshot;
import net.froglux.wave.gui.WaveController.TimelineTool;
import net.froglux.wave.io.WavExporter;

public class WaveFrame extends JFrame {
	private final WaveController controller;

	public WaveFrame(WaveController controller) {
		super("wave");
		this.controller = controller;

		setSize(1280, 800);
		setMinimumSize(new Dimension(1024, 640));
		setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		setLocationRelativeTo(null);

		InspectorPanel inspector = new InspectorPanel(controller);
		TransformerPanel transformer = new TransformerPanel(controller);
		JSplitPane topSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, inspector, transformer);
		topSplit.setOneTouchExpandable(true);
		topSplit.setDividerSize(5);
		topSplit.setBorder(null);

		TimelineView timelineView = new TimelineView(controller);
		TransportBar transportBar = new TransportBar(controller);
		BottomToolbar bottomToolbar = new BottomToolbar(controller, timelineView);

		JPanel bottom = new JPanel(new BorderLayout());
		bottom.setBackground(Theme.PANEL);
		bottom.add(transportBar, BorderLayout.NORTH);
		bottom.add(timelineView, BorderLayout.CENTER);
		bottom.add(bottomToolbar, BorderLayout.SOUTH);

		JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topSplit, bottom);
		mainSplit.setOneTouchExpandable(true);
		mainSplit.setDividerSize(5);
		mainSplit.setResizeWeight(0.5);
		mainSplit.setBorder(null);

		add(mainSplit, BorderLayout.CENTER);
		setJMenuBar(buildMenuBar());

		SwingUtilities.invokeLater(() -> {
			mainSplit.setDividerLocation(0.5);
			topSplit.setDividerLocation(300);
		});

		bindKeys();

		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosed(WindowEvent e) {
				controller.close();
			}
		});
	}

	private JMenuBar buildMenuBar() {
		JMenuBar menuBar = new JMenuBar();

		JMenu fileMenu = new JMenu("File");
			JMenuItem exportItem = new JMenuItem("Export WAV...");
		exportItem.addActionListener(e -> exportWav());
		fileMenu.add(exportItem);

		fileMenu.addSeparator();

		JMenuItem exitItem = new JMenuItem("Exit");
		exitItem.addActionListener(e -> {
			controller.close();
			dispose();
		});
		fileMenu.add(exitItem);

		menuBar.add(fileMenu);
		return menuBar;
	}

	private void bindKeys() {
		bind("SPACE", controller::togglePlay);
		bind("DELETE", controller::deleteSelected);
		bind("BACK_SPACE", controller::deleteSelected);
		bind("V", () -> controller.setTimelineTool(TimelineTool.POINTER));
		bind("B", () -> controller.setTimelineTool(TimelineTool.SNIP));
	}

	private void bind(String keyStroke, Runnable action) {
		InputMap inputMap = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		ActionMap actionMap = getRootPane().getActionMap();

		String key = "wave-" + keyStroke;
		inputMap.put(KeyStroke.getKeyStroke(keyStroke), key);
		actionMap.put(key, new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				Component focus = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
				if (focus instanceof JTextField) {
					return;
				}

				action.run();
			}
		});
	}

	private void exportWav() {
		JFileChooser chooser = new JFileChooser();
		chooser.setDialogTitle("Export .wav");
		chooser.setFileFilter(new FileNameExtensionFilter("WAV files", "wav"));
		
		if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}

		File file = chooser.getSelectedFile();
		if (!file.getName().toLowerCase().endsWith(".wav")) {
			file = new File(file.getAbsoluteFile() + ".wav");
		}

		Path path = file.toPath();
		MixSnapshot snapshot = controller.project().snapshot();
		controller.setStatus("Exporting...");

		SwingWorker<Void, Void> worker = new SwingWorker<>() {
			@Override
			protected Void doInBackground() throws Exception {
				WavExporter.export(snapshot, path);
				return null;
			}

			@Override
			protected void done() {
				try {
					get();
					controller.setStatus("Exported " + path.getFileName());
				} catch (Exception e) {
					Throwable cause = e.getCause() != null ? e.getCause() : e;
					controller.setStatus("Export failed: " + cause.getMessage());
				}
			}
		};

		worker.execute();
	}
}
