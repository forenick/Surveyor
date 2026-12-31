package dev.skysurveyor.money;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;

import com.google.gson.Gson;

// one RNG meter per profile. the last one is in the old fields, so an older version still reads it
final class MeterBook {
	// Hypixel names the profile up to about 10 s after a world change, and not after every one
	static final long UNSURE_MS = 15_000;
	private static final Gson GSON = new Gson();

	private record Saved(String item, double need, Map<String, Double> xp, double boost, Double stored, Boolean selected, String profile,
			Map<String, RngMeter> others) {
	}

	private RngMeter meter = RngMeter.NONE;
	private String profile;
	private Map<String, RngMeter> others = new TreeMap<>();
	private boolean loaded;
	private String named;
	// the meter from before a world change: what's read after it can be another profile's
	private RngMeter before;
	private final List<UnaryOperator<RngMeter>> since = new ArrayList<>();
	private long unsureUntil;

	static MeterBook fromJson(String text) {
		MeterBook book = new MeterBook();
		Saved saved = GSON.fromJson(text, Saved.class);
		if (saved == null) return book;
		book.meter = new RngMeter(saved.item(), saved.need(), saved.xp(), saved.boost(), saved.stored(), saved.selected());
		book.profile = saved.profile();
		if (saved.others() != null) book.others.putAll(saved.others());
		return book;
	}

	synchronized String toJson() {
		return GSON.toJson(new Saved(meter.item(), meter.need(), meter.xp(), meter.boost(), meter.stored(), meter.selected(), profile,
				others.isEmpty() ? null : others));
	}

	// a profile named before the file was read counts from here
	synchronized void load(MeterBook read) {
		meter = read.meter;
		profile = read.profile;
		others = read.others;
		loaded = true;
		if (named != null) profile(named, 0);
	}

	synchronized RngMeter meter() {
		return meter;
	}

	// true = the meter is another one now
	synchronized boolean change(UnaryOperator<RngMeter> change, long now) {
		RngMeter was = meter;
		meter = change.apply(meter);
		if (unsure(now)) since.add(change);
		return !meter.equals(was);
	}

	// nothing is saved in this time, it could end up under the wrong profile
	synchronized boolean unsure(long now) {
		return before != null && now < unsureUntil;
	}

	synchronized void onWorldChange(long now) {
		if (!loaded) return;
		if (!unsure(now)) {
			before = meter;
			since.clear();
		}
		unsureUntil = now + UNSURE_MS;
	}

	// true = there's something new to save. a meter saved without a profile goes to the first one named
	synchronized boolean profile(String id, long now) {
		named = id;
		if (!loaded) return false;
		boolean unsure = unsure(now);
		RngMeter own = unsure ? before : meter;
		List<UnaryOperator<RngMeter>> changes = unsure ? List.copyOf(since) : List.of();
		before = null;
		since.clear();
		if (id.equals(profile)) return false;
		if (profile != null) {
			others.put(profile, own);
			RngMeter mine = others.remove(id);
			meter = mine == null ? RngMeter.NONE : mine;
			for (UnaryOperator<RngMeter> change : changes) meter = change.apply(meter);
		}
		profile = id;
		return true;
	}
}
