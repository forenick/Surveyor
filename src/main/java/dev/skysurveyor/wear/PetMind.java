package dev.skysurveyor.wear;

import java.util.Random;

// what a pet wants. it comes along when you leave, and has a life of its own where you stop
final class PetMind {
	enum Posture {
		STAND, SIT, LIE
	}

	enum Act {
		NONE(1), SNIFF(1.8), SHAKE(0.9), STRETCH(2), JOY(0.4);

		final double seconds;

		Act(double seconds) {
			this.seconds = seconds;
		}
	}

	private static final double BESIDE = 0.95;
	private static final double TOO_NEAR = 0.6;
	private static final double TOO_FAR = 2.8;
	// how high a place may be above or below you
	private static final double LEVEL = 1.3;
	private static final double DROP = 3;
	static final double HOVERS = 1.15;
	private static final double EYES = 1.55;
	// seconds
	private static final double BORED = 4;
	private static final double SLEEPY = 18;
	private static final double GIVES_UP = 0.8;

	private final Gait gait;
	private final Floor floor;
	private final Random random;

	private boolean stays;
	private boolean follows;
	private boolean lands;
	private double reacts = 0.15;
	// 1 is on your right
	private int side = 1;
	private double spotX;
	private double spotZ;
	private double pace;
	private double badSpot;
	private double time;
	private double next = 3;
	private Posture posture = Posture.STAND;
	private Act act = Act.NONE;
	private double acting;
	private double gazeFor;
	private boolean atOwner;
	private double gazeYaw;
	private double gazePitch;
	double lookYaw;
	double lookPitch;

	PetMind(Gait gait, Floor floor, Random random) {
		this.gait = gait;
		this.floor = floor;
		this.random = random;
		time = random.nextDouble() * 100;
	}

	Posture posture() {
		return posture;
	}

	Act act() {
		return act;
	}

	// 0 to 1
	double acting() {
		return acting / act.seconds;
	}

	void stay(double atX, double atZ) {
		stays = true;
		spotX = atX;
		spotZ = atZ;
	}

	// where it comes out of nothing: next to you, or null when there's no room to stand
	double[] arrive(Owner owner) {
		follows = false;
		posture = Posture.STAND;
		act = Act.NONE;
		badSpot = 0;
		if (!pick(owner, owner.y)) return null;
		return new double[] {spotX, gait.flies() ? owner.floor + HOVERS : floor.under(spotX, owner.y + LEVEL, spotZ), spotZ};
	}

	PetBody.Goal plan(double passed, Owner owner, PetBody body) {
		time += passed;
		double away = owner.away(body.x, body.z);
		if (follows ? owner.speed() < 0.5 : owner.walking > reacts || away > TOO_FAR + 0.6) {
			follows = !follows;
			if (follows) wake();
			else stop(owner, body);
		}
		// never into a deep hole
		lands = gait == Gait.PERCH && !follows && owner.still > 2.5 && body.y - floor.under(body.x, body.y, body.z) < 3;
		gaze(passed, owner, body);
		if (act != Act.NONE && (acting += passed) >= act.seconds) act = Act.NONE;
		if (follows) return heel(owner, body);
		rest(passed, owner, body, away);
		double drop = Math.max(DROP, body.y - owner.floor + 2);
		return new PetBody.Goal(spotX, height(owner, body), spotZ, 0, 0, posture == Posture.STAND && !busy() ? pace : 0, drop, facing(owner, body));
	}

	private boolean busy() {
		return act == Act.SNIFF || act == Act.STRETCH || act == Act.SHAKE;
	}

	private void wake() {
		posture = Posture.STAND;
		act = Act.NONE;
		next = 2 + random.nextDouble() * 3;
		reacts = 0.1 + random.nextDouble() * 0.25;
	}

	// it goes on for a bit and stops there, unless that's in the way
	private void stop(Owner owner, PetBody body) {
		double on = body.speed * 0.15;
		spotX = body.x - Math.sin(Math.toRadians(body.yaw)) * on;
		spotZ = body.z + Math.cos(Math.toRadians(body.yaw)) * on;
		pace = Math.max(3, body.speed);
		badSpot = 0;
		if (inTheWay(owner, spotX, spotZ) || !fits(owner, spotX, spotZ, owner.floor)) pick(owner, owner.floor);
	}

	private PetBody.Goal heel(Owner owner, PetBody body) {
		double speed = Math.max(0.01, owner.speed());
		double onX = owner.speed() > 0.5 ? owner.speedX / speed : -Math.sin(Math.toRadians(owner.look));
		double onZ = owner.speed() > 0.5 ? owner.speedZ / speed : Math.cos(Math.toRadians(owner.look));
		double right = (body.z - owner.z) * onX - (body.x - owner.x) * onZ;
		if (Math.abs(right) > 0.4) side = right > 0 ? 1 : -1;
		double out = BESIDE + 0.25 * Math.sin(time * 0.9) + Math.min(0.5, speed * 0.03);
		double back = 0.35 + 0.35 * Math.sin(time * 0.57 + 2) + Math.min(0.6, speed * 0.04);
		double toX = owner.x;
		double toZ = owner.z;
		// a narrow tunnel has only room behind you
		for (int way : new int[] {side, -side, 0}) {
			double beside = way * out;
			double behind = way == 0 ? 1.1 : back;
			toX = owner.x - onZ * beside - onX * behind;
			toZ = owner.z + onX * beside - onZ * behind;
			if (fits(owner, toX, toZ, owner.floor)) break;
		}
		return new PetBody.Goal(toX, height(owner, body), toZ, owner.speedX, owner.speedZ, Math.max(6.5, owner.speed() * 1.35 + 3),
				Math.max(DROP, body.y - owner.floor + 2), Double.NaN);
	}

	private double height(Owner owner, PetBody body) {
		if (!gait.flies()) return 0;
		if (lands) return floor.under(body.x, body.y, body.z);
		// a jump is over before it matters, a long way up isn't
		double base = owner.inAir < 0.9 && Math.abs(owner.y - owner.floor) < 1.5 ? owner.floor : owner.y;
		return base + HOVERS + 0.1 * Math.sin(time * 1.3) + 0.06 * Math.sin(time * 2.9);
	}

	boolean lands() {
		return lands;
	}

	private void rest(double passed, Owner owner, PetBody body, double away) {
		boolean near = away < TOO_NEAR;
		boolean bad = near || away > TOO_FAR || inTheWay(owner, body.x, body.z);
		badSpot = bad ? badSpot + passed : 0;
		// not at once: you look around all the time
		if (badSpot > (near ? 0.15 : 1.2)) {
			posture = Posture.STAND;
			act = Act.NONE;
			badSpot = 0;
			pace = away > 2 ? 3.5 : Math.max(2, gait.strolls);
			if (inTheWay(owner, spotX, spotZ) || owner.away(spotX, spotZ) < TOO_NEAR + 0.1 || owner.away(spotX, spotZ) > TOO_FAR) pick(owner, owner.floor);
		}
		if (body.stuck > GIVES_UP) {
			spotX = body.x;
			spotZ = body.z;
		}
		// a rock just lies there
		if (gait == Gait.ROCK) return;
		next -= passed;
		if (next < 0) choose(owner, body);
	}

	private void choose(Owner owner, PetBody body) {
		next = 2 + random.nextDouble() * 3.5;
		if (posture != Posture.STAND) {
			boolean sleeps = posture == Posture.SIT && owner.still > SLEEPY && random.nextDouble() < 0.6;
			posture = sleeps ? Posture.LIE : Posture.STAND;
			if (sleeps) next = 20 + random.nextDouble() * 30;
			else act = gait == Gait.TROT ? Act.STRETCH : Act.NONE;
			acting = 0;
			return;
		}
		double luck = random.nextDouble();
		if (luck < 0.3 && !stays) {
			explore(owner);
		} else if (luck < 0.68 && gait.sits && owner.still > BORED) {
			posture = Posture.SIT;
			next = 7 + random.nextDouble() * 9;
		} else {
			double which = random.nextDouble();
			act = body.flying || which < 0.4 ? Act.SHAKE : which < 0.8 ? Act.SNIFF : Act.JOY;
			acting = 0;
		}
	}

	// a look around the corner, never in front of you
	private void explore(Owner owner) {
		for (int i = 0; i < 6; i++) {
			double angle = Math.toRadians(owner.look + side * (70 + random.nextDouble() * 70));
			double far = 0.95 + random.nextDouble() * 1.4;
			double toX = owner.x - Math.sin(angle) * far;
			double toZ = owner.z + Math.cos(angle) * far;
			if (inTheWay(owner, toX, toZ) || !fits(owner, toX, toZ, owner.floor)) continue;
			spotX = toX;
			spotZ = toZ;
			pace = gait.strolls;
			return;
		}
	}

	// the best free place around you, the side it's on first
	private boolean pick(Owner owner, double level) {
		double lookX = -Math.sin(Math.toRadians(owner.look));
		double lookZ = Math.cos(Math.toRadians(owner.look));
		double[][] places = {{side, 0.25}, {-side, 0.25}, {side * 0.75, 0.9}, {-side * 0.75, 0.9}, {side * 0.4, 1.1}};
		for (double[] place : places) {
			double toX = owner.x - lookZ * place[0] * BESIDE - lookX * place[1];
			double toZ = owner.z + lookX * place[0] * BESIDE - lookZ * place[1];
			if (!fits(owner, toX, toZ, level)) continue;
			spotX = toX;
			spotZ = toZ;
			if (Math.abs(place[0]) > 0.5) side = place[0] > 0 ? 1 : -1;
			return true;
		}
		return false;
	}

	// room to stand there, and no wall in between
	private boolean fits(Owner owner, double toX, double toZ, double level) {
		for (double part : new double[] {0.5, 1}) {
			double top = floor.under(owner.x + (toX - owner.x) * part, level + LEVEL, owner.z + (toZ - owner.z) * part);
			if (!(Math.abs(top - level) <= LEVEL)) return false;
		}
		return true;
	}

	// in front of you, or between you and the camera behind you
	static boolean inTheWay(Owner owner, double atX, double atZ) {
		double lookX = -Math.sin(Math.toRadians(owner.look));
		double lookZ = Math.cos(Math.toRadians(owner.look));
		double ahead = (atX - owner.x) * lookX + (atZ - owner.z) * lookZ;
		double right = Math.abs((atZ - owner.z) * lookX - (atX - owner.x) * lookZ);
		return ahead > 0.3 && right < ahead + 0.3 || ahead <= 0 && right < 0.3;
	}

	// eyes jump to something and stay there a while, they don't swing
	private void gaze(double passed, Owner owner, PetBody body) {
		gazeFor -= passed;
		if (gazeFor < 0) {
			double luck = random.nextDouble();
			atOwner = follows ? !atOwner && luck < 0.5 : luck < 0.4;
			gazeFor = follows ? atOwner ? 0.7 : 1.5 + luck * 3 : 0.8 + random.nextDouble() * 2.6;
			gazeYaw = follows ? 0 : (random.nextDouble() - 0.5) * 120;
			gazePitch = follows ? 0 : -14 + random.nextDouble() * 34;
		}
		if (atOwner) {
			double far = Math.max(0.5, owner.away(body.x, body.z));
			lookYaw = PetBody.wrap(PetBody.yaw(owner.x - body.x, owner.z - body.z) - body.yaw);
			lookPitch = Math.max(follows ? -12 : -26, -Math.toDegrees(Math.atan2(owner.y + EYES - body.y - 0.4, far)));
		} else {
			lookYaw = gazeYaw;
			lookPitch = gazePitch;
		}
		if (posture == Posture.LIE) {
			lookYaw *= 0.3;
			lookPitch = 12;
		}
	}

	// too far round for its neck: the whole pet turns
	private double facing(Owner owner, PetBody body) {
		if (posture != Posture.STAND || gait == Gait.ROCK) return Double.NaN;
		if (body.flying) return owner.look;
		return Math.abs(lookYaw) > 65 ? body.yaw + lookYaw : Double.NaN;
	}
}
