package net.froglux.wave.io;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.froglux.wave.composer.MixSnapshot;
import net.froglux.wave.composer.TrackClip;
import net.froglux.wave.composer.TrackSnapshot;
import net.froglux.wave.sound.Clip;
import net.froglux.wave.sound.PcmFormat;
import net.froglux.wave.sound.Wave.WaveType;

public class ClipFileIO {
	private static final Pattern NOTE_NAME = Pattern.compile("(?i)^[(A-G)]([#b])?(-?\\d+)$");

	public record PlannedClip(long startMs, long sourceOffsetMs, Clip clip) {}

	public record TrackSection(String name, double volume, boolean muted, boolean solo, List<PlannedClip> clips) {
		public TrackSection {
			clips = List.copyOf(clips);
		}
	}

	public record ParsedClipFile(double masterVolume, PcmFormat outputFormat, List<TrackSection> tracks) {
		public ParsedClipFile {
			tracks = List.copyOf(tracks);
		}
	}

	private ClipFileIO() {}

	private static final class Defaults {
		public WaveType type = WaveType.SINE;
		public double volume = 0.8;
		public int fadeInMs = 10;
		public int fadeOutMs = 10;
		public float sampleRate = 48_000f;
		public int bitRate = 16;
	}

	private static final class SectionBuilder {
		public final String name;
		public double volume = 1;
		public boolean muted;
		public boolean solo;
		public final List<PlannedClip> clips = new ArrayList<>();
		public long cursorMs;

		public SectionBuilder(String name) {
			this.name = name;
		}
	}

	public static ParsedClipFile parse(Path path) throws IOException, ParseException {
		List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);

		double bpm = 120;
		double masterVolume = 1;
		PcmFormat outputFormat = PcmFormat.DEFAULT;
		Defaults defaults = new Defaults();
		Map<String, SectionBuilder> sections = new LinkedHashMap<>();
		SectionBuilder curr = null;

		for (int i = 0; i < lines.size(); i++) {
			int line = i + 1;
			String trimmed = lines.get(i).trim();
			if (trimmed.isEmpty() || trimmed.startsWith("#")) {
				continue;
			}

			String[] tokens = trimmed.split("\\s+");
			String head = tokens[0];

			if (head.startsWith("masterVolume=")) {
				requireCount(tokens, 1, line);
				masterVolume = parseDouble(head.substring("masterVolume=".length()), "masterVolume", line);

				if (masterVolume < 0 || masterVolume > 1) {
					throw new ParseException("masterVolume must be between 0 and 1", line);
				}
			} else if (head.startsWith("outputFormat=")) {
				requireCount(tokens, 1, line);
				outputFormat = parseOutputFormat(head.substring("outputFormat=".length()), line);
			} else {
				switch (head) {
					case "bpm" -> {
						requireCount(tokens, 2, line);
						bpm = parseDouble(tokens[1], "bpm", line);
						if (bpm <= 0) {
							throw new ParseException("bpm must be positive", line);
						}
					}
					case "defaults" -> {
						if (tokens.length < 2) {
							throw new ParseException("defaults requires at least one key=value", line);
						}

						applyClipKeys(tokens, 1, line, defaults, null);
					}
					case "track" -> {
						curr = parseTrackLine(tokens, line, sections);
					}
					case "rest" -> {
						if (curr == null) {
							throw new ParseException("rest before any track", line);
						}

						requireCount(tokens, 2, line);
						curr.cursorMs += parseDurationMs(tokens[1], bpm, line);
					}
					default -> {
						if (curr == null) {
							throw new ParseException("note before any track", line);
						}

						parseNote(tokens, line, curr, defaults, bpm);
					}
				}
			}
		}

		List<TrackSection> parsed = new ArrayList<>();
		for (SectionBuilder section : sections.values()) {
			parsed.add(new TrackSection(section.name, section.volume, section.muted, section.solo, section.clips));
		}

		return new ParsedClipFile(masterVolume, outputFormat, parsed);
	}

	public static void export(MixSnapshot snapshot, Path output) throws IOException {
		StringBuilder text = new StringBuilder();
		text.append("# waveclip 1\n");
		text.append("masterVolume=").append(snapshot.masterVolume()).append('\n');
		text.append("outputFormat=").append(snapshot.outputFormat().sampleRate()).append('/').append(snapshot.outputFormat().bitDepth()).append('\n');

		for (TrackSnapshot track : snapshot.tracks()) {
			String name = track.name().replaceAll("[\\r\\n]+", "").trim();
			text.append("track ").append(name)
				.append(" volume=").append(track.volume())
				.append(" muted=").append(track.muted())
				.append(" solo=").append(track.solo())
				.append('\n');
			
			List<TrackClip> clips = new ArrayList<>(track.clips());
			clips.sort(Comparator.comparingLong(TrackClip::startMs));

			long cursor = 0;
			for (TrackClip placement : clips) {
				if (placement.startMs() > cursor) {
					text.append("rest ").append(placement.startMs() - cursor).append('\n');
				}

				Clip clip = placement.clip();
				text.append(clip.freq()).append(' ').append(clip.durationMs())
					.append(" type=").append(clip.type())
					.append(" volume=").append(clip.volume())
					.append(" fadeIn=").append(clip.fadeInMs())
					.append(" fadeOut=").append(clip.fadeOutMs())
					.append(" sampleRate=").append(formatSampleRate(clip.sampleRate()))
					.append(" bitRate=").append(clip.bitRate());
				
				if (placement.sourceOffsetMs() > 0) {
					text.append(" offset=").append(placement.sourceOffsetMs());
				}

				text.append('\n');
				cursor = placement.endMs();
			}
		}

		Files.writeString(output, text.toString(), StandardCharsets.UTF_8);
	}

	private static String formatSampleRate(float sampleRate) {
		if (sampleRate == Math.rint(sampleRate)) {
			return Long.toString((long) sampleRate);
		}

		return Float.toString(sampleRate);
	}

	private static  SectionBuilder parseTrackLine(String[] tokens, int line, Map<String, SectionBuilder> sections) throws ParseException {
		int index = 1;
		List<String> nameTokens = new ArrayList<>();
		while (index < tokens.length && !tokens[index].contains("=")) {
			nameTokens.add(tokens[index++]);
		}

		if (nameTokens.isEmpty()) {
			throw new ParseException("track requires a name", line);
		}

		String name = String.join(" ", nameTokens);
		SectionBuilder existing = sections.get(name);
		if (existing != null) {
			if (index < tokens.length) {
				throw new ParseException("settings for track '" + name + "' may only appear on its first track line", line);
			}
			return existing;
		}

		SectionBuilder section = new SectionBuilder(name);
		Set<String> seen = new HashSet<>();
		for (; index < tokens.length; index++) {
			String[] keyVal = parseKeyValue(tokens[index], line);
			if (!seen.add(keyVal[0])) {
				throw new ParseException("Duplicate key: " + keyVal[0], line);
			}

			switch (keyVal[0]) {
				case "volume" -> {
					section.volume = parseDouble(keyVal[1], "volume", line);
					if (section.volume < 0 || section.volume > 1) {
						throw new ParseException("volume must be between 0 and 1", line);
					}
				}
				case "muted" -> section.muted = parseBoolean(keyVal[1], "muted", line);
				case "solo" -> section.solo = parseBoolean(keyVal[1], "solo", line);
				default -> throw new ParseException("Unknown track key: " + keyVal[0], line);
			}
		}

		sections.put(name, section);
		return section;
	}

	private static void parseNote(String[] tokens, int line, SectionBuilder section, Defaults defaults, double bpm) throws ParseException {
		if (tokens.length < 2) {
			throw new ParseException("Note requires a frequency and duration", line);
		}

		double freq = parseFrequency(tokens[0], line);
		double durationMs = parseDurationMs(tokens[1], bpm, line);

		Defaults effective = new Defaults();
		effective.type = defaults.type;
		effective.volume = defaults.volume;
		effective.fadeInMs = defaults.fadeInMs;
		effective.fadeOutMs = defaults.fadeOutMs;
		effective.sampleRate = defaults.sampleRate;
		effective.bitRate = defaults.bitRate;

		Long at = null;
		long offset = 0;
		Set<String> seen = new HashSet<>();
		for (int i = 2; i < tokens.length; i++) {
			String[] keyVal = parseKeyValue(tokens[i], line);
			if (!seen.add(keyVal[0])) {
				throw new ParseException("Duplicate key: " + keyVal[0], line);
			}

			switch (keyVal[0]) {
				case "at" -> at = parseNonNegativeLong(keyVal[1], "at", line);
				case "offset" -> offset = parseNonNegativeLong(keyVal[1], "offset", line);
				default -> applyClipKey(effective, keyVal[0], keyVal[1], line);
			}
		}
		
		Clip clip;
		try {
			clip = new Clip(effective.type, (int) Math.round(durationMs), effective.volume, effective.fadeInMs, effective.fadeOutMs, effective.sampleRate, effective.bitRate, freq);
		} catch (IllegalArgumentException e) {
			throw new ParseException(e.getMessage(), line);
		}

		long start = at != null ? at : section.cursorMs;
		long end = start + clip.durationMs();
		for (PlannedClip planned : section.clips) {
			long plannedEnd = planned.startMs() + planned.clip().durationMs();
			if (start < plannedEnd && planned.startMs() < end) {
				throw new ParseException("Note at " + start + " ms overlaps a clip already placed on track " + section.name, line);
			}
		}

		section.clips.add(new PlannedClip(start, offset, clip));
		section.cursorMs = end;
	}

	private static void applyClipKeys(String[] tokens, int from, int line, Defaults target, Set<String> seen) throws ParseException {
		Set<String> localSeen = seen != null ? seen : new HashSet<>();
		for (int i = from; i < tokens.length; i++) {
			String[] keyVal = parseKeyValue(tokens[i], line);
			if (!localSeen.add(keyVal[0])) {
				throw new ParseException("Duplicate key: " + keyVal[0], line);
			}

			applyClipKey(target, keyVal[0], keyVal[1], line);
		}
	}

	private static void applyClipKey(Defaults target, String key, String val, int line) throws ParseException {
		switch (key) {
			case "type" -> {
				try {
					target.type = WaveType.valueOf(val.toUpperCase());
				} catch (IllegalArgumentException e) {
					throw new ParseException("Unknown waveform type: " + val, line);
				}
			}
			case "volume" -> {
				target.volume = parseDouble(val, "volume", line);
				if (target.volume < 0 || target.volume > 1) {
					throw new ParseException("volume must be between 0 and 1", line);
				}
			}
			case "fadeIn" -> target.fadeInMs = parseNonNegativeInt(val, "fadeIn", line);
			case "fadeOut" -> target.fadeOutMs = parseNonNegativeInt(val, "fadeOut", line);
			case "sampleRate" -> target.sampleRate = (float) parseDouble(val, "sampleRate", line);
			case "bitRate" -> target.bitRate = parseInt(val, "bitRate", line);
			default -> throw new ParseException("Unknown clip key: " + key, line);
		}
	}

	private static double parseFrequency(String token, int line) throws ParseException {
		Matcher note = NOTE_NAME.matcher(token);
		if (note.matches()) {
			int semitone = switch (Character.toUpperCase(note.group(1).charAt(0))) {
				case 'C' -> 0;
				case 'D' -> 2;
				case 'E' -> 4;
				case 'F' -> 5;
				case 'G' -> 7;
				case 'A' -> 9;
				case 'B' -> 11;
				default -> throw new ParseException("invalid note: " + token, line);
			};

			String accidental = note.group(2);
			if ("#".equals(accidental)) {
				semitone++;
			} else if (accidental != null && accidental.equalsIgnoreCase("b")) {
				semitone--;
			}

			int octave = Integer.parseInt(note.group(3));
			int midi = (octave + 1) * 12 + semitone;
			return 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
		}

		double freq = parseDouble(token, "frequency", line);
		if (freq <= 0) {
			throw new ParseException("frequency must be positive", line);
		}

		return freq;
	}

	private static long parseDurationMs(String token, double bpm, int line) throws ParseException {
		if (token.endsWith("b") && token.length() > 1) {
			double beats = parseDouble(token.substring(0, token.length() - 1), "duration", line);
			if (beats <= 0) {
				throw new ParseException("duration must be positive", line);
			}

			long ms = Math.round(beats * 60_000.0 / bpm);
			if (ms < 1) {
				throw new ParseException("duration rounds less than 1 ms", line);
			}

			return ms;
		}

		long ms = parseLong(token, "duration", line);
		if (ms <= 0) {
			throw new ParseException("duration must be positive", line);
		}

		return ms;
	}

	private static PcmFormat parseOutputFormat(String val, int line) throws ParseException {
		String[] parts = val.split("/", -1);
		if (parts.length != 2) {
			throw new ParseException("outputFormat must be samples/bitDepth", line);
		}

		int rate = parseInt(parts[0], "outputFormat sampleRate", line);
		int depth = parseInt(parts[1], "outputFormat bitDepth", line);

		try {
			return new PcmFormat(rate, depth);
		} catch (IllegalArgumentException e) {
			throw new ParseException(e.getMessage(), line);
		}
	}

	private static String[] parseKeyValue(String token, int line) throws ParseException {
		int eq = token.indexOf("=");
		if (eq <= 0) {
			throw new ParseException("Expected key=value but found " + token, line);
		}
		return new String[] { token.substring(0, eq), token.substring(eq + 1) };
	}

	private static double parseDouble(String val, String label, int line) throws ParseException {
		try {
			double parsed = Double.parseDouble(val);
			if (!Double.isFinite(parsed)) {
				throw new ParseException(label + " is not a finite number", line);
			}
			return parsed;
		} catch (NumberFormatException _) {
			throw new ParseException(label + " is not an number", line);
		}
	}

	private static int parseInt(String val, String label, int line) throws ParseException {
		try {
			return Integer.parseInt(val);
		} catch (NumberFormatException _) {
			throw new ParseException(label + " is not an integer", line);
		}
	}

	private static int parseNonNegativeInt(String val, String label, int line) throws ParseException {
		int parsed = parseInt(val, label, line);
		if (parsed < 0) {
			throw new ParseException(label + " must be non-negative", line);
		}
		return parsed;
	}

	private static long parseLong(String val, String label, int line) throws ParseException {
		try {
			return Long.parseLong(val);
		} catch (NumberFormatException _) {
			throw new ParseException(label + " is not an integer", line);
		}
	}

	private static long parseNonNegativeLong(String val, String label, int line) throws ParseException {
		long parsed = parseLong(val, label, line);
		if (parsed < 0) {
			throw new ParseException(label + " must be non-negative", line);
		}
		return parsed;
	}

	private static boolean parseBoolean(String val, String label, int line) throws ParseException {
		if ("true".equalsIgnoreCase(val)) {
			return true;
		}

		if ("false".equalsIgnoreCase(val)) {
			return false;
		}

		throw new ParseException(label + " must be true or false", line);
	}

	private static void requireCount(String[] tokens, int expected, int line) throws ParseException {
		if (tokens.length != expected) {
			throw new ParseException("Expected " + expected + " token(s) but found " + tokens.length, line);
		}
	}
}
