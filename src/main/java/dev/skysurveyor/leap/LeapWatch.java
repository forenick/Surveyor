package dev.skysurveyor.leap;

import java.util.ArrayDeque;
import java.util.Deque;

public final class LeapWatch {
	static final long WINDOW_MILLIS = 1000;
	static final double SAME_LOOK = 2;
	static final double SIDE_SHARE = 0.05;

	public record Use(String sword, double yaw, double pitch, boolean onGround, long at) {
	}

	public record Leap(Use use, double vx, double vy, double vz, long delay, double forward, double side, boolean clean) {
		public LeapBook.Sample sample() {
			return new LeapBook.Sample(use.pitch(), forward, vy);
		}
	}

	private final Deque<Use> uses = new ArrayDeque<>();

	public void onUse(Use use) {
		forget(use.at());
		uses.addLast(use);
	}

	public Leap onMotion(double vx, double vy, double vz, long now) {
		forget(now);
		Use last = uses.peekLast();
		if (last == null) return null;
		boolean oneLook = uses.stream().allMatch(use -> use.sword().equals(last.sword())
				&& Math.abs(wrap(use.yaw() - last.yaw())) <= SAME_LOOK && Math.abs(use.pitch() - last.pitch()) <= SAME_LOOK);
		uses.clear();
		double radians = Math.toRadians(last.yaw());
		double forward = -vx * Math.sin(radians) + vz * Math.cos(radians);
		double side = vx * Math.cos(radians) + vz * Math.sin(radians);
		double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
		boolean clean = oneLook && Math.abs(side) <= speed * SIDE_SHARE && last.pitch() >= -LeapBook.STEEP && last.pitch() <= LeapBook.STEEP
				&& forward > 0;
		return new Leap(last, vx, vy, vz, now - last.at(), forward, side, clean);
	}

	public void clear() {
		uses.clear();
	}

	public static double[] velocity(LeapBook.Launch launch, double yaw) {
		double radians = Math.toRadians(yaw);
		return new double[] {-launch.forward() * Math.sin(radians), launch.up(), launch.forward() * Math.cos(radians)};
	}

	private void forget(long now) {
		while (!uses.isEmpty() && now - uses.peekFirst().at() > WINDOW_MILLIS) uses.removeFirst();
	}

	static double wrap(double degrees) {
		double wrapped = degrees % 360;
		if (wrapped >= 180) wrapped -= 360;
		if (wrapped < -180) wrapped += 360;
		return wrapped;
	}
}
