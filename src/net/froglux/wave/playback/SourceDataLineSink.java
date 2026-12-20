package net.froglux.wave.playback;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

import net.froglux.wave.sound.PcmFormat;

public class SourceDataLineSink implements AudioSink {
	private SourceDataLine line;
	private long frameBase;

	@Override
	public void open(PcmFormat format) throws LineUnavailableException {
		AudioFormat audioFormat = format.toAudioFormat();
		SourceDataLine line = AudioSystem.getSourceDataLine(audioFormat);
		line.open(audioFormat);
		this.line = line;
		frameBase = line.getLongFramePosition();
	}

	@Override
	public void start() {
		line.start();
	}

	@Override
	public void flush() {
		line.stop();
		line.flush();
		frameBase = line.getLongFramePosition();
	}

	@Override
	public int availableBytes() {
		return line.available();
	}

	@Override
	public int write(byte[] data, int offset, int length) {
		return line.write(data, offset, length);
	}

	@Override
	public long playedFrames() {
		return line.getLongFramePosition() - frameBase;
	}

	@Override
	public void close() {
		SourceDataLine current = line;
		line = null;
		if (current != null) {
			try {
				current.stop();
				current.flush();
			} finally {
				current.close();
			}
		}
	}
}
