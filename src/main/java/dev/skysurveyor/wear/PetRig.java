package dev.skysurveyor.wear;

import org.joml.Matrix4f;
import org.joml.Vector3f;

// puts a pet's parts where its motion wants them. they're known by name, left ones hang left of the middle
final class PetRig {
	private enum Role {
		OTHER, BODY, MIDDLE, NECK, HEAD, JAW, TURNS, TILTS, LEG, SHIN, ARM, WING, TIP, TAIL, TRUNK, EAR
	}

	private static final double ROUND = 2 * Math.PI;

	private final Shape shape;
	private final Gait gait;
	private final Role[] roles;
	private final int[] side;
	// place in a tail or trunk
	private final int[] link;
	private final boolean[] front;
	// a mole's front paws lie flat already
	private final boolean[] paddles;
	private double legs;
	// the lowest of the body, and how it sits with its front legs straight
	private double low;
	private double sits;
	private double sinks;
	// 1 can put its nose down as far as it likes, short legs leave less room
	private double bows;

	PetRig(Shape shape) {
		this.shape = shape;
		gait = shape.gait;
		int count = shape.parts.size();
		roles = new Role[count];
		side = new int[count];
		link = new int[count];
		front = new boolean[count];
		paddles = new boolean[count];
		for (int i = 0; i < count; i++) {
			Shape.Part part = shape.parts.get(i);
			roles[i] = role(part.name());
			side[i] = part.pivot()[0] < 0 ? -1 : 1;
			front[i] = part.pivot()[2] > 0;
			if ((roles[i] == Role.TAIL || roles[i] == Role.TRUNK) && part.parent() >= 0 && roles[part.parent()] == roles[i]) link[i] = link[part.parent()] + 1;
		}
		measure();
	}

	private static Role role(String name) {
		if (name.matches("(body|base).*")) return Role.BODY;
		if (name.matches("(leg|foot|ft).*")) return Role.LEG;
		if (name.matches("tr\\d")) return Role.TRUNK;
		return switch (name.replaceAll("[-\\d.]+|(?<=^(arm|wing|tip|paw))[lr]$", "")) {
			case "mid" -> Role.MIDDLE;
			case "neck" -> Role.NECK;
			case "head" -> Role.HEAD;
			case "jaw" -> Role.JAW;
			case "yoke" -> Role.TURNS;
			case "scope" -> Role.TILTS;
			case "paw" -> Role.LEG;
			case "shin" -> Role.SHIN;
			case "arm" -> Role.ARM;
			case "wing" -> Role.WING;
			case "tip" -> Role.TIP;
			case "tail" -> Role.TAIL;
			case "ear" -> Role.EAR;
			default -> Role.OTHER;
		};
	}

	private void measure() {
		float[] hip = null;
		double back = 0;
		for (int i = 0; i < roles.length; i++) {
			Shape.Part part = shape.parts.get(i);
			if (roles[i] == Role.LEG) {
				legs = Math.max(legs, part.down());
				paddles[i] = part.ahead() > part.down();
				if (front[i]) hip = part.pivot();
			} else if (roles[i] == Role.SHIN) {
				legs = Math.max(legs, -part.pivot()[1] + part.down());
			} else if (roles[i] == Role.BODY) {
				low = -part.down();
				back = -part.back();
			}
		}
		bows = gait == Gait.AMBLE ? 0.3 : gait == Gait.TROT ? Math.clamp(legs / 3.4, 0.3, 1) : 1;
		if (hip == null) return;
		// tips up until the seat is on the floor
		for (int angle = 0; angle <= 30; angle++) {
			double sin = Math.sin(Math.toRadians(angle));
			double cos = Math.cos(Math.toRadians(angle));
			double body = legs - hip[1] * cos - hip[2] * sin;
			if (body + low * cos + back * 0.9 * sin < 0) break;
			sits = angle;
			sinks = body;
		}
	}

	PetMotion motion() {
		double full = 4 * legs * Math.sin(Math.toRadians(gait.swing)) * shape.scale / 16;
		boolean flippers = false;
		for (Role role : roles) flippers |= role == Role.WING;
		return new PetMotion(gait, full, gait == Gait.WADDLE && flippers);
	}

	Matrix4f[] pose(PetMotion m, double seconds) {
		return shape.pose(seconds, whole(m), (part, joint) -> move(part, joint, m, seconds));
	}

	// the pet as one piece: a jump, a lean, a fall on its belly
	private Matrix4f whole(PetMotion m) {
		double squash = Math.clamp(m.squash.at, -0.35, 0.25);
		double up = 0;
		double on = 0;
		double turnX = m.pitch.at * (gait == Gait.TRIPOD ? 0.5 : 1);
		double turnZ = m.lean.at;
		if (gait.hops()) {
			double hop = PetMotion.hop(m.step);
			double air = Math.sin(Math.PI * hop) * m.moving;
			up = air * (2.5 + 2.5 * m.running);
			on = (hop - (m.step - Math.floor(m.step))) * m.moving * 5;
			if (gait == Gait.HOP) squash += (hop == 0 ? -0.13 : 0.08 * Math.sin(ROUND * hop)) * m.moving;
			else turnX += Math.sin(ROUND * hop) * 9 * m.moving;
			// it lands on one edge, then on the other
			turnZ += Math.sin(Math.PI * m.step) * (gait == Gait.ROCK ? 7 : 3) * m.moving;
		}
		if (m.act == PetMind.Act.SHAKE && m.flying < 0.5) turnZ += shake(m) * 7;
		if (gait == Gait.PERCH && legs == 0) up += Math.abs(Math.sin(ROUND * m.step)) * 1.8 * m.moving * (1 - m.flying);
		Matrix4f whole = new Matrix4f().translate(0, (float) up, (float) on);
		if (m.sliding > 0.01) slide(whole, m);
		// a dead one lies on its back
		if (gait == Gait.MARCH && m.lying > 0.01) {
			whole.translate(0, (float) (3.6 * m.lying), (float) (shape.top * 0.45 * m.lying)).rotateX(radians(-88 * smooth(m.lying)));
		}
		float middle = (float) (shape.top * 0.35);
		whole.translate(0, middle, 0).rotateZ(radians(turnZ)).rotateX(radians(turnX * (1 - m.sliding))).translate(0, -middle, 0);
		return whole.scale((float) (1 - squash * 0.5), (float) (1 + squash), (float) (1 - squash * 0.5));
	}

	private void slide(Matrix4f whole, PetMotion m) {
		double down = smooth(m.sliding);
		double hop = Math.sin(Math.PI * m.sliding) * 3;
		whole.translate(0, (float) (3 * down + hop), (float) (-shape.top * 0.45 * down)).rotateX(radians(82 * down + m.pitch.at * 0.6));
	}

	private void move(int part, Shape.Joint joint, PetMotion m, double seconds) {
		switch (roles[part]) {
			case BODY -> body(joint, m, seconds);
			case LEG -> leg(part, joint, m);
			case SHIN -> joint.turn[0] += (float) (lifts(phase(part, m), duty(m)) * 46 * m.moving + 26 * m.inAir);
			case NECK -> joint.turn[0] += (float) (m.running * 10 - bob(m) * 5 + sniff(m) * 40);
			case HEAD -> head(joint, m, seconds);
			case MIDDLE -> joint.turn[2] += (float) (-m.lean.at * 0.4 + Math.sin(Math.PI * m.step - 0.6) * 4 * m.moving + shake(m) * 5);
			case TURNS -> joint.turn[1] -= (float) m.lookYaw.at;
			case TILTS -> joint.turn[0] += (float) (m.lookPitch.at + sniff(m) * 25);
			case JAW -> joint.turn[0] += (float) (4 + 3 * Math.sin(seconds * 1.7) + 14 * m.running + (m.act == PetMind.Act.JOY ? 18 : 0));
			case ARM -> arm(part, joint, m, seconds);
			case WING -> wing(part, joint, m, seconds);
			case TIP -> joint.turn[2] += (float) (side[part] * (Math.sin(ROUND * (beat(m) - 0.16)) * 26 * m.power - 8) * m.flying);
			case TAIL -> tail(part, joint, m, seconds);
			case TRUNK -> trunk(part, joint, m, seconds);
			case EAR -> joint.turn[1] += (float) (side[part] * (10 + 8 * Math.sin(seconds * 2.1) * Math.max(0, Math.sin(seconds * 0.6)) - 22 * m.running * bob(m)));
			case OTHER -> {
			}
		}
	}

	private void body(Shape.Joint joint, PetMotion m, double seconds) {
		double breath = Math.sin(seconds * (m.lying > 0.5 ? 1.5 : 2.4)) * (1 - m.moving) * (gait == Gait.ROCK ? 0 : 1);
		joint.size[1] += (float) (breath * 0.012);
		joint.size[0] += (float) (breath * 0.008);
		double gallop = m.running * m.moving * (1 - m.inAir);
		if (gait == Gait.TROT || gait == Gait.AMBLE) {
			joint.turn[0] -= (float) (Math.sin(ROUND * m.step) * 9 * gallop);
			joint.place[1] += (float) (Math.max(0, Math.sin(ROUND * (m.step - 0.3))) * legs * 0.55 * gallop + Math.abs(bob(m)) * 0.3 * m.moving * (1 - m.running));
			joint.turn[2] += (float) (Math.sin(ROUND * m.step) * 2.5 * m.moving * (1 - m.running));
			joint.turn[0] -= (float) (sits * smooth(m.sitting));
			joint.place[1] += (float) (sinks - joint.place[1]) * (float) smooth(m.sitting);
			joint.place[1] += (float) (-low - joint.place[1]) * (float) smooth(m.lying);
			if (m.act == PetMind.Act.STRETCH) {
				joint.turn[0] += (float) (16 * bows * hold(m.acting));
				joint.place[1] -= (float) (legs * 0.2 * hold(m.acting));
			}
		} else if (gait == Gait.WADDLE) {
			double upright = m.moving * (1 - m.sliding);
			joint.turn[2] += (float) (Math.sin(ROUND * m.step) * 10 * upright);
			joint.turn[1] += (float) (Math.cos(ROUND * m.step) * 9 * upright);
			joint.place[1] += (float) (Math.abs(Math.sin(ROUND * m.step)) * 0.5 * upright);
		} else if (gait == Gait.MARCH) {
			joint.turn[2] += (float) (Math.sin(ROUND * m.step) * 4 * m.moving);
			joint.turn[1] += (float) (Math.cos(ROUND * m.step) * 7 * m.moving);
			joint.turn[0] += (float) (12 * m.running * m.moving);
			joint.place[1] += (float) (Math.abs(bob(m)) * (0.4 + 0.9 * m.running) * m.moving - (joint.place[1] - 1.3) * smooth(m.sitting));
		} else if (gait == Gait.STRIDE || gait == Gait.TRIPOD) {
			joint.place[1] += (float) (Math.abs(bob(m)) * (0.5 + 0.7 * m.running) * m.moving);
			joint.turn[2] += (float) (Math.sin(ROUND * m.step) * 3 * m.moving);
			joint.turn[1] += (float) (Math.cos(ROUND * m.step) * 4 * m.moving);
			joint.turn[0] += (float) (sniff(m) * 14);
		} else if (gait.flies()) {
			joint.place[1] += (float) (Math.cos(ROUND * beat(m)) * 0.7 * m.power * m.flying);
			joint.turn[2] += (float) (shake(m) * 6 * m.flying);
			joint.turn[0] += (float) (sniff(m) * 30 * (1 - m.flying));
		}
	}

	private void head(Shape.Joint joint, PetMotion m, double seconds) {
		boolean upright = gait != Gait.HOP && gait != Gait.WADDLE;
		double level = m.pitch.at * 0.6 - sits * m.sitting + Math.sin(ROUND * m.step) * -7 * m.running * m.moving * (gait == Gait.TROT ? 1 : 0);
		double yaw = m.lookYaw.at * (1 - m.sliding);
		joint.turn[1] -= (float) yaw;
		joint.turn[0] += (float) (m.lookPitch.at * (1 - m.sliding) - (upright ? level : 0) - 64 * smooth(m.sliding));
		joint.turn[2] += (float) (yaw * 0.12 - m.lean.at * 0.5 + shake(m) * 14);
		joint.turn[0] += (float) (sniff(m) * (24 + 7 * Math.sin(seconds * 17)) * bows - (m.act == PetMind.Act.STRETCH ? 16 * bows * hold(m.acting) : 0));
		if (gait == Gait.STRIDE || gait == Gait.PERCH) joint.place[2] += (float) (bob(m) * 0.7 * m.moving);
		// chin on the floor, a mammoth's tusks are there already
		if (gait == Gait.TROT) joint.place[1] -= (float) (Math.min(1.4, legs * 0.5) * smooth(m.lying));
	}

	private void leg(int part, Shape.Joint joint, PetMotion m) {
		double at = phase(part, m);
		double duty = duty(m);
		double walks = m.moving * (1 - m.sliding) * (1 - m.flying) * (1 - m.inAir);
		double swing = gait.swing * (0.75 + 0.35 * m.running);
		joint.turn[0] -= (float) (swings(at, duty) * swing * walks);
		joint.place[1] += (float) (lifts(at, duty) * legs * 0.32 * walks);
		// in a jump it reaches forward with its front legs and back with the others
		boolean two = gait == Gait.MARCH || gait == Gait.STRIDE || gait == Gait.WADDLE;
		joint.turn[0] += (float) (m.inAir * (two ? side[part] * 24 : front[part] ? -34 : 38));
		if (gait.flies()) joint.turn[0] += (float) (38 * m.flying - 24 * (1 - m.flying));
		if (gait == Gait.WADDLE) joint.turn[0] += (float) (30 * m.sliding);
		if (gait == Gait.MARCH) {
			joint.turn[0] -= (float) (84 * smooth(m.sitting));
			joint.place[1] -= (float) ((joint.place[1] - 1.3) * smooth(m.sitting));
			return;
		}
		if (!gait.sits || paddles[part]) return;
		joint.turn[0] += (float) ((front[part] ? sits : sits - 84) * smooth(m.sitting));
		joint.turn[0] -= (float) (80 * smooth(m.lying));
		if (m.act == PetMind.Act.STRETCH) joint.turn[0] -= (float) ((front[part] ? 46 : 14) * bows * hold(m.acting));
	}

	private void arm(int part, Shape.Joint joint, PetMotion m, double seconds) {
		if (gait == Gait.HOP) {
			double hop = Math.sin(Math.PI * PetMotion.hop(m.step)) * m.moving;
			joint.turn[2] += (float) (side[part] * (hop * 34 + m.inAir * 40 + (m.act == PetMind.Act.JOY ? 40 : 0) + 3 * Math.sin(seconds * 1.6)));
			return;
		}
		double wave = Math.sin(ROUND * m.step) * side[part];
		joint.turn[0] += (float) (wave * (gait == Gait.STRIDE ? 10 : 30 + 22 * m.running) * m.moving);
		joint.turn[0] -= (float) (m.inAir * 70);
		joint.turn[2] += (float) (side[part] * (m.inAir * 30 + 2 * Math.sin(seconds * 1.4)));
	}

	private void wing(int part, Shape.Joint joint, PetMotion m, double seconds) {
		if (gait == Gait.WADDLE) {
			double flaps = m.act == PetMind.Act.SHAKE || m.act == PetMind.Act.JOY ? 30 + 24 * Math.sin(seconds * 26) : 0;
			joint.turn[2] += (float) (side[part] * (12 * m.moving * (1 - m.sliding) + 34 * m.sliding + 55 * m.inAir + flaps));
			joint.turn[0] += (float) (24 * m.sliding);
			return;
		}
		double open = m.act == PetMind.Act.SHAKE && m.folded > 0.5 ? 0.3 + 0.2 * Math.sin(seconds * 40) : 0;
		double fold = smooth(m.folded) * (1 - open);
		double beat = Math.sin(ROUND * beat(m)) * (gait == Gait.PERCH ? 46 : 34) * m.power + 6;
		joint.turn[2] += (float) (side[part] * (beat * m.flying + 80 * fold));
		joint.turn[1] += (float) (side[part] * (80 * fold + 12 * (1 - m.power) * m.flying));
	}

	private void tail(int part, Shape.Joint joint, PetMotion m, double seconds) {
		int at = link[part];
		// now and then, not all the time
		double mood = 0.35 + 0.65 * Math.max(0, Math.sin(seconds * 0.45)) * Math.max(0, Math.sin(seconds * 0.45 + 1));
		double sways = Math.sin(seconds * 2.6 - at * 0.8) * 13 * mood * (1 - 0.7 * m.lying) + Math.sin(ROUND * m.step - at * 0.8) * 8 * m.moving;
		// a tail that stands up sways from side to side round its own foot
		boolean up = Math.abs(shape.parts.get(at == 0 ? part : part - at).turn()[0]) > 30;
		joint.turn[up ? 2 : 1] += (float) (sways + m.tail.at * (0.5 + 0.25 * at));
		joint.turn[0] += (float) (m.tailUp.at * (0.4 + 0.2 * at));
		if (at > 0) return;
		joint.turn[0] += (float) (sits * m.sitting);
		if (up) joint.turn[0] -= (float) (24 * m.running + 44 * smooth(m.sitting) + 50 * smooth(m.lying));
	}

	private void trunk(int part, Shape.Joint joint, PetMotion m, double seconds) {
		int at = link[part];
		joint.turn[0] += (float) (Math.sin(seconds * 1.7 - at * 0.7) * 6 - m.pitch.at * 0.4 - 14 * m.running);
		// its tip stays off the floor when the head goes down
		if (at < 2) joint.turn[0] -= (float) (14 + 8 * Math.max(m.lying, m.sitting) + Math.max(0, m.lookPitch.at) * 0.5);
		joint.turn[1] += (float) (Math.sin(seconds * 1.1 - at * 0.6) * 5 - m.tail.at * 0.5);
		// up in the air
		if (m.act == PetMind.Act.JOY || m.act == PetMind.Act.STRETCH) joint.turn[0] -= (float) (30 * hold(m.acting));
	}

	// canaries beat fast, a big wing takes its time
	private double beat(PetMotion m) {
		return m.flap * (gait == Gait.PERCH && legs == 0 ? 6 : 2.1);
	}

	private double phase(int part, PetMotion m) {
		boolean left = side[part] < 0;
		double walk = left ? 0 : 0.5;
		double run = walk;
		if (gait == Gait.TROT || gait == Gait.AMBLE || gait == Gait.PERCH) {
			walk = left == front[part] ? 0 : 0.5;
			if (gait == Gait.AMBLE) walk = (left ? 0 : 0.5) + (front[part] ? 0.25 : 0);
			// back legs together, then the front ones
			run = (front[part] ? 0.5 : 0) + (left ? 0 : 0.1);
		} else if (gait == Gait.TRIPOD) {
			walk = front[part] ? left ? 0 : 1 / 3.0 : 2 / 3.0;
			run = walk;
		}
		return m.step + walk + (run - walk) * m.running;
	}

	private static double duty(PetMotion m) {
		return 0.6 - 0.2 * m.running;
	}

	// 1 is all the way forward. on the floor a foot goes back at one speed, else it would slide
	private static double swings(double phase, double duty) {
		double part = phase - Math.floor(phase);
		return part < duty ? 1 - 2 * part / duty : -Math.cos(Math.PI * (part - duty) / (1 - duty));
	}

	private static double lifts(double phase, double duty) {
		double part = phase - Math.floor(phase);
		return part < duty ? 0 : Math.sin(Math.PI * (part - duty) / (1 - duty));
	}

	private static double bob(PetMotion m) {
		return Math.sin(ROUND * m.step);
	}

	private static double shake(PetMotion m) {
		return m.act == PetMind.Act.SHAKE ? Math.sin(m.acting * ROUND * 5) * Math.sin(Math.PI * m.acting) : 0;
	}

	private static double sniff(PetMotion m) {
		return m.act == PetMind.Act.SNIFF ? hold(m.acting) : 0;
	}

	// in, a moment there, and out
	private static double hold(double part) {
		return smooth(Math.min(1, Math.min(part, 1 - part) * 4));
	}

	private static double smooth(double part) {
		double in = Math.clamp(part, 0, 1);
		return in * in * (3 - 2 * in);
	}

	private static float radians(double degrees) {
		return (float) Math.toRadians(degrees);
	}

	// half of how wide its shadow is, in blocks
	float shadow() {
		Vector3f[] bounds = shape.bounds(shape.pose(0));
		return Math.min(bounds[1].x - bounds[0].x, bounds[1].z - bounds[0].z) / 2 * shape.scale / 16;
	}
}
