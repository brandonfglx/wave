package net.froglux.wave.sound;

public class Wave {
	public enum WaveType {
		SINE,
		SQUARE,
		TRIANGLE,
		SAWTOOTH,
	}

	public static double sample(WaveType type, double phase) {
		double p = phase - Math.floor(phase);

		return switch (type) {
			case SINE -> Math.sin(2 * Math.PI * p);
			case SQUARE -> p < 0.5 ? -1 : 1;
			case TRIANGLE -> 1 - 4 * Math.abs(Math.round(p - 0.25) - (p - 0.25));
			case SAWTOOTH -> 2 * p - 1;
		};
	}
}
