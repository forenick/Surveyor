package dev.skysurveyor.leap;

import java.util.ArrayDeque;
import java.util.Deque;

public final class LeapWatch {
	static final long WINDOW_MILLIS = 1000;
	static final long CONFIRM_MILLIS = 500;
	static final double SAME_LOOK = 2;
	static final double SIDE_SHARE = 0.05;

	public record Use(String sword, double yaw, double pitch, boolean onGround, boolean sneaking, long at, int tick) {
		public String kind() {
			return LeapBook.kind(sword, sneaking, onGround);
		}
	}

	public record Leap(Use use, double vx, double vy, double vz, long delay, double forward, double side, boolean clean, int clicks) {
		public LeapBook.Sample sample() {
			return new LeapBook.Sample(use.pitch(), forward, vy);
		}
	}

	private final Deque<Use> uses = new ArrayDeque<>();
	private Leap open;
	private int openUses;
	private long openAt;

	public void onUse(Use use) {
		forget(use.at());
		uses.addLast(use);
	}

	public Leap onMotion(double vx, double vy, double vz, long now) {
		forget(now);
		Use last = uses.peekLast();
		if (last == null) return null;
		boolean oneLook = uses.stream().allMatch(use -> use.kind().equals(last.kind())
				&& Math.abs(wrap(use.yaw() - last.yaw())) <= SAME_LOOK && Math.abs(use.pitch() - last.pitch()) <= SAME_LOOK);
		int count = uses.size();
		uses.clear();
		double radians = Math.toRadians(last.yaw());
		double forward = -vx * Math.sin(radians) + vz * Math.cos(radians);
		double side = vx * Math.cos(radians) + vz * Math.sin(radians);
		double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
		boolean clean = oneLook && Math.abs(side) <= speed * SIDE_SHARE && last.pitch() >= -LeapBook.STEEP && last.pitch() <= LeapBook.STEEP
				&& forward > 0;
		Leap leap = new Leap(last, vx, vy, vz, now - last.at(), forward, side, clean, count);
		open = clean ? leap : null;
		openUses = count;
		openAt = now;
		return leap;
	}

	// each cooldown line answers one click. spam clicks go first, only then was the motion no leap
	public boolean onCooldown(long now) {
		forget(now);
		boolean waiting = open != null && now - openAt < CONFIRM_MILLIS;
		if (waiting && openUses > 1) {
			openUses--;
			return false;
		}
		if (!uses.isEmpty()) {
			uses.removeFirst();
			return false;
		}
		if (!waiting) return false;
		open = null;
		return true;
	}

	public Leap confirmed(long now) {
		if (open == null || now - openAt < CONFIRM_MILLIS) return null;
		Leap leap = open;
		open = null;
		return leap;
	}

	public void clear() {
		uses.clear();
		open = null;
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
