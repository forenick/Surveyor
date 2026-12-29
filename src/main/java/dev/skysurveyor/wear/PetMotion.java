package dev.skysurveyor.wear;

// how a pet carries itself: its place in a step, how it leans, its head and tail
final class PetMotion {
	private static final double GIVES = 0.36;
	private static final double SLIDES_FROM = 5.2;
	private static final double SLIDES_UNTIL = 3;

	private final Gait gait;
	// blocks one step takes at a full swing, 0 when it has no legs to swing
	private final double stride;
	private final boolean slides;

	// steps so far, only the part after the dot counts
	double step;
	double moving;
	double running;
	double inAir;
	double sitting;
	double lying;
	double sliding;
	double flying;
	double folded;
	double flap;
	double power = 1;
	final Spring squash = new Spring(3.2, 0.7);
	final Spring lean = new Spring(2.6, 0.3);
	final Spring pitch = new Spring(2.4, 0.3);
	final Spring lookYaw = new Spring(2.2, 0);
	final Spring lookPitch = new Spring(2.2, 0);
	final Spring tail = new Spring(1.5, 0.6);
	final Spring tailUp = new Spring(1.8, 0.6);
	PetMind.Act act = PetMind.Act.NONE;
	double acting;
	private boolean slid;

	PetMotion(Gait gait, double stride, boolean slides) {
		this.gait = gait;
		this.stride = stride;
		this.slides = slides;
	}

	void move(double passed, PetBody body, PetMind mind) {
		act = mind.act();
		acting = mind.acting();
		step(passed, body);
		posture(passed, body, mind.posture());
		wings(passed, body);
		weight(passed, body);
		lookYaw.pull(Math.clamp(mind.lookYaw, -68, 68), passed);
		lookPitch.pull(mind.lookPitch, passed);
		tail.pull(Math.clamp(-body.turning * 0.12, -38, 38), passed);
		tailUp.pull(Math.clamp(-body.rise * 5, -40, 40), passed);
	}

	private void step(double passed, PetBody body) {
		// turning on the spot takes little steps too
		double pace = body.flying ? 0 : body.speed + Math.abs(body.turning) * 0.0022;
		// a hop it started is finished first
		if (gait.hops() && hop(step) > 0) pace = Math.max(pace, gait.strolls);
		moving = ease(moving, pace > 0.12 ? 1 : 0, 10, passed);
		running = ease(running, body.speed > gait.runs * (running > 0.5 ? 0.75 : 1) ? 1 : 0, 7, passed);
		if (body.onFloor || gait.hops()) step += Math.min(pace / stride(pace), gait.cadence * (0.75 + 0.25 * running)) * passed;
	}

	private void posture(double passed, PetBody body, PetMind.Posture posture) {
		boolean still = moving < 0.3 && !body.flying;
		sitting = ease(sitting, still && posture == PetMind.Posture.SIT ? 1 : 0, 6, passed);
		lying = ease(lying, still && posture == PetMind.Posture.LIE ? 1 : 0, 3.5, passed);
		slid = slides && body.speed > (slid ? SLIDES_UNTIL : SLIDES_FROM);
		sliding = ease(sliding, slid ? 1 : 0, 8, passed);
	}

	// it gives when it lands, leans into a turn and points its nose where the jump goes
	private void weight(double passed, PetBody body) {
		boolean jumps = !body.flying && !body.onFloor;
		inAir = ease(inAir, jumps ? 1 : 0, 15, passed);
		if (body.landed > 1) squash.kick(-Math.min(14, body.landed) * GIVES);
		squash.pull(jumps && body.rise > 3 ? 0.1 : 0, passed);
		lean.pull(Math.clamp(-body.turning * body.speed * (body.flying ? 0.035 : 0.011), -22, 22), passed);
		double nose = body.flying ? body.push * 1.1 + body.speed * 1.5 : -body.push * 0.35 - body.rise * 4.5;
		pitch.pull(Math.clamp(nose, -30, 30), passed);
	}

	private double stride(double pace) {
		if (stride == 0) return 0.35 + pace * 0.16;
		return Math.max(0.05, stride * (0.5 + 0.5 * Math.min(1, pace / gait.strolls)) * (1 + 0.4 * running));
	}

	// beats hard to climb or speed up, sails when it goes well
	private void wings(double passed, PetBody body) {
		if (!gait.flies()) return;
		flying = ease(flying, body.flying ? 1 : 0, 7, passed);
		folded = ease(folded, body.flying ? 0 : 1, 6, passed);
		double works = body.speed < 1.5 ? 0.75 : 0.45 + 0.4 * Math.sin(flap * 0.7) + body.push * 0.06;
		power = ease(power, Math.clamp(works + body.rise * 0.25, 0.12, 1), 5, passed);
		flap += passed * (0.8 + 0.5 * power);
	}

	// legs go straight up and down and the pet stays put for a moment, then the jump carries it: 0 to 1 over one hop
	static double hop(double step) {
		double part = step - Math.floor(step);
		return part < 0.3 ? 0 : (part - 0.3) / 0.7;
	}

	private static double ease(double from, double to, double perSecond, double passed) {
		return from + (to - from) * (1 - Math.exp(-passed * perSecond));
	}
}
