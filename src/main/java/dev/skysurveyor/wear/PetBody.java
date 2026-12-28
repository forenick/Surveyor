package dev.skysurveyor.wear;

// where a pet is and how it moves. it only walks where its nose points, so it never slides sideways
final class PetBody {
	// blocks it walks up without a jump, and the highest it jumps on
	private static final double STEP = 0.6;
	private static final double JUMP = 1.3;
	private static final double OVER = 0.28;
	private static final double GRAVITY = 26;
	private static final double NOSE = 0.24;
	private static final double SPEEDS_UP = 16;
	private static final double SLOWS_DOWN = 14;
	private static final double THERE = 0.12;
	private static final double PULL = 3;
	private static final double TURNS = 9;
	private static final double FASTEST_TURN = 620;
	private static final double FLIGHT_PULL = 13;
	private static final double FLIGHT_CALM = 6;

	// speed is of the place itself, drop is how deep it may jump down, face is where to look once there
	record Goal(double x, double y, double z, double speedX, double speedZ, double pace, double drop, double face) {
		double speed() {
			return Math.hypot(speedX, speedZ);
		}
	}

	private final Floor floor;
	double x;
	double y;
	double z;
	double yaw;
	double speed;
	// degrees per second
	double turning;
	// blocks per second up, and how much faster it gets per second
	double rise;
	double push;
	boolean flying;
	boolean onFloor;
	// how hard it came down in this step
	double landed;
	// seconds it wants to go on and can't
	double stuck;
	private double flightX;
	private double flightZ;
	private double stepped;

	PetBody(Floor floor) {
		this.floor = floor;
	}

	void put(double toX, double toY, double toZ, double toYaw, boolean flies) {
		x = toX;
		y = toY;
		z = toZ;
		yaw = toYaw;
		speed = 0;
		turning = 0;
		rise = 0;
		push = 0;
		flying = flies;
		onFloor = !flies;
		stuck = 0;
		flightX = 0;
		flightZ = 0;
		stepped = 0;
	}

	// a stair is one jump up at once, on screen the pet takes a moment for it
	double seenY() {
		return y - stepped;
	}

	void walk(double passed, Goal goal) {
		landed = 0;
		double wantX = goal.speedX() + (goal.x() - x) * PULL;
		double wantZ = goal.speedZ() + (goal.z() - z) * PULL;
		double want = Math.min(goal.pace(), Math.hypot(wantX, wantZ));
		if (goal.speed() < 0.5) {
			double left = Math.max(0, Math.hypot(goal.x() - x, goal.z() - z) - THERE);
			want = Math.min(want, Math.sqrt(2 * SLOWS_DOWN * left) * 0.6);
			if (left == 0) want = 0;
		}
		boolean goes = want > 0.25;
		double heading = goes ? yaw(wantX, wantZ) : Double.isNaN(goal.face()) ? yaw : goal.face();
		turn(passed, heading);
		double along = goes ? want * Math.max(0, Math.cos(Math.toRadians(wrap(heading - yaw)))) : 0;
		double most = (along > speed ? SPEEDS_UP : SLOWS_DOWN) + goal.speed() * 4;
		double before = speed;
		speed += Math.clamp(along - speed, -most * passed, most * passed);
		push += ((speed - before) / passed - push) * (1 - Math.exp(-passed * 10));
		boolean moved = go(passed, goal.drop());
		stuck = goes && !moved ? stuck + passed : Math.max(0, stuck - passed * 2);
		fall(passed);
		stepped *= Math.exp(-passed * 13);
	}

	private boolean go(double passed, double drop) {
		if (speed < 0.01) return true;
		double toX = -Math.sin(Math.toRadians(yaw));
		double toZ = Math.cos(Math.toRadians(yaw));
		if (onFloor) lookAhead(toX, toZ);
		double far = speed * passed;
		if (free(x + toX * far, z + toZ * far, toX, toZ, drop)) {
			x += toX * far;
			z += toZ * far;
			return true;
		}
		// along the wall
		if (Math.abs(toX) > 0.2 && free(x + toX * far, z, Math.signum(toX), 0, drop)) {
			x += toX * far;
			return true;
		}
		if (Math.abs(toZ) > 0.2 && free(x, z + toZ * far, 0, Math.signum(toZ), drop)) {
			z += toZ * far;
			return true;
		}
		// in a jump it keeps its speed, the wall ends in a moment
		if (onFloor) speed *= Math.exp(-passed * 12);
		return false;
	}

	// jumps before it's at the block, a fast one from further away
	private void lookAhead(double toX, double toZ) {
		double ahead = NOSE + 0.12 + speed * 0.13;
		if (!(floor.under(x + toX * ahead, y + STEP, z + toZ * ahead) > y + STEP)) return;
		double top = floor.under(x + toX * ahead, y + JUMP, z + toZ * ahead);
		if (top <= y + JUMP) jump(top - y + OVER);
	}

	void jump(double height) {
		if (!onFloor) return;
		onFloor = false;
		rise = Math.sqrt(2 * GRAVITY * height);
	}

	private boolean free(double toX, double toZ, double noseX, double noseZ, double drop) {
		double step = onFloor ? STEP : 0.2;
		double top = floor.under(toX + noseX * NOSE, y + step, toZ + noseZ * NOSE);
		return top <= y + step && top >= y - drop;
	}

	private void fall(double passed) {
		double top = floor.under(x, y + (onFloor ? STEP : 0.2), z);
		if (onFloor) {
			if (top >= y - STEP) {
				stepped += top - y;
				y = top;
				return;
			}
			onFloor = false;
			rise = speed > 1 ? 2 : 0;
		}
		rise -= GRAVITY * passed;
		y += rise * passed;
		if (rise <= 0 && top >= y) {
			y = top;
			landed = -rise;
			rise = 0;
			onFloor = true;
		}
	}

	void fly(double passed, Goal goal) {
		landed = 0;
		onFloor = false;
		double wasX = flightX;
		double wasZ = flightZ;
		flightX += ((goal.x() - x) * FLIGHT_PULL + (goal.speedX() - flightX) * FLIGHT_CALM) * passed;
		flightZ += ((goal.z() - z) * FLIGHT_PULL + (goal.speedZ() - flightZ) * FLIGHT_CALM) * passed;
		rise += ((goal.y() - y) * FLIGHT_PULL - rise * FLIGHT_CALM) * passed;
		x += flightX * passed;
		y += rise * passed;
		z += flightZ * passed;
		double top = floor.under(x, y, z);
		if (top > y && top - y < 1) y = top;
		speed = Math.hypot(flightX, flightZ);
		turn(passed, speed > 1.2 ? yaw(flightX, flightZ) : Double.isNaN(goal.face()) ? yaw : goal.face());
		double toX = -Math.sin(Math.toRadians(yaw));
		double toZ = Math.cos(Math.toRadians(yaw));
		double faster = ((flightX - wasX) * toX + (flightZ - wasZ) * toZ) / passed;
		push += (faster - push) * (1 - Math.exp(-passed * 8));
	}

	void land() {
		flying = false;
		onFloor = true;
		rise = 0;
		speed = 0;
	}

	void takeOff() {
		flying = true;
		onFloor = false;
		rise = 2.5;
		flightX = -Math.sin(Math.toRadians(yaw)) * speed;
		flightZ = Math.cos(Math.toRadians(yaw)) * speed;
	}

	private void turn(double passed, double to) {
		double rate = Math.clamp(wrap(to - yaw) * TURNS, -FASTEST_TURN, FASTEST_TURN);
		turning += (rate - turning) * (1 - Math.exp(-passed * 16));
		yaw = wrap(yaw + turning * passed);
	}

	// the game's yaw: 0 looks at +z, 90 at -x
	static double yaw(double toX, double toZ) {
		return Math.toDegrees(Math.atan2(-toX, toZ));
	}

	static double wrap(double degrees) {
		double turned = degrees % 360;
		return turned > 180 ? turned - 360 : turned < -180 ? turned + 360 : turned;
	}
}
