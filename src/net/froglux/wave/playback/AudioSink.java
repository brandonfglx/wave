package net.froglux.wave.playback;

import javax.sound.sampled.LineUnavailableException;

import net.froglux.wave.sound.PcmFormat;

public interface AudioSink extends AutoCloseable {
	void open(PcmFormat format) throws LineUnavailableException;
	void start();
	void flush();
	int availableBytes();
	int write(byte[] data, int offset, int length);
	long playedFrames();
	@Override
	void close();
}
