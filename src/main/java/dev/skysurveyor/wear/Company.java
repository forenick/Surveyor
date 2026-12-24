package dev.skysurveyor.wear;

// what goes along with one player: where the pet is, and how long he stands still
final class Company {
	private static final double STILL_SECONDS = 10;
	private static final double MOVED = 0.05;
	private static final double LOST = 8;
	private static final double CATCH_UP = 5;
	private static final double CATCH_UP_HEIGHT = 9;
	private static final double WALKING = 0.6;

	// a pet stays beside and a bit behind, so it's never between you and what you look at
	private static final double RIGHT = 0.85;
	private static final double BEHIND = 0.35;
	private static final double SHOULDER = 1.2;

	private double seen = Double.NaN;
	private double stoodX;
	private double stoodY;
	private double stoodZ;
	private double stoodSince;
	private double grown;
	private double x;
	private double y;
	private double z;
	private float yaw;
	private double walk;

	// seconds stand still in a paused game, and the settings' preview is a moment ahead of the world
	void move(double seconds, double px, double py, double pz, float bodyYaw, boolean flies) {
		double angle = Math.toRadians(bodyYaw);
		double toX = px - Math.cos(angle) * RIGHT + Math.sin(angle) * BEHIND;
		double toY = py + (flies ? SHOULDER : 0);
		double toZ = pz - Math.sin(angle) * RIGHT - Math.cos(angle) * BEHIND;
		double passed = seconds - seen;
		if (!(passed > -1 && passed < 1) || far(toX - x, toY - y, toZ - z, LOST)) {
			x = toX;
			y = toY;
			z = toZ;
			yaw = bodyYaw;
			walk = 0;
			grown = 0;
			seen = seconds;
			stand(seconds, px, py, pz);
		} else if (passed > 0) {
			follow(passed, toX, toY, toZ, bodyYaw);
			if (far(px - stoodX, py - stoodY, pz - stoodZ, MOVED)) stand(seconds, px, py, pz);
			boolean still = seconds - stoodSince >= STILL_SECONDS;
			grown = Math.clamp(grown + passed * (still ? 1.2 : -4), 0, 1);
		}
		seen = Math.max(seen, seconds);
	}

	private void follow(double passed, double toX, double toY, double toZ, float bodyYaw) {
		double part = 1 - Math.exp(-passed * CATCH_UP);
		double byX = (toX - x) * part;
		double byZ = (toZ - z) * part;
		x += byX;
		z += byZ;
		y += (toY - y) * (1 - Math.exp(-passed * CATCH_UP_HEIGHT));
		float turn = (bodyYaw - yaw) % 360;
		if (turn > 180) turn -= 360;
		if (turn < -180) turn += 360;
		yaw += turn * (float) part;
		boolean walks = Math.hypot(byX, byZ) / passed > WALKING;
		walk = Math.clamp(walk + passed * (walks ? 6 : -4), 0, 1);
	}

	private void stand(double seconds, double px, double py, double pz) {
		stoodX = px;
		stoodY = py;
		stoodZ = pz;
		stoodSince = seconds;
	}

	private static boolean far(double dx, double dy, double dz, double distance) {
		return dx * dx + dy * dy + dz * dz > distance * distance;
	}

	double x() {
		return x;
	}

	double y() {
		return y;
	}

	double z() {
		return z;
	}

	float yaw() {
		return yaw;
	}

	float walk() {
		return (float) walk;
	}

	// what's under him comes up slowly after he stood still, and is gone fast
	float grown() {
		return (float) (grown * grown * (3 - 2 * grown));
	}
}
