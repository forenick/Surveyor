package dev.skysurveyor.review;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.review.Line.Kind;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.util.Format;

// amounts are in tenths of a million coins an hour, rounded so the parts add up to the difference
public record ReviewText(long difference, List<Part> parts, List<Reason> reasons) {
	public static final String NOT_ENOUGH_TITLE = "Against your usual";
	// our picks: which 1M line comes first depends on the usual sessions, and more than three is a list nobody reads
	private static final double REASON = 2e6;
	private static final int MOST_REASONS = 3;
	private static final double OWN_ROW = 0.5e6;
	private static final double TENTH = 1e5;

	private record Name(String gain, String loss, String chat) {
		Name(String both, String chat) {
			this(both, both, chat);
		}
	}

	public record Row(String name, long amount) {
	}

	public record Reason(Line line, long amount) {
		public String name() {
			return ReviewText.name(line, amount);
		}

		public String chatName() {
			return NAMES.get(line).chat();
		}
	}

	// rows is every line of it that is big enough, and what is left
	public record Part(Kind kind, long amount, List<Row> rows) {
		public String name() {
			return switch (kind) {
				case LUCK -> "Luck";
				case PLAY -> "Your play";
				case UNEXPLAINED -> "Unexplained";
			};
		}
	}

	private static final Map<Line, Name> NAMES = names();

	private static Map<Line, Name> names() {
		Map<Line, Name> names = new EnumMap<>(Line.class);
		names.put(Line.TYPES, new Name("Good shaft types", "Poor shaft types", "shaft types"));
		names.put(Line.CORPSES, new Name("More corpses", "Fewer corpses", "corpses"));
		names.put(Line.LOOT, new Name("Corpse loot", "corpse loot"));
		names.put(Line.RARE_DROPS, new Name("Rare drops", "rare drops"));
		names.put(Line.DROPS, new Name("More Glossy drops", "Fewer Glossy drops", "Glossy drops"));
		names.put(Line.PRISTINE, new Name("Pristine", "Pristine"));
		names.put(Line.CHOICE, new Name("Mine or skip", "mine or skip"));
		names.put(Line.TIME, new Name("Longer in shafts", "Shorter in shafts", "time in shafts"));
		names.put(Line.SETUP, new Name("Quicker start in shafts", "Slower start in shafts", "start in shafts"));
		names.put(Line.EFFICIENCY, new Name("Efficiency", "efficiency"));
		names.put(Line.BOOST, new Name("Pickaxe ability", "pickaxe ability"));
		names.put(Line.CAMPFIRES, new Name("Campfires", "campfires"));
		names.put(Line.KEYS, new Name("Keys", "keys"));
		names.put(Line.SKIP_TIME, new Name("Quicker skips", "Slower skips", "skips"));
		names.put(Line.EARLY, new Name("No shaft left early", "Shafts left early", "shafts left early"));
		names.put(Line.FULL_SACK, new Name("No full sack", "Full sack", "full sack"));
		names.put(Line.BREAKS, new Name("Fewer short breaks", "Short breaks", "short breaks"));
		names.put(Line.SPENT, new Name("Consumables", "consumables"));
		names.put(Line.SPAWN_GEM, new Name("Spawn gem", "spawn gem"));
		names.put(Line.SPAWN_TIME, new Name("Faster spawns", "Slower spawns", "spawn time"));
		names.put(Line.SOLD, new Name("Vanguard sales", "Vanguard sales"));
		names.put(Line.TUNNEL, new Name("Tunnel gems", "tunnel gems"));
		names.put(Line.GEMS_PER_BLOCK, new Name("Gems per block", "gems per block"));
		names.put(Line.PET, new Name("Pet", "pet"));
		names.put(Line.SPEED, new Name("Mining speed", "mining speed"));
		names.put(Line.CLOSE_CALLS, new Name("Close calls", "close calls"));
		names.put(Line.NOT_MEASURED, new Name("Not measured", "not measured"));
		return names;
	}

	public static ReviewText of(Reviewed review) {
		List<Map.Entry<Line, Double>> lines = biggestFirst(review);
		long difference = difference(review);
		List<Part> parts = new ArrayList<>();
		amounts(review, difference).forEach((kind, amount) -> parts.add(new Part(kind, amount, rows(lines, kind, amount))));
		// what isn't explained goes last, whatever its size
		parts.sort(Comparator.comparing((Part part) -> part.kind() == Kind.UNEXPLAINED).thenComparing(part -> -Math.abs(part.amount())));
		List<Reason> reasons = lines.stream().filter(line -> Math.abs(line.getValue()) >= REASON).limit(MOST_REASONS)
				.map(line -> new Reason(line.getKey(), tenths(line.getValue()))).toList();
		return new ReviewText(difference, List.copyOf(parts), reasons);
	}

	// every line that is big enough, for who has the room
	public static List<Reason> every(Reviewed review) {
		return biggestFirst(review).stream().filter(line -> Math.abs(line.getValue()) >= OWN_ROW)
				.map(line -> new Reason(line.getKey(), tenths(line.getValue()))).toList();
	}

	private static List<Map.Entry<Line, Double>> biggestFirst(Reviewed review) {
		return review.lines().entrySet().stream()
				.sorted(Comparator.comparingDouble((Map.Entry<Line, Double> line) -> Math.abs(line.getValue())).reversed()).toList();
	}

	// both rates stand above the heading, so it has to be what subtracting them gives
	private static long difference(Reviewed review) {
		String rate = Coins.format(review.perHour());
		String usual = Coins.format(review.usual());
		return rate.endsWith("M") && usual.endsWith("M") ? shownTenths(rate) - shownTenths(usual) : tenths(review.difference());
	}

	private static long shownTenths(String millions) {
		return Math.round(Double.parseDouble(millions.substring(0, millions.length() - 1)) * 10);
	}

	// each rounded on its own. a tenth that is left goes to the one rounded furthest the other way, so a gain never
	// shows as a loss
	private static Map<Kind, Long> amounts(Reviewed review, long difference) {
		Map<Kind, Long> amounts = new EnumMap<>(Kind.class);
		long left = difference;
		for (Kind kind : Kind.values()) {
			long rounded = tenths(review.total(kind));
			amounts.put(kind, rounded);
			left -= rounded;
		}
		for (int way = Long.signum(left); left != 0; left -= way) {
			Kind furthest = Collections.max(amounts.keySet(), Comparator.comparingDouble(kind -> way * (review.total(kind) / TENTH - amounts.get(kind))));
			amounts.merge(furthest, (long) way, Long::sum);
		}
		return amounts;
	}

	private static List<Row> rows(List<Map.Entry<Line, Double>> lines, Kind kind, long amount) {
		List<Row> rows = new ArrayList<>();
		long left = amount;
		for (Map.Entry<Line, Double> line : lines) {
			if (line.getKey().kind() != kind || Math.abs(line.getValue()) < OWN_ROW) continue;
			long own = tenths(line.getValue());
			rows.add(new Row(name(line.getKey(), own), own));
			left -= own;
		}
		if (left != 0) rows.add(new Row("Smaller ones", left));
		return List.copyOf(rows);
	}

	private static long tenths(double coins) {
		return Math.round(Math.abs(coins) / TENTH) * (coins < 0 ? -1 : 1);
	}

	private static String name(Line line, long amount) {
		Name name = NAMES.get(line);
		return amount < 0 ? name.loss() : name.gain();
	}

	public List<Reason> reasons(Kind kind) {
		return reasons.stream().filter(reason -> reason.line().kind() == kind).toList();
	}

	public String heading(boolean brief) {
		String usual = brief ? "usual" : "your usual";
		if (difference == 0) return "§7About " + usual;
		return colour(difference) + millions(difference) + " / h §7" + (difference < 0 ? "under " : "above ") + usual;
	}

	// null when its rate is another one than the player sees: prices or left out shafts changed since
	public static SessionReview beside(Double perHour, SessionReview review) {
		if (!(review instanceof Reviewed reviewed)) return review;
		return perHour != null && Coins.format(perHour).equals(Coins.format(reviewed.perHour())) ? review : null;
	}

	// not by size like the panel, so luck and play always stand at the same spot in the line
	public static List<String> chat(Double perHour, SessionReview review) {
		if (!(beside(perHour, review) instanceof Reviewed reviewed)) return List.of();
		ReviewText text = of(reviewed);
		String split = text.parts.stream().sorted(Comparator.comparing(Part::kind)).map(ReviewText::chat).collect(Collectors.joining("§7, "));
		String usual = "§7Usual §f" + Coins.format(reviewed.usual()) + "§7: " + split;
		if (text.reasons.isEmpty()) return List.of(usual);
		String reasons = text.reasons.stream().map(reason -> reason.chatName() + " " + coloured(reason.amount())).collect(Collectors.joining("§7, "));
		return List.of(usual, "§7" + Character.toUpperCase(reasons.charAt(0)) + reasons.substring(1));
	}

	private static String chat(Part part) {
		return part.kind().name().toLowerCase(Locale.ROOT) + " " + amount(part);
	}

	public static String amount(Part part) {
		return part.kind() == Kind.UNEXPLAINED ? "§f" + amount(part.amount()) : coloured(part.amount());
	}

	public static String amount(long tenths) {
		return (tenths < 0 ? "-" : tenths > 0 ? "+" : "") + millions(tenths);
	}

	public static String coloured(long tenths) {
		return colour(tenths) + amount(tenths);
	}

	private static String colour(long tenths) {
		return tenths < 0 ? "§c" : tenths > 0 ? "§a" : "§7";
	}

	private static String millions(long tenths) {
		return Format.decimal(Math.abs(tenths) / 10.0) + "M";
	}

	public static String usual(Reviewed review, boolean todaysPrices) {
		return "Your last " + (review.usualSessions() == 1 ? "session" : review.usualSessions() + " sessions") + ", "
				+ Format.duration((long) (review.usualSeconds() * 1000)) + " " + during(review.state()) + ", at average luck and "
				+ (todaysPrices ? "today's" : "this session's") + " prices.";
	}

	public static String notEnough(NotEnough missing) {
		String during = during(missing.state());
		if (missing.seconds() < Usual.ENOUGH_SECONDS) {
			return "Needs " + (int) (Usual.ENOUGH_SECONDS / 3600) + "h of sessions " + during + ". You have " + time(missing.seconds()) + ".";
		}
		return "Needs " + Usual.ENOUGH_MINED + " mined shafts " + during + ". You have " + (missing.mined() == 0 ? "none" : missing.mined()) + ".";
	}

	private static String time(double seconds) {
		if (seconds < 60) return "none";
		return seconds < 3600 ? (int) (seconds / 60) + "m" : Format.duration((long) (seconds * 1000));
	}

	private static String during(Fiesta.State state) {
		return switch (state) {
			case FLASK -> "with a Fiesta Flask";
			case COLE -> "in a Mining Fiesta";
			case NONE -> "outside a Mining Fiesta";
		};
	}
}
