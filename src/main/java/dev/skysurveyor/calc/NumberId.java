package dev.skysurveyor.calc;

import java.util.Locale;

import dev.skysurveyor.money.Coins;
import dev.skysurveyor.settings.CalculatorSettings.AverageSpawn;
import dev.skysurveyor.util.Format;

// saved in config, never rename
public enum NumberId {
	SPAWN("spawn", "Average spawn", Segment.PLAY, Kind.SECONDS, Sample.RANGE, Place.PAGE,
			"Average mining time per shaft you spawn, over the same spawns as Coins per spawn"),
	NOT_MINING("not_mining", "Time per skip", Segment.PLAY, Kind.SECONDS, Sample.RANGE, Place.PAGE,
			"What a skipped shaft costs on top of the spawn: going in, looking around and back to your spot"),
	BACK_MINED("back_mined", "Back after mining", Segment.PLAY, Kind.SECONDS, Sample.RANGE, Place.PAGE,
			"Time from leaving a shaft you mined until you mine in the tunnels again"),
	COINS_PER_SPAWN("coins_per_spawn", "Coins per spawn", Segment.PLAY, Kind.COINS, Sample.RANGE, Place.PAGE, "Coins you mine in the tunnels while spawning a shaft"),
	EFFICIENCY("efficiency", "Efficiency", Segment.PLAY, Kind.PERCENT, Sample.MINED, Place.PAGE,
			"Blocks you break against nonstop mining, from your first gem block. The HUD's Efficiency"),
	STEP_CLOSE("step_close", "Step cost, close blocks", Segment.PLAY, Kind.FACTOR, Sample.TYPED_ONLY, Place.PAGE_WHEN_SET,
			"Time from one gem block to the next one close by, against one player's measured time. Lower is faster. Sets the "
					+ "efficiency of layouts you haven't mined enough yet"),
	STEP_MOVES("step_moves", "Step cost, moves", Segment.PLAY, Kind.FACTOR, Sample.TYPED_ONLY, Place.PAGE_WHEN_SET,
			"The same for moves, a step of over 6 blocks. Lower is faster"),
	SETUP("setup", "Setup", Segment.PLAY, Kind.SECONDS, Sample.MINED, Place.PAGE, "Time in a shaft before your first gem block: corpses, mobs, getting ready"),
	BOOST("boost", "Boost time", Segment.PLAY, Kind.PERCENT, Sample.MINED, Place.PAGE, "Share of your mining time in Mining Speed Boost"),
	LAPIS_LOOT("lapis_loot", "Lapis corpse loot", Segment.PLAY, Kind.COINS, Sample.EVERY_SHAFT, Place.PAGE, "What a Lapis corpse's loot sells for, Pristine not counted"),
	OTHER("other", "Other drops a minute", Segment.PLAY, Kind.COINS, Sample.MINED, Place.PAGE,
			"Coins a minute in a shaft from everything but gems: Glossy Gemstones, Suspicious Scrap, Fossil Essence, mob drops, ores"),
	TICKS_4000("ticks_4000", "Ticks on Jasper and BP9 gems", Segment.GEAR, Kind.TICKS, Sample.MINED, Place.PAGE,
			"Ticks a Jasper, Onyx, Peridot, Citrine or Aquamarine block takes you, out of Mining Speed Boost"),
	TICKS_3500("ticks_3500", "Ticks on Topaz", Segment.GEAR, Kind.TICKS, Sample.MINED, Place.PAGE, "Ticks a Topaz block takes you, out of Mining Speed Boost"),
	TICKS_3000("ticks_3000", "Ticks on BP7 gems", Segment.GEAR, Kind.TICKS, Sample.MINED, Place.PAGE,
			"Ticks an Amber, Sapphire, Amethyst, Jade or Opal block takes you, out of Mining Speed Boost"),
	TICKS_2500("ticks_2500", "Ticks on Ruby", Segment.GEAR, Kind.TICKS, Sample.MINED, Place.PAGE, "Ticks a Ruby block takes you, out of Mining Speed Boost"),
	BOOST_TICKS("boost_ticks", "Ticks in boost", Segment.GEAR, Kind.TICKS, Sample.MINED, Place.PAGE, "Ticks a Jasper or BP9 gem block takes you in Mining Speed Boost"),
	SPREAD("spread", "Spread blocks", Segment.GEAR, Kind.PERCENT, Sample.MINED, Place.PAGE,
			"Extra blocks Gemstone Spread breaks for you, as a share of your own. Not the stat: it depends on the veins too"),
	GEMS_PER_BLOCK("gems_per_block", "Gems per block", Segment.GEAR, Kind.ROUGH, Sample.MINED, Place.PAGE,
			"Rough gems a block drops for you, before Pristine. Goes up with Mining Fortune and the Mining Fiesta"),
	FLAWED("flawed", "Pristine", Segment.GEAR, Kind.PERCENT, Sample.MINED, Place.PAGE,
			"Your Pristine in a shaft before any corpse is looted: the share of your gems that drop Flawed. Each looted corpse adds Pristine per corpse"),
	FREEZE("freeze", "Freeze after", Segment.SHAFTS, Kind.SECONDS, Sample.MINED, Place.PAGE, "Time in a shaft until you freeze, no campfire"),
	CAMPFIRE("campfire", "Campfire adds", Segment.SHAFTS, Kind.SECONDS, Sample.MINED, Place.HOVER, "Time one campfire adds, from your freeze time. A 2nd adds less"),
	SPAWN_GEM("spawn_gem", "Shafts of your spawn gem", Segment.SHAFTS, Kind.PERCENT, Sample.RANGE, Place.PAGE, "How many of your shafts are the gem you mine to spawn them"),
	EXTRA_CORPSE("extra_corpse", "Extra corpse chance", Segment.SHAFTS, Kind.PERCENT, Sample.EVERY_SHAFT, Place.PAGE, "Share of your shafts with an extra corpse"),
	LAPIS_SHARE("lapis_share", "Lapis share", Segment.SHAFTS, Kind.PERCENT, Sample.EVERY_SHAFT, Place.PAGE_WHEN_SET, "Share of your corpses that are Lapis"),
	KEY_LOOT("key_loot", "Key corpse loot", Segment.SHAFTS, Kind.COINS, Sample.RANGE, Place.PAGE,
			"What an Umber or Tungsten corpse's loot is worth on average, Pristine not counted. Change it in Settings, Journal"),
	EXTRA_ROLL("extra_roll", "Extra loot roll", Segment.SHAFTS, Kind.PERCENT, Sample.EVERY_SHAFT, Place.PAGE,
			"Share of your corpses with a +1 bonus drop: Gifts from the Departed and corpse milestones"),
	PRISTINE_PER_CORPSE("pristine_per_corpse", "Pristine per corpse", Segment.SHAFTS, Kind.POINTS, Sample.MINED, Place.PAGE,
			"Pristine a looted corpse adds, from your Glacite Golem while you mine"),
	CLOSE_CALL("close_call", "Yellow up to", Segment.SHAFTS, Kind.BAND, Sample.TYPED_ONLY, Place.SETTINGS,
			"A gain from 0 up to this shows yellow: worth a little, mine it or skip it. The HUD's Shaft gain and Campfire gain "
					+ "use it through {close_call} in their colour rules"),
	KEY_CLOSE_CALL("key_close_call", "Yellow up to, on keys", Segment.SHAFTS, Kind.COINS, Sample.TYPED_ONLY, Place.SETTINGS, "A key corpse gain from 0 up to this shows yellow"),
	REFINED_MIND("refined_mind", "Refined Mind", Segment.GEAR, Kind.LEVEL, Sample.TYPED_ONLY, Place.SETTINGS, "Your level from Doug's shop at the Carnival"),
	GLOSSY_FORTUNE("glossy_fortune", "Glossy Fortune", Segment.GEAR, Kind.LEVEL, Sample.TYPED_ONLY, Place.SETTINGS, "Your level of the Scatha Shard attribute");

	public enum Segment {
		// saved in config, never rename
		PLAY("play", "How you play"),
		GEAR("gear", "Your gear"),
		SHAFTS("shafts", "Your shafts");

		private final String foldId;
		private final String displayName;

		Segment(String foldId, String displayName) {
			this.foldId = foldId;
			this.displayName = displayName;
		}

		public String foldId() {
			return foldId;
		}

		public String displayName() {
			return displayName;
		}
	}

	public enum Kind {
		SECONDS,
		PERCENT,
		COINS,
		TICKS,
		ROUGH,
		FACTOR,
		POINTS,
		LEVEL,
		BAND
	}

	public enum Sample {
		RANGE,
		MINED,
		EVERY_SHAFT,
		TYPED_ONLY
	}

	public enum Place {
		PAGE,
		PAGE_WHEN_SET,
		HOVER,
		SETTINGS
	}

	private static final String MIDDLE_SPAWN = "Mining time per shaft you spawn. The middle of your spawn times, so a slow session doesn't steer it";

	private final String key;
	private final String displayName;
	private final Segment segment;
	private final Kind kind;
	private final Sample sample;
	private final Place place;
	private final String description;

	NumberId(String key, String displayName, Segment segment, Kind kind, Sample sample, Place place, String description) {
		this.key = key;
		this.displayName = displayName;
		this.segment = segment;
		this.kind = kind;
		this.sample = sample;
		this.place = place;
		this.description = description;
	}

	public String key() {
		return key;
	}

	public String displayName() {
		return displayName;
	}

	public Segment segment() {
		return segment;
	}

	public Kind kind() {
		return kind;
	}

	public String description(AverageSpawn averageSpawn) {
		return this == SPAWN && averageSpawn == AverageSpawn.MIDDLE ? MIDDLE_SPAWN : description;
	}

	public Sample sample() {
		return sample;
	}

	public Place place() {
		return place;
	}

	public boolean onPage(boolean typed) {
		return place == Place.PAGE || place == Place.PAGE_WHEN_SET && typed;
	}

	public boolean typeable() {
		return this != CAMPFIRE;
	}

	public static NumberId byKey(String key) {
		for (NumberId id : values()) {
			if (id.key.equals(key)) return id;
		}
		return null;
	}

	public String format(double value) {
		return switch (kind) {
			case SECONDS -> seconds(value);
			case PERCENT -> Format.percent(value);
			case COINS -> Coins.format(value);
			case TICKS -> Math.abs(value - Math.round(value)) < 0.05 ? Long.toString(Math.round(value)) : Format.decimal(value);
			case ROUGH -> Long.toString(Math.round(value));
			case FACTOR -> trimmed("%.3f", value);
			case POINTS -> trimmed("%.2f", value);
			case LEVEL -> Long.toString(Math.round(value));
			case BAND -> isShare(value) ? trimmed("%.1f", value * 100) + "%" : Coins.format(value);
		};
	}

	String exact(double value) {
		return kind == Kind.PERCENT ? trimmed("%.1f", value * 100) + "%" : format(value);
	}

	private static String trimmed(String format, double value) {
		String text = String.format(Locale.ROOT, format, value);
		return text.replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	private String seconds(double value) {
		long whole = Math.round(value);
		if (this == FREEZE || this == CAMPFIRE) return whole / 60 + ":" + String.format(Locale.ROOT, "%02d", whole % 60);
		return Format.duration(whole * 1000);
	}

	public String hint() {
		return switch (kind) {
			case SECONDS -> this == FREEZE ? "12:40 or 12m 40s, 1 to 120 minutes" : "1:44, 104 or 1m 44s";
			case PERCENT -> this == SPREAD ? "16% or 16, up to 200%" : "64% or 64, up to 100%";
			case COINS -> "1.4M, 500k or 1500";
			case TICKS -> "a tick count from 1 to 200";
			case ROUGH -> "a whole number up to 1000, like 109";
			case FACTOR -> "a factor from 0.05 to 10, like 0.875";
			case POINTS -> "0 to 5, like 0.99";
			case LEVEL -> "a level from 0 to " + Math.round(levels());
			case BAND -> "5% or 500k";
		};
	}

	public Double parse(String text) {
		String t = commas(text.strip().toLowerCase(Locale.ROOT).replace(" ", ""));
		if (t == null || t.isEmpty()) return null;
		try {
			Double value = switch (kind) {
				case SECONDS -> parseSeconds(t);
				case PERCENT -> plain(t.endsWith("%") ? t.substring(0, t.length() - 1) : t) / 100;
				case COINS -> parseCoins(t);
				case BAND -> parseBand(t);
				case TICKS, ROUGH, FACTOR, POINTS, LEVEL -> plain(t.startsWith("x") ? t.substring(1) : t);
			};
			return value == null || !valid(value) ? null : value;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	// parseDouble takes hex and exponents
	private static double plain(String t) {
		if (!t.matches("\\d+(\\.\\d*)?|\\.\\d+")) throw new NumberFormatException(t);
		return Double.parseDouble(t);
	}

	static String commas(String t) {
		if (!t.contains(",")) return t;
		if (t.matches("[^,]*\\d(,\\d{3}(?!\\d)[^,]*)+")) return t.replace(",", "");
		if (t.indexOf(',') == t.lastIndexOf(',') && !t.contains(".")) return t.replace(',', '.');
		return null;
	}

	public boolean valid(double value) {
		return Double.isFinite(value) && value >= 0 && inRange(value);
	}

	public boolean validTracked(double value) {
		return valid(value) && (this != FLAWED || value <= TunnelNumbers.MOST_PRISTINE);
	}

	private boolean inRange(double value) {
		return switch (kind) {
			case PERCENT -> value <= (this == SPREAD ? 2 : 1);
			case TICKS -> value >= 1 && value <= 200;
			case SECONDS -> this == FREEZE ? value >= 60 && value <= 7200 : value <= 7200;
			case COINS, BAND -> value <= 1e12;
			case ROUGH -> value <= 1000;
			case FACTOR -> value >= 0.05 && value <= 10;
			case POINTS -> value <= 5;
			case LEVEL -> value == Math.rint(value) && value <= levels();
		};
	}

	public double levels() {
		return GameData.defaults().value(key + "_levels");
	}

	private static Double parseSeconds(String t) {
		if (t.contains(":")) {
			String[] parts = t.split(":");
			if (parts.length != 2) return null;
			return plain(parts[0]) * 60 + plain(parts[1]);
		}
		if (t.contains("m") || t.endsWith("s")) {
			double total = 0;
			String rest = t;
			int m = rest.indexOf('m');
			if (m >= 0) {
				total += plain(rest.substring(0, m)) * 60;
				rest = rest.substring(m + 1);
			}
			if (rest.endsWith("s")) rest = rest.substring(0, rest.length() - 1);
			if (!rest.isEmpty()) total += plain(rest);
			return total;
		}
		return plain(t);
	}

	public static Double coins(String text) {
		String t = commas(text.strip().toLowerCase(Locale.ROOT).replace(" ", ""));
		if (t == null || t.isEmpty()) return null;
		try {
			return parseCoins(t);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	public static boolean isShare(double band) {
		return band < 1;
	}

	private static Double parseBand(String t) {
		boolean percent = t.endsWith("%");
		double value = percent ? plain(t.substring(0, t.length() - 1)) : parseCoins(t);
		boolean coins = !percent && (value >= 100 || t.matches(".*[kmb]"));
		if (coins) return value == 0 || !isShare(value) ? value : null;
		return isShare(value / 100) ? value / 100 : null;
	}

	private static Double parseCoins(String t) {
		double factor = 1;
		if (t.endsWith("b")) factor = 1e9;
		else if (t.endsWith("m")) factor = 1e6;
		else if (t.endsWith("k")) factor = 1e3;
		String number = factor == 1 ? t : t.substring(0, t.length() - 1);
		return plain(number) * factor;
	}
}
