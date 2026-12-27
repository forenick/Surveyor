package dev.skysurveyor.wear;

// follows a value with some weight. bounce 0 comes to rest at once, 1 keeps swinging
final class Spring {
	private final double strength;
	private final double damping;
	double at;
	private double speed;

	Spring(double perSecond, double bounce) {
		double turns = 2 * Math.PI * perSecond;
		strength = turns * turns;
		damping = 2 * turns * (1 - bounce);
	}

	void pull(double to, double passed) {
		speed += ((to - at) * strength - speed * damping) * passed;
		at += speed * passed;
	}

	void kick(double by) {
		speed += by;
	}

	void rest(double value) {
		at = value;
		speed = 0;
	}
}
