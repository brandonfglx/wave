import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import net.froglux.wave.composer.MixSnapshot;
import net.froglux.wave.composer.Project;
import net.froglux.wave.composer.TimelineRenderer;
import net.froglux.wave.composer.Track;
import net.froglux.wave.composer.TrackClip;
import net.froglux.wave.gui.WaveController;
import net.froglux.wave.sound.Clip;
import net.froglux.wave.sound.PcmCodec;
import net.froglux.wave.sound.PcmFormat;
import net.froglux.wave.sound.Sampler;
import net.froglux.wave.sound.Wave.WaveType;

public class BackendTest {
	private static Clip clip(int durationMs) {
		return new Clip(WaveType.SINE, durationMs, 1.0, 0, 0, 48_000f, 16, 440.0);
	}

	@Test
	void clipValidationRejectsInvalidValues() {
		assertThrows(IllegalArgumentException.class,
				() -> new Clip(WaveType.SINE, 0, 1.0, 0, 0, 48_000f, 16, 440.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Clip(WaveType.SINE, 100, 1.5, 0, 0, 48_000f, 16, 440.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Clip(WaveType.SINE, 100, 1.0, -1, 0, 48_000f, 16, 440.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Clip(WaveType.SINE, 100, 1.0, 0, 0, 48_000f, 12, 440.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Clip(WaveType.SINE, 100, 1.0, 0, 0, 48_000f, 16, 0.0));
		assertThrows(IllegalArgumentException.class,
				() -> new Clip(WaveType.SINE, 100, 1.0, 0, 0, 100f, 16, 440.0));
	}

	@Test
	void clipScalesOverlappingFades() {
		Clip clip = new Clip(WaveType.SINE, 100, 1.0, 60, 60, 48_000f, 16, 440.0);
		assertEquals(50, clip.fadeInMs());
		assertEquals(50, clip.fadeOutMs());
	}

	@Test
	void splitPreservesPhaseOffsetsAndFades() {
		Clip original = new Clip(WaveType.SINE, 1000, 1.0, 100, 100, 48_000f, 16, 440.0);
		Track track = new Track("T");
		TrackClip added = track.addClip(200, original);

		TrackClip right = track.splitClip(added.id(), 700);
		assertNotNull(right);

		TrackClip left = track.getClip(added.id()).orElseThrow();
		assertEquals(500, left.durationMs());
		assertEquals(0, left.clip().fadeOutMs());
		assertEquals(100, left.clip().fadeInMs());
		assertEquals(0, left.sourceOffsetMs());

		assertEquals(700, right.startMs());
		assertEquals(500, right.durationMs());
		assertEquals(500, right.sourceOffsetMs());
		assertEquals(0, right.clip().fadeInMs());
		assertEquals(100, right.clip().fadeOutMs());

		// Phase continuity: right segment sample 0 equals original at 500 ms.
		Clip plain = clip(1000);
		Sampler whole = new Sampler(plain, 48_000, 0);
		Sampler rightSampler = new Sampler(
				new Clip(WaveType.SINE, 500, 1.0, 0, 0, 48_000f, 16, 440.0), 48_000, 500);
		assertEquals(whole.sampleAt(24_000), rightSampler.sampleAt(0), 1e-9);
	}

	@Test
	void trimStartAndEndAdjustOffsetsAndDurations() {
		Track track = new Track("T");
		TrackClip added = track.addClip(0, clip(1000));

		TrackClip trimmed = track.trimStart(added.id(), 250);
		assertNotNull(trimmed);
		assertEquals(250, trimmed.startMs());
		assertEquals(250, trimmed.sourceOffsetMs());
		assertEquals(750, trimmed.durationMs());

		TrackClip trimmedEnd = track.trimEnd(added.id(), 600);
		assertNotNull(trimmedEnd);
		assertEquals(350, trimmedEnd.durationMs());
		assertEquals(250, trimmedEnd.sourceOffsetMs());

		assertNull(track.trimStart(added.id(), 250));
		assertNull(track.trimEnd(added.id(), 600));
	}

	@Test
	void overlapIsRejectedWithoutMutatingTrack() {
		Track track = new Track("T");
		TrackClip first = track.addClip(0, clip(1000));

		assertNull(track.addClip(500, clip(1000)));
		assertEquals(1, track.clips().size());

		TrackClip second = track.addClip(1000, clip(500));
		assertNotNull(second);
		assertNull(track.updateClip(first.id(), 0, clip(1500)));
		assertEquals(1000, track.getClip(first.id()).orElseThrow().durationMs());
	}

	@Test
	void samplerRenderWritesAtRequestedOffset() {
		Sampler sampler = new Sampler(clip(100), 48_000, 0);
		float[] dest = new float[10];
		Arrays.fill(dest, -99f);
		sampler.render(0, dest, 3, 4);
		assertEquals(-99f, dest[2], 0.0);
		assertEquals(-99f, dest[7], 0.0);
		for (int i = 3; i < 7; i++) {
			assertEquals((float) sampler.sampleAt(i - 3), dest[i], 1e-9);
		}
	}

	@Test
	void timelineRendererHonoursMuteSoloAndMaster() {
		Project project = new Project("t");
		Track a = project.addTrack("A");
		Track b = project.addTrack("B");
		a.addClip(0, clip(100));
		b.addClip(0, clip(100));

		MixSnapshot both = project.snapshot();
		float[] rendered = TimelineRenderer.render(both, 0, 480);
		boolean anyNonZero = false;
		for (float value : rendered) {
			if (value != 0.0f) {
				anyNonZero = true;
				break;
			}
		}
		assertTrue(anyNonZero);

		a.setMuted(true);
		float[] mutedA = TimelineRenderer.render(project.snapshot(), 0, 480);
		float[] onlyB = TimelineRenderer.render(
				new Project("solo").snapshot(), 0, 480);
		assertEquals(480, onlyB.length);
		// With A muted, output is B alone: half the two-track sum at peaks is not
		// assumed; instead compare against a snapshot containing only B.
		Project onlyBProject = new Project("b");
		Track onlyBTrack = onlyBProject.addTrack("B");
		onlyBTrack.addClip(0, clip(100));
		float[] expectedB = TimelineRenderer.render(onlyBProject.snapshot(), 0, 480);
		for (int i = 0; i < 480; i++) {
			assertEquals(expectedB[i], mutedA[i], 1e-9);
		}

		b.setSolo(true);
		a.setMuted(false);
		float[] soloB = TimelineRenderer.render(project.snapshot(), 0, 480);
		for (int i = 0; i < 480; i++) {
			assertEquals(expectedB[i], soloB[i], 1e-9);
		}

		project.setMasterVolume(0.5);
		float[] halved = TimelineRenderer.render(project.snapshot(), 0, 480);
		for (int i = 0; i < 480; i++) {
			assertEquals(expectedB[i] * 0.5, halved[i], 1e-6);
		}
	}

	@Test
	void pcmCodecEncodesSignedLittleEndian16() {
		float[] samples = { -1.0f, 0.0f, 1.0f };
		byte[] dest = new byte[6];
		int written = PcmCodec.encode(samples, 0, 3, PcmFormat.DEFAULT, dest, 0);
		assertEquals(6, written);
		assertEquals(0x01, dest[0] & 0xFF);
		assertEquals(0x80, dest[1] & 0xFF);
		assertEquals(0, dest[2] & 0xFF);
		assertEquals(0, dest[3] & 0xFF);
		assertEquals(0xFF, dest[4] & 0xFF);
		assertEquals(0x7F, dest[5] & 0xFF);
	}

	@Test
	void controllerSplitSelectsRightSegmentAndReplaceMissingClipFailsCleanly() {
		WaveController controller = new WaveController();
		try {
			TrackClip added = controller.addDefaultClip(controller.selectedTrackId(), 0);
			assertNotNull(added);

			assertTrue(controller.splitClip(controller.selectedTrackId(), added.id(), 500));
			TrackClip selected = controller.selectedClip().orElseThrow();
			assertEquals(500, selected.startMs());
			assertEquals(500, selected.sourceOffsetMs());

			assertFalse(controller.replaceClip(
					controller.selectedTrackId(), 999_999L, WaveController.defaultClip()));
		} finally {
			controller.close();
		}
	}
}
