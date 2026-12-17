package dev.skysurveyor.detection;

public final class TestShafts {
	private TestShafts() {
	}

	public static Shaft entered(long at) {
		return new Shaft(at);
	}
}
