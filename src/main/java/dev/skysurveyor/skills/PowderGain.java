package dev.skysurveyor.skills;

// one line in powder.jsonl, new fields go last. shaft and session work like in xp.jsonl
// inChat = its Glacite Powder the journal has from chat, owed = chat powder the tab list still has to show
public record PowderGain(long at, long session, long shaft, Powder gained, long inChat, long owed, Powder tree) {
	public static final String FILE = "powder.jsonl";

	public boolean complete() {
		return at > 0 && owed >= 0 && tree != null && gained != null && gained.isGain(Long.MAX_VALUE) && inChat >= 0 && inChat <= gained.glacite();
	}

	Powder extra() {
		return gained.minus(new Powder(0, 0, inChat));
	}
}
