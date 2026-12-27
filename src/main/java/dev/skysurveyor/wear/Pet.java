package dev.skysurveyor.wear;

import java.util.Random;

import org.joml.Matrix4f;

// one pet that goes along with one player
final class Pet {
	private static final double LOST = 11;
	private static final double LOST_HEIGHT = 5;
	private static final double STUCK = 1.2;
	// a frame that took longer than this is done in parts
	private static final double PART = 0.025;

	final Shape shape;
	final PetBody body;
	// half of how wide it is, in blocks
	final float shadow;
	private final PetMind mind;
	private final PetMotion motion;
	private final PetRig rig;
	private final Spring size = new Spring(2.6, 0.45);
	private boolean here;
	private double leaves;

	Pet(Shape shape, Floor floor, Random random) {
		this.shape = shape;
		rig = new PetRig(shape);
		body = new PetBody(floor);
		mind = new PetMind(shape.gait, floor, random);
		motion = rig.motion();
		shadow = rig.shadow();
	}

	void gone() {
		here = false;
		size.rest(0);
	}

	// one that only lives in its own place, for a picture of it
	void stay(double x, double z) {
		mind.stay(x, z);
		body.put(x, shape.gait.flies() ? PetMind.HOVERS : 0, z, 0, shape.gait.flies());
		here = true;
	}

	void move(double passed, Owner owner) {
		if (!here) {
			come(owner);
			return;
		}
		int parts = (int) Math.ceil(passed / PART);
		for (int i = 0; i < parts; i++) part(passed / parts, owner);
	}

	private void come(Owner owner) {
		// not next to someone who falls or flies past, it waits until they're down
		if (owner.inAir > 0.3 || owner.speed() > 40) return;
		double[] at = mind.arrive(owner);
		if (at == null) return;
		body.put(at[0], at[1], at[2], owner.look, shape.gait.flies());
		here = true;
		leaves = 0;
		size.rest(0);
		body.jump(0.25);
	}

	private void part(double passed, Owner owner) {
		PetBody.Goal goal = mind.plan(passed, owner, body);
		if (body.flying) {
			body.fly(passed, goal);
			if (mind.lands() && body.y - goal.y() < 0.06) body.land();
		} else if (shape.gait.flies() && !mind.lands()) {
			body.takeOff();
		} else {
			if (mind.act() == PetMind.Act.JOY && mind.acting() < 0.1) body.jump(0.22);
			body.walk(passed, goal);
		}
		motion.move(passed, body, mind);
		boolean lost = owner.away(body.x, body.z) > LOST + owner.speed() * 0.4 || Math.abs(owner.y - body.y) > LOST_HEIGHT && owner.inAir < 0.1
				|| body.stuck > STUCK && owner.away(body.x, body.z) > 3.5;
		if (lost || leaves > 0) leaves += passed;
		size.pull(leaves > 0 ? 0 : 1, passed);
		if (leaves > 0.25) gone();
	}

	boolean isHere() {
		return here;
	}

	float size() {
		return (float) Math.max(0, size.at);
	}

	Matrix4f[] pose(double seconds) {
		return rig.pose(motion, seconds);
	}
}
