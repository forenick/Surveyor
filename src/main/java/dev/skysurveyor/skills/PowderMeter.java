package dev.skysurveyor.skills;

import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.TextPatterns;

// locked: the file loads on the io thread while the tab list comes in
public final class PowderMeter {
	static final long FLUSH_MILLIS = 60_000;

	private final TextPatterns patterns;
	private final Consumer<PowderGain> append;
	private final PowderTrees trees = new PowderTrees();
	private final PowderSums sums = new PowderSums();
	private boolean loaded;
	private boolean warped = true;
	private long readAt;
	private long shaftKey;
	private long shaftSession;
	private Powder shaft = Powder.NONE;
	private long shaftChat;
	private long shaftOwed;
	private long outsideSession;
	private long outsideSince;
	private Powder outside = Powder.NONE;
	private long outsideChat;
	// said in chat but not in the tab list yet when a shaft ended, so the next gains have it
	private long owed;

	public PowderMeter(TextPatterns patterns, Consumer<PowderGain> append) {
		this.patterns = patterns;
		this.append = append;
	}

	// null = no widget, or an area where it doesn't show all three
	static Powder parse(TextPatterns patterns, List<String> tab) {
		Long mithril = null;
		Long gemstone = null;
		Long glacite = null;
		boolean inWidget = false;
		for (String line : tab) {
			String text = TextPatterns.clean(line);
			if (!inWidget) {
				inWidget = patterns.matches("tab.powder_header", text);
				continue;
			}
			Matcher m = patterns.match("tab.powder", text);
			if (m == null) break;
			long left = TextPatterns.number(m.group("left"));
			switch (m.group("kind")) {
				case "Mithril" -> mithril = left;
				case "Gemstone" -> gemstone = left;
				default -> glacite = left;
			}
		}
		return mithril == null || gemstone == null || glacite == null ? null : new Powder(mithril, gemstone, glacite);
	}

	public synchronized void loaded(List<PowderGain> read) {
		trees.loaded(read);
		read.forEach(sums::add);
		if (!read.isEmpty()) owed = read.getLast().owed();
		loaded = true;
	}

	// inChat = the Glacite Powder chat said so far in this shaft
	public synchronized void onTab(List<String> tab, long now, Long session, Long shaftEntered, long inChat) {
		Powder left = parse(patterns, tab);
		if (left == null || !loaded) return;
		Powder gain = trees.gain(left);
		if (gain == null) {
			gain = Powder.NONE;
			owed = 0;
		}
		long said = Math.min(owed, gain.glacite());
		owed -= said;
		// the first reading after a warp has what came in before it, maybe from before the session too
		if (shaftEntered == null || warped) addOutside(gain, said, now, session == null || readAt < session ? 0 : session);
		if (shaftEntered != null) {
			if (shaftKey != shaftEntered) unsavedShaft(now);
			shaftKey = shaftEntered;
			shaftSession = session == null ? 0 : session;
			shaftChat = inChat;
			if (!warped) {
				shaft = shaft.plus(gain);
				shaftOwed += said;
			}
		}
		warped = false;
		readAt = now;
	}

	private void addOutside(Powder gain, long said, long now, long session) {
		if (gain.equals(Powder.NONE)) return;
		if (outsideSession != session) flushOutside(now);
		if (outside.equals(Powder.NONE)) outsideSince = now;
		outsideChat += said;
		outsideSession = session;
		outside = outside.plus(gain);
	}

	public synchronized void onShaftSaved(long enteredAt, long inChat, long now) {
		if (enteredAt != shaftKey) unsavedShaft(now);
		shaftChat = inChat;
		saveShaft(now, enteredAt);
	}

	public synchronized void onWorldChange(long now) {
		unsavedShaft(now);
		flushOutside(now);
		warped = true;
	}

	public synchronized void onTick(long now) {
		if (now - outsideSince >= FLUSH_MILLIS) flushOutside(now);
	}

	// the journal never saved this shaft, so nothing of it is in there from chat either
	private void unsavedShaft(long now) {
		if (shaftKey == 0) return;
		shaftChat = 0;
		saveShaft(now, 0);
	}

	private void saveShaft(long now, long enteredAt) {
		long said = shaftSaid();
		owed += shaftChat + shaftOwed - said;
		if (owed > 0 || !shaft.equals(Powder.NONE)) save(new PowderGain(now, shaftSession, enteredAt, shaft, said, owed, trees.inUse()));
		shaft = Powder.NONE;
		shaftKey = 0;
		shaftChat = 0;
		shaftOwed = 0;
	}

	private long shaftSaid() {
		return Math.min(shaftChat + shaftOwed, shaft.glacite());
	}

	private void flushOutside(long now) {
		if (outside.equals(Powder.NONE)) return;
		save(new PowderGain(now, outsideSession, 0, outside, outsideChat, owed, trees.inUse()));
		outside = Powder.NONE;
		outsideChat = 0;
	}

	private void save(PowderGain line) {
		// without a tree the widget was never there
		if (line.tree() == null) return;
		sums.add(line);
		append.accept(line);
	}

	public synchronized Powder session(long id) {
		Powder all = sums.session(id);
		if (outsideSession == id) all = all.plus(outsidePending());
		return shaftSession == id ? all.plus(shaftPending()) : all;
	}

	public synchronized Powder since(long at) {
		return sums.since(at).plus(outsidePending()).plus(shaftPending());
	}

	private Powder outsidePending() {
		return outside.minus(new Powder(0, 0, outsideChat));
	}

	private Powder shaftPending() {
		return shaft.minus(new Powder(0, 0, shaftSaid()));
	}
}
