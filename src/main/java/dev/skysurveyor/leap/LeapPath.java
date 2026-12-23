package dev.skysurveyor.leap;

import java.util.ArrayList;
import java.util.List;

// vanilla's player movement step by step (LivingEntity.travelInAir), numbers and order have to match it
public final class LeapPath {
	public static final float AIR_DRAG = 0.91F;
	public static final float VERTICAL_DRAG = 0.98F;
	public static final float AIR_SPEED = 0.02F;
	public static final float SPRINT_AIR_SPEED = 0.025999999F;
	public static final int MAX_TICKS = 200;
	static final double STILL_FLAT_SQR = 9.0E-6;
	static final double STILL_UP = 0.003;
	static final double SAME = 1.0E-5F;
	private static final float GROUND_SPEED = 0.21600002F;
	private static final float SLIPPERY = 0.6F;
	private static final double SPRINT_JUMP = 0.2;

	public interface World {
		double[] move(double x, double y, double z, double dx, double dy, double dz, boolean onGround);

		boolean fluid(double x, double y, double z);

		default float friction(Point at, Point before, float fallback) {
			return fallback;
		}

		default double[] backOff(double x, double y, double z, double dx, double dz) {
			return new double[] {dx, dz};
		}
	}

	public record Point(double x, double y, double z) {
	}

	public record Start(Point at, double vx, double vy, double vz, boolean onGround, float groundFriction) {
	}

	public record Body(double gravity, float airDrag, float verticalDrag) {
		public static Body of(double gravity, float airDragModifier) {
			return new Body(gravity, modified(AIR_DRAG, airDragModifier), modified(VERTICAL_DRAG, airDragModifier));
		}
	}

	// what the server's leap sets your speed to, and how many ticks you still move by yourself before it arrives
	public record Launch(int delay, double vx, double vy, double vz) {
	}

	public record Jump(double up, double x, double z) {
		public static final Jump NONE = new Jump(0, 0, 0);

		public static Jump of(double power, float yaw, boolean sprinting) {
			double boost = sprinting ? SPRINT_JUMP : 0;
			double radians = Math.toRadians(yaw);
			return new Jump(power, -Math.sin(radians) * boost, Math.cos(radians) * boost);
		}
	}

	public record Push(double airX, double airZ, double groundX, double groundZ, Jump jump) {
		public static final Push NONE = new Push(0, 0, 0, 0, Jump.NONE);

		public static Push of(float sideways, float forward, float yaw, boolean sprinting, float walkSpeed, float groundFriction) {
			float ground = walkSpeed * groundFactor(groundFriction);
			double[] air = input(sideways, forward, yaw, sprinting ? SPRINT_AIR_SPEED : AIR_SPEED);
			double[] walk = input(sideways, forward, yaw, ground);
			return new Push(air[0], air[1], walk[0], walk[1], Jump.NONE);
		}

		public Push jumping(Jump held) {
			return new Push(airX, airZ, groundX, groundZ, held);
		}
	}

	public record Path(List<Point> points, int touchIndex) {
		public boolean landed() {
			return touchIndex >= 0;
		}

		public Point touch() {
			return landed() ? points.get(touchIndex) : null;
		}

		public Point end() {
			return points.get(points.size() - 1);
		}
	}

	private static float groundFactor(float friction) {
		return friction > SLIPPERY ? GROUND_SPEED / (friction * friction * friction) : 1;
	}

	private LeapPath() {
	}

	public static float modified(float friction, float modifier) {
		return Math.clamp(1.0F - (1.0F - friction) * modifier, 0.0F, 1.0F);
	}

	static double[] input(float sideways, float forward, float yaw, float speed) {
		double lengthSqr = (double) sideways * sideways + (double) forward * forward;
		if (lengthSqr < 1.0E-7) return new double[] {0, 0};
		double scale = (lengthSqr > 1 ? 1 / Math.sqrt(lengthSqr) : 1) * speed;
		double x = sideways * scale;
		double z = forward * scale;
		double radians = Math.toRadians(yaw);
		double sin = Math.sin(radians);
		double cos = Math.cos(radians);
		return new double[] {x * cos - z * sin, z * cos + x * sin};
	}

	// half a step either way: moves smoothly between ticks and is on average where a click counts from
	public static Point glide(Point old, Point now, double partial, boolean onGround, World world) {
		double share = partial - 0.5;
		double up = onGround ? 0 : now.y() - old.y();
		double[] moved = world.move(now.x(), now.y(), now.z(), (now.x() - old.x()) * share, up * share, (now.z() - old.z()) * share, false);
		return moved == null ? now : new Point(now.x() + moved[0], now.y() + moved[1], now.z() + moved[2]);
	}

	public static Path simulate(Start start, Body body, Push push, World world, int maxTicks) {
		return simulate(start, new Launch(0, start.vx(), start.vy(), start.vz()), body, push, world, maxTicks);
	}

	// the keys count as let go at the first touch: held on, you would just walk away from the landing spot
	public static Path simulate(Start start, Launch launch, Body body, Push push, World world, int maxTicks) {
		List<Point> points = new ArrayList<>();
		points.add(start.at());
		double x = start.at().x();
		double y = start.at().y();
		double z = start.at().z();
		double vx = start.vx();
		double vy = start.vy();
		double vz = start.vz();
		boolean ground = start.onGround();
		int touch = -1;
		Push keys = push;
		for (int tick = 0; tick < launch.delay() + maxTicks; tick++) {
			if (tick == launch.delay()) {
				vx = launch.vx();
				vy = launch.vy();
				vz = launch.vz();
			}
			if (vx * vx + vz * vz < STILL_FLAT_SQR) {
				vx = 0;
				vz = 0;
			}
			if (Math.abs(vy) < STILL_UP) vy = 0;
			float groundFriction = ground && tick > 0 ? world.friction(points.getLast(), points.get(points.size() - 2), start.groundFriction())
					: start.groundFriction();
			float friction = ground ? groundFriction * body.airDrag() : body.airDrag();
			if (ground && keys.jump().up() > 0) {
				vx += keys.jump().x();
				vy = Math.max(keys.jump().up(), vy);
				vz += keys.jump().z();
				// vanilla waits 10 ticks before a held key jumps again
				keys = keys.jumping(Jump.NONE);
			}
			if (ground) {
				double scale = groundFactor(groundFriction) / groundFactor(start.groundFriction());
				vx += keys.groundX() * scale;
				vz += keys.groundZ() * scale;
			} else {
				vx += keys.airX();
				vz += keys.airZ();
			}
			double dx = vx;
			double dz = vz;
			if (ground && vy <= 0) {
				double[] kept = world.backOff(x, y, z, dx, dz);
				dx = kept[0];
				dz = kept[1];
			}
			double[] moved = world.move(x, y, z, dx, vy, dz, ground);
			if (moved == null) return new Path(points, touch);
			x += moved[0];
			y += moved[1];
			z += moved[2];
			points.add(new Point(x, y, z));
			boolean launched = tick >= launch.delay();
			if (world.fluid(x, y, z)) return new Path(points, !launched || touch >= 0 ? touch : points.size() - 1);
			boolean hitY = moved[1] != vy;
			ground = hitY && vy < 0;
			if (Math.abs(moved[0] - dx) >= SAME) vx = 0;
			if (Math.abs(moved[2] - dz) >= SAME) vz = 0;
			if (hitY) vy = 0;
			vy -= body.gravity();
			vx *= friction;
			vy *= body.verticalDrag();
			vz *= friction;
			if (!ground || !launched) continue;
			if (touch < 0) {
				touch = points.size() - 1;
				keys = Push.NONE;
			}
			if (vx * vx + vz * vz < STILL_FLAT_SQR) break;
		}
		return new Path(points, touch);
	}
}
