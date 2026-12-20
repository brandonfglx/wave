package net.froglux.wave.io;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import net.froglux.wave.composer.MixSnapshot;
import net.froglux.wave.composer.TimelineRenderer;
import net.froglux.wave.sound.PcmCodec;
import net.froglux.wave.sound.PcmFormat;

public class WavExporter {
	public static void export(MixSnapshot snapshot, Path output) throws IOException {
		PcmFormat format = snapshot.outputFormat();
		long totalFrames = TimelineRenderer.frameAtMs(snapshot.durationMs(), format.sampleRate());

		try (AudioInputStream stream = new AudioInputStream(new PcmInputStream(snapshot, totalFrames), format.toAudioFormat(), totalFrames)) {
			AudioSystem.write(stream, AudioFileFormat.Type.WAVE, output.toFile());
		}
	}

	private static final class PcmInputStream extends InputStream {
		private static final int CHUNK_FRAMES = 4096;

		private final MixSnapshot snapshot;
		private final PcmFormat format;
		private final long totalFrames;
		private final float[] samples = new float[CHUNK_FRAMES];
		private final byte[] bytes = new byte[CHUNK_FRAMES * 4];
		
		private long nextFrame;
		private int bufferPos;
		private int bufferLength;

		public PcmInputStream(MixSnapshot snapshot, long totalFrames) {
			this.snapshot = snapshot;
			this.format = snapshot.outputFormat();
			this.totalFrames = totalFrames;
		}

		@Override
		public int read() throws IOException {
			if (bufferPos == bufferLength && !fill()) {
				return -1;
			}

			return bytes[bufferPos++] & 0xFF;
		}

		@Override
		public int read(byte[] b, int off, int len) throws IOException {
			if (len == 0) {
				return 0;
			}

			if (bufferPos == bufferLength && !fill()) {
				return -1;
			}

			int count = Math.min(len, bufferLength - bufferPos);
			System.arraycopy(bytes, bufferPos, b, off, count);
			bufferPos += count;
			return count;
		}

		private boolean fill() {
			if (nextFrame >= totalFrames) {
				return false;
			}

			int frames = (int) Math.min(CHUNK_FRAMES, totalFrames - nextFrame);
			TimelineRenderer.render(snapshot, nextFrame, samples, 0, frames);
			bufferLength = PcmCodec.encode(samples, 0, frames, format, bytes, 0);
			bufferPos = 0;
			nextFrame += frames;
			return true;
		}
	}
}
