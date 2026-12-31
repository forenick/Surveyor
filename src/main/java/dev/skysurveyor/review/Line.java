package dev.skysurveyor.review;

public enum Line {
	TYPES(Kind.LUCK),
	CORPSES(Kind.LUCK),
	LOOT(Kind.LUCK),
	RARE_DROPS(Kind.LUCK),
	DROPS(Kind.LUCK),
	PRISTINE(Kind.LUCK),
	CHOICE(Kind.PLAY),
	TIME(Kind.PLAY),
	SETUP(Kind.PLAY),
	EFFICIENCY(Kind.PLAY),
	BOOST(Kind.PLAY),
	CAMPFIRES(Kind.PLAY),
	KEYS(Kind.PLAY),
	SKIP_TIME(Kind.PLAY),
	EARLY(Kind.PLAY),
	FULL_SACK(Kind.PLAY),
	BREAKS(Kind.PLAY),
	SPENT(Kind.PLAY),
	SPAWN_GEM(Kind.PLAY),
	SPAWN_TIME(Kind.UNEXPLAINED),
	SOLD(Kind.UNEXPLAINED),
	TUNNEL(Kind.UNEXPLAINED),
	GEMS_PER_BLOCK(Kind.UNEXPLAINED),
	PET(Kind.UNEXPLAINED),
	SPEED(Kind.UNEXPLAINED),
	CLOSE_CALLS(Kind.UNEXPLAINED),
	NOT_MEASURED(Kind.UNEXPLAINED);

	public enum Kind {
		LUCK,
		PLAY,
		UNEXPLAINED
	}

	private final Kind kind;

	Line(Kind kind) {
		this.kind = kind;
	}

	public Kind kind() {
		return kind;
	}
}
