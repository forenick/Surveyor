package dev.skysurveyor.journal;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;

import dev.skysurveyor.data.Ladder;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.TextPatterns;

// gems mined, from the sacks. tail = mined after the last Sacks message, estimated from pristine messages
public record GemYield(String gem, long rough, long flawed, long fine, long tailRough, long tailFlawed) {
	private static final int ROUGH = 0;
	private static final int FLAWED = 1;
	private static final int FINE = 2;
	private static final int FLAWLESS = 3;
	public static final int RECIPE = (int) Ladder.gem().per(FINE, FLAWLESS);

	public double fineEquivalent() {
		return toFine(rough + tailRough, flawed + tailFlawed, fine);
	}

	public double flawedShare() {
		double r = rough + tailRough;
		double f = flawed + tailFlawed + fine * (double) RECIPE;
		return r + f <= 0 ? 0 : f / (r + f);
	}

	public Double compactedShare(Map<String, Long> added, Map<String, Long> removed, Map<String, Long> compacted) {
		if (added == null || removed == null) return null;
		Ladder ladder = Ladder.gem();
		long made = flawedMade(removed, compacted);
		if (made <= 0) return null;
		double r = added.getOrDefault(ladder.name(ROUGH, gem), 0L) + tailRough;
		double f = Math.max(0, added.getOrDefault(ladder.name(FLAWED, gem), 0L) - made) + tailFlawed;
		return r + f <= 0 ? null : f / (r + f);
	}

	// compacted flawed isn't pristine. older shafts only know what left the sacks: under 80 rough was sold or used
	private long flawedMade(Map<String, Long> removed, Map<String, Long> compacted) {
		return (compacted != null ? compacted : removed).getOrDefault(Ladder.gem().name(ROUGH, gem), 0L) / Math.round(Ladder.gem().per(ROUGH, FLAWED));
	}

	Double flawedKept(Map<String, Long> pristine, Map<String, Long> added, Map<String, Long> removed, Map<String, Long> compacted) {
		if (pristine == null || added == null || removed == null) return null;
		Ladder ladder = Ladder.gem();
		long said = pristine.getOrDefault(ladder.name(FLAWED, gem), 0L);
		if (said <= 0) return null;
		return (double) (added.getOrDefault(ladder.name(FLAWED, gem), 0L) - flawedMade(removed, compacted) + tailFlawed) / said;
	}

	public double reportedFine() {
		return toFine(rough, flawed, fine);
	}

	private static double toFine(long rough, long flawed, long fine) {
		return Ladder.gem().in(new long[] {rough, flawed, fine, 0}, FINE);
	}

	public static double toFine(String quality, long count) {
		return count / countPerFine(quality);
	}

	public static String fineName(String gem) {
		return Ladder.gem().name(FINE, gem);
	}

	public static double countPerFine(String quality) {
		return switch (quality) {
			case "Rough" -> Ladder.gem().per(ROUGH, FINE);
			case "Flawed" -> Ladder.gem().per(FLAWED, FINE);
			default -> 1;
		};
	}

	public static GemYield of(Shaft shaft, TextPatterns patterns) {
		if (shaft.id() == null) return null;
		String type = shaft.id().type();
		Function<String, String> gemOf = item -> {
			Matcher m = shaftGem(item, type, patterns);
			return m == null ? null : m.group("gem");
		};
		MinedCount mined = MinedCount.of(Ladder.gem(), gemOf, shaft.sacksNet(), shaft.notMinedInSacks());
		MinedCount tail = MinedCount.of(Ladder.gem(), gemOf, shaft.pristineSinceSacks(), Map.of());
		String gem = mined.material() != null ? mined.material() : tail.material();
		if (gem == null) return null;

		// compacting turns rough into flawed, so the tail takes its ratio from before that
		MinedCount gross = MinedCount.of(Ladder.gem(), gemOf, shaft.sacksBeforeCompacting(), shaft.notMinedInSacks());
		long tailFlawed = tail.counts()[FLAWED];
		GemYield yield = new GemYield(gem, mined.at(ROUGH), mined.at(FLAWED), mined.at(FINE),
				tailRough(tailFlawed, gross.at(ROUGH), gross.at(FLAWED)), tailFlawed);
		return yield.rough + yield.flawed + yield.fine + yield.tailRough + yield.tailFlawed > 0 ? yield : null;
	}

	static long tailRough(long tailFlawed, long rough, long flawed) {
		return flawed > 0 ? Math.round(tailFlawed * (double) rough / flawed) : 0;
	}

	public static Map<String, Double> fineByGem(Map<String, Long> items, TextPatterns patterns) {
		Map<String, Double> gems = new LinkedHashMap<>();
		items.forEach((item, count) -> {
			Matcher m = patterns.match("gem.item", item);
			if (m != null) gems.merge(m.group("gem"), toFine(m.group("quality"), count), Double::sum);
		});
		return gems;
	}

	public static boolean isShaftGem(String item, String type, TextPatterns patterns) {
		return shaftGem(item, type, patterns) != null;
	}

	// Locale.ROOT, a Turkish PC would turn the i of Citrine into another letter
	private static Matcher shaftGem(String item, String type, TextPatterns patterns) {
		if (type == null) return null;
		Matcher m = patterns.match("gem.item", item);
		return m != null && m.group("gem").toUpperCase(Locale.ROOT).startsWith(type) ? m : null;
	}
}
