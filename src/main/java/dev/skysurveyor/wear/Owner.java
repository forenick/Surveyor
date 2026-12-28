package dev.skysurveyor.wear;

// the player as the pet sees them
final class Owner {
	private static final double SETTLE = 12;
	private static final double MOVED = 0.05;
	private static final double WALKS = 1;
	private static final double JUMPED = 4;

	double x;
	double y;
	double z;
	float look;
	// blocks per second, smoothed: positions come in steps on other players
	double speedX;
	double speedZ;
	// where they last stood, so a jump doesn't count as going up
	double floor;
	double inAir;
	double still;
	double walking;
	private double stoodX;
	private double stoodY;
	private double stoodZ;

	void start(double px, double py, double pz, float yaw) {
		x = px;
		y = py;
		z = pz;
		look = yaw;
		speedX = 0;
		speedZ = 0;
		floor = py;
		inAir = 0;
		walking = 0;
		stand();
	}

	void move(double passed, double px, double py, double pz, float yaw, boolean onGround) {
		// a teleport isn't running
		if (Math.hypot(px - x, pz - z) > JUMPED) {
			start(px, py, pz, yaw);
			return;
		}
		double part = 1 - Math.exp(-passed * SETTLE);
		speedX += ((px - x) / passed - speedX) * part;
		speedZ += ((pz - z) / passed - speedZ) * part;
		x = px;
		y = py;
		z = pz;
		look = yaw;
		inAir = onGround ? 0 : inAir + passed;
		if (onGround) floor = py;
		walking = speed() > WALKS ? walking + passed : 0;
		still += passed;
		if (Math.abs(px - stoodX) + Math.abs(py - stoodY) + Math.abs(pz - stoodZ) > MOVED) stand();
	}

	private void stand() {
		stoodX = x;
		stoodY = y;
		stoodZ = z;
		still = 0;
	}

	double speed() {
		return Math.hypot(speedX, speedZ);
	}

	double away(double fromX, double fromZ) {
		return Math.hypot(fromX - x, fromZ - z);
	}
}
