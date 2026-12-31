package dev.skysurveyor.skills;

// one line in powder.jsonl, new fields go last. shaft and session work like in xp.jsonl
// inChat = the Glacite Powder in it that the journal has from chat, tree = see PowderTrees
public record PowderGain(long at, long session, long shaft, Powder gained, long inChat, Powder tree) {
	public static final String FILE = "powder.jsonl";

	public boolean complete() {
		return at > 0 && gained != null && tree != null;
	}

	Powder extra() {
		return gained.minus(new Powder(0, 0, inChat));
	}
}
