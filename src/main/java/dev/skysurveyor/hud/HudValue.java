package dev.skysurveyor.hud;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.journal.PersonalBests;

// ids are saved in hud.json and tags are in saved texts, never rename one
public enum HudValue {
	SESSION_SHAFTS("session_shafts", "Shafts", Group.SESSION, Kind.INTEGER, "Shafts: ", Range.SESSION, Range.ALL_TIME),
	SHAFTS_PER_HOUR("shafts_per_hour", "Shafts per hour", Group.SESSION, Kind.DECIMAL, "Shafts/h: "),
	AVERAGE_SPAWN("average_spawn", "Average spawn", Group.SPAWN, Kind.TIME, "Avg spawn: ", Range.SHAFT, Range.SESSION,
			Range.ALL_TIME),
	SESSION_POWDER("session_powder", "Shaft powder", Group.SESSION, Kind.INTEGER, "Shaft powder: ",
			Range.values()),
	SESSION_CORPSE_FINE("session_corpse_fine", "Corpse gems (Fine)", Group.SESSION, Kind.DECIMAL, "Corpse Fine: ", Range.values()),
	MINED_METAL("mined_metal", "Mined metal", Group.SESSION, Kind.DECIMAL, "Mined metal: ", Range.values()),
	FOSSIL_ESSENCE("fossil_essence", "Fossil Essence", Group.SESSION, Kind.INTEGER, "Fossil Essence: ", Range.values()),
	SPAWN_TIMER("spawn_timer", "Spawn timer", Group.SPAWN, Kind.TIME, "Spawn: "),
	DRYSTREAK("drystreak", "Drystreak", Group.SPAWN, Kind.INTEGER, "Jasper drystreak: "),
	PITY("pity", "Shaft pity", Group.SPAWN, Kind.INTEGER, "Pity: "),
	SINCE_LAST_SHAFT("since_last_shaft", "Time since last shaft", Group.SPAWN, Kind.TIME, "Since last shaft: "),
	CORPSES_LOOTED("corpses_looted", "Corpses looted", Group.SESSION, Kind.INTEGER, "Lapis corpses: ", Range.values()),
	SESSION_TIME("session_time", "Session time", Group.OTHER, Kind.TIME, "Session: "),
	SHAFTS_TODAY("shafts_today", "Shafts today", Group.SESSION, Kind.INTEGER, "Shafts today: "),
	EFFICIENCY("efficiency", "Efficiency", Group.OTHER, Kind.INTEGER, "Efficiency: ", "%"),
	PERSONAL_BEST("personal_best", "Personal best", Group.OTHER, Kind.TEXT, "PB: "),
	SHAFT_TYPE("shaft_type", "Shaft type", Group.SHAFT, Kind.TEXT, "Shaft: "),
	SHAFT_TIME("shaft_time", "Time inside", Group.SHAFT, Kind.TIME, "Time inside: "),
	SHAFT_CORPSES("shaft_corpses", "Corpses", Group.SHAFT, Kind.TEXT, "Corpses: "),
	SHAFT_COLD("shaft_cold", "Cold", Group.SHAFT, Kind.COLD, "Cold: "),
	SHAFT_CAMPFIRES("shaft_campfires", "Campfires", Group.SHAFT, Kind.INTEGER, "Campfires: "),
	FREEZE_IN("freeze_in", "Freeze in", Group.GUIDE, Kind.TIME, "Freeze in: "),
	SHAFT_GAIN("shaft_gain", "Shaft gain", Group.GUIDE, Kind.COINS, "Shaft gain: "),
	CAMPFIRE_GAIN("campfire_gain", "Campfire gain", Group.GUIDE, Kind.COINS, "Campfire: "),
	KEY_CORPSES("key_corpses", "Key corpses", Group.GUIDE, Kind.TEXT, "Keys: "),
	COINS("coins", "Coins", Group.MONEY, Kind.COINS, "Coins: ", Range.values()),
	COINS_PER_SHAFT("coins_per_shaft", "Coins per shaft", Group.MONEY, Kind.COINS, "Coins/shaft: ", Range.SESSION,
			Range.ALL_TIME),
	OUTSIDE_COINS("outside_coins", "Coins outside shafts", Group.MONEY, Kind.COINS, "Outside coins: ", Range.SESSION,
			Range.PER_HOUR, Range.ALL_TIME),
	DROPS("drops", "Drops", Group.MONEY, Kind.TEXT, "", Range.SHAFT, Range.SESSION, Range.ALL_TIME),
	PRISTINE_POTATO("pristine_potato", "Pristine Potato", Group.CONSUMABLES, Kind.TIME, "Pristine Potato: "),
	FILET_O_FORTUNE("filet_o_fortune", "Filet O' Fortune", Group.CONSUMABLES, Kind.TIME, "Filet O' Fortune: "),
	COLD_RESISTANCE("cold_resistance", "Cold Resistance potion", Group.CONSUMABLES, Kind.TIME, "Cold Resistance: "),
	FIESTA_FLASK("fiesta_flask", "Fiesta Flask", Group.CONSUMABLES, Kind.TIME, "Fiesta Flask: "),
	FPS("fps", "FPS", Group.GAME, Kind.INTEGER, "FPS: "),
	PING("ping", "Ping", Group.GAME, Kind.INTEGER, "Ping: ", "ms"),
	TPS("tps", "TPS", Group.GAME, Kind.DECIMAL, "TPS: "),
	CLOCK("clock", "Clock", Group.GAME, Kind.TEXT, "Clock: "),
	MOD_VERSION("mod_version", "Surveyor version", Group.GAME, Kind.TEXT, "Surveyor "),
	MINECRAFT_VERSION("minecraft_version", "Minecraft version", Group.GAME, Kind.TEXT, "Minecraft "),
	SHAFT_NAME("shaft_name", "Shaft name", Group.SHAFT, Kind.TEXT, "Shaft: "),
	CLOSE_CALL("close_call", "Yellow up to", Group.GUIDE, Kind.COINS, "Yellow up to: "),
	GAP("gap", "Gap", Group.OTHER, Kind.TEXT, ""),
	PICKAXE_ABILITY("pickaxe_ability", "Pickaxe ability", Group.OTHER, Kind.TEXT, ""),
	DEPLOYABLE("deployable", "Deployable", Group.CONSUMABLES, Kind.TEXT, ""),
	CORPSES_LEFT("corpses_left", "Corpses not looted", Group.SHAFT, Kind.INTEGER, "Corpses left: "),
	CORPSE_COUNT("corpse_count", "Corpse count", Group.SHAFT, Kind.INTEGER, "Corpses: "),
	CORPSE_LIST("corpse_list", "Corpse list", Group.SHAFT, Kind.TEXT, ""),
	MAYHEM("mayhem", "Mayhem buff", Group.SHAFT, Kind.TEXT, "Mayhem: "),
	SHAFT_EVENT("event", "Shaft event", Group.SHAFT, Kind.TEXT, "Event: "),
	FIESTA("fiesta", "Mining Fiesta", Group.SHAFT, Kind.TEXT, ""),
	FOSSIL("fossil", "Fossil", Group.SHAFT, Kind.TEXT, ""),
	VERDICT("verdict", "Mine or skip", Group.GUIDE, Kind.TEXT, ""),
	PORTAL_LEFT("portal_left", "Portal despawns in", Group.SPAWN, Kind.TIME, "Portal: "),
	GOAL("goal", "Goal", Group.MONEY, Kind.COINS, "Goal: "),
	GOAL_LEFT("goal_left", "Goal left", Group.MONEY, Kind.COINS, "Goal left: "),
	GOAL_TIME("goal_time", "Goal time left", Group.MONEY, Kind.TIME, "Goal time left: "),
	SHAFT_COOLDOWN("shaft_cooldown", "Shaft cooldown", Group.SPAWN, Kind.TIME, "Cooldown: "),
	MINING_XP("mining_xp", "Mining XP", Group.SKILLS, Kind.INTEGER, "Mining XP: ", Range.SESSION, Range.PER_HOUR, Range.ALL_TIME),
	MINING_LEVEL("mining_level", "Mining level", Group.SKILLS, Kind.LEVEL, "Mining level: "),
	NEXT_LEVEL("next_level", "Next level in", Group.SKILLS, Kind.TIME, "Next level: "),
	ABILITY_NAME("ability_name", "Ability name", Group.OTHER, Kind.TEXT, ""),
	ABILITY_TIME("ability_time", "Ability time", Group.OTHER, Kind.TEXT, ""),
	GEM_PRICE("gem_price", "Gem price", Group.SHAFT, Kind.COINS, "Gem price: "),
	RNG_METER("rng_meter", "RNG meter", Group.SESSION, Kind.TEXT, ""),
	COINS_WITH_METER("coins_with_meter", "Coins / h with RNG meter", Group.MONEY, Kind.COINS, "With RNG meter: "),
	COLEWEIGHT("coleweight", "Coleweight", Group.SKILLS, Kind.DECIMAL, "Coleweight: ", Range.SESSION, Range.PER_HOUR),
	COLEWEIGHT_TOTAL("coleweight_total", "Coleweight total", Group.SKILLS, Kind.DECIMAL, "Total Coleweight: "),
	COLEWEIGHT_PLACE("coleweight_place", "Coleweight place", Group.SKILLS, Kind.INTEGER, "Place: "),
	COLEWEIGHT_NEXT("coleweight_next", "Coleweight to next place", Group.SKILLS, Kind.DECIMAL, "Next place: "),
	COLEWEIGHT_TIME("coleweight_time", "Next place in", Group.SKILLS, Kind.TIME, "Next place in: "),
	COLEWEIGHT_GOAL("coleweight_goal", "Coleweight to round place", Group.SKILLS, Kind.DECIMAL, "Round place: "),
	COLEWEIGHT_GOAL_PLACE("coleweight_goal_place", "Next round place", Group.SKILLS, Kind.INTEGER, "Round place: #"),
	COLEWEIGHT_GOAL_TIME("coleweight_goal_time", "Round place in", Group.SKILLS, Kind.TIME, "Round place in: ");

	public enum Group {
		SPAWN("Spawn"),
		SESSION("Shafts and loot"),
		SHAFT("Current shaft"),
		GUIDE("Calculator"),
		MONEY("Coins"),
		CONSUMABLES("Consumables"),
		SKILLS("Skills"),
		OTHER("Other"),
		GAME("Game");

		private final String displayName;

		Group(String displayName) {
			this.displayName = displayName;
		}

		public String displayName() {
			return displayName;
		}
	}

	// hud.json has these names, never rename one
	public enum Range {
		SHAFT("This shaft", "The shaft you're in. Outside a shaft, the last one"),
		SESSION("Session", "This session. It ends after a gap without mining in the Dwarven Mines or shafting, set in Journal settings"),
		PER_HOUR("Per hour", "This session's amount per hour, breaks and paused time left out"),
		ALL_TIME("All-time", "Everything in your journal");

		private final String displayName;
		private final String description;

		Range(String displayName, String description) {
			this.displayName = displayName;
			this.description = description;
		}

		public String displayName() {
			return displayName;
		}

		public String description() {
			return description;
		}

		public String tagName() {
			return name().toLowerCase(Locale.ROOT);
		}

		public static Range byTagName(String name) {
			for (Range range : values()) {
				if (range.tagName().equals(name)) return range;
			}
			return null;
		}
	}

	public record Period(String name, String shortName, String description, HudValue value, Range range) {
		static Period of(HudValue value, Range range) {
			String shortName = switch (range) {
				case SHAFT -> "shaft";
				case PER_HOUR -> "/h";
				default -> range.displayName().toLowerCase(Locale.ROOT);
			};
			return new Period(range.displayName(), shortName, range.description(), value, range);
		}

		public boolean shows(HudValue value, Range range) {
			return this.value == value && this.range == range;
		}
	}

	public enum Graph {
		NONE,
		BAR,
		CHART,
		LINE
	}

	public enum Target {
		NONE,
		SHAFT_TYPE,
		CORPSE_TYPE,
		PERSONAL_BEST
	}

	private record PbList(List<PersonalBests.Def> list, List<String> keys) {
		static PbList of(List<PersonalBests.Def> list) {
			return new PbList(list, list.stream().map(PersonalBests::key).distinct().toList());
		}
	}

	// volatile because the HUD file thread reads it while it loads hud.json
	private static volatile PbList personalBests = PbList.of(PersonalBests.DEFAULTS);

	public static void personalBests(List<PersonalBests.Def> list) {
		if (!list.equals(personalBests.list())) personalBests = PbList.of(list);
	}

	// an enum sets its constants up before its static fields, in here the lists are built on first use
	private static final class Fixed {
		static final List<String> SHAFTS = shafts();
		static final List<String> CORPSES = CorpseType.ORDER.stream().map(HudValue::targetTag).toList();
		static final List<HudValue> LISTED = List.of(SPAWN_TIMER, AVERAGE_SPAWN, EFFICIENCY, PICKAXE_ABILITY, ABILITY_NAME, ABILITY_TIME, SINCE_LAST_SHAFT, DRYSTREAK, PITY, PORTAL_LEFT, SHAFT_COOLDOWN, SESSION_SHAFTS,
				SHAFTS_PER_HOUR, SHAFTS_TODAY, SESSION_POWDER, SESSION_CORPSE_FINE, MINED_METAL, FOSSIL_ESSENCE, CORPSES_LOOTED, RNG_METER, SHAFT_NAME, SHAFT_TYPE,
				SHAFT_TIME, SHAFT_CORPSES, CORPSES_LEFT, CORPSE_COUNT, CORPSE_LIST, MAYHEM, SHAFT_EVENT, FIESTA, FOSSIL, GEM_PRICE, SHAFT_COLD, SHAFT_CAMPFIRES,
				FREEZE_IN, SHAFT_GAIN, VERDICT, CAMPFIRE_GAIN, KEY_CORPSES, CLOSE_CALL, COINS, COINS_WITH_METER, COINS_PER_SHAFT, OUTSIDE_COINS, DROPS, GOAL, GOAL_LEFT, GOAL_TIME, PRISTINE_POTATO, FILET_O_FORTUNE,
				COLD_RESISTANCE, FIESTA_FLASK, DEPLOYABLE, MINING_XP, MINING_LEVEL, NEXT_LEVEL, COLEWEIGHT, COLEWEIGHT_TOTAL, COLEWEIGHT_PLACE, COLEWEIGHT_NEXT, COLEWEIGHT_TIME, COLEWEIGHT_GOAL, COLEWEIGHT_GOAL_PLACE,
				COLEWEIGHT_GOAL_TIME, SESSION_TIME,
				PERSONAL_BEST, FPS, PING, TPS, CLOCK, MOD_VERSION, MINECRAFT_VERSION, GAP);

		private static List<String> shafts() {
			ShaftNames names = ShaftNames.defaults();
			return names.codes().stream().map(names::name).sorted().map(HudValue::targetTag).toList();
		}
	}

	private static PersonalBests.Def personalBest(String key) {
		for (PersonalBests.Def def : personalBests.list()) {
			if (PersonalBests.key(def).equals(key)) return def;
		}
		return null;
	}

	public enum Kind {
		TIME,
		INTEGER,
		DECIMAL,
		COLD,
		COINS,
		TEXT,
		LEVEL
	}

	private final String id;
	private final String displayName;
	private final Group group;
	private final Kind kind;
	private final String defaultPrefix;
	private final List<Range> ranges;
	private final String unit;

	HudValue(String id, String displayName, Group group, Kind kind, String defaultPrefix, Range... ranges) {
		this(id, displayName, group, kind, defaultPrefix, "", ranges);
	}

	HudValue(String id, String displayName, Group group, Kind kind, String defaultPrefix, String unit, Range... ranges) {
		this.id = id;
		this.displayName = displayName;
		this.group = group;
		this.kind = kind;
		this.defaultPrefix = defaultPrefix;
		this.unit = unit;
		this.ranges = List.of(ranges);
	}

	public String id() {
		return id;
	}

	public String tag() {
		return switch (this) {
			case SESSION_SHAFTS -> "shafts";
			case AVERAGE_SPAWN -> "avg_spawn";
			case SESSION_POWDER -> "shaft_powder";
			case SESSION_CORPSE_FINE -> "corpse_fine";
			case SPAWN_TIMER -> "spawn";
			case SHAFT_TIME -> "time_inside";
			case SHAFT_CORPSES -> "corpses";
			case SHAFT_COLD -> "cold";
			case SHAFT_CAMPFIRES -> "campfires";
			case MOD_VERSION -> "version";
			case MINECRAFT_VERSION -> "mc_version";
			case DRYSTREAK -> "dry";
			case SINCE_LAST_SHAFT -> "since_shaft";
			case CORPSES_LOOTED -> "looted";
			case PERSONAL_BEST -> "pb";
			case CORPSES_LEFT -> "corpses";
			default -> id;
		};
	}

	public String displayName() {
		return displayName;
	}

	public Group listGroup() {
		return this == EFFICIENCY ? Group.SPAWN : group;
	}

	public Group group() {
		return group;
	}

	public Kind kind() {
		return kind;
	}

	public boolean signed() {
		return this == SHAFT_GAIN || this == CAMPFIRE_GAIN;
	}

	public String defaultPrefix() {
		return defaultPrefix;
	}

	private boolean oldDefaultPrefix(String prefix) {
		List<String> old = switch (this) {
			case SESSION_POWDER -> List.of("Powder: ", "All-time powder: ", "All-time shaft powder: ");
			case SESSION_CORPSE_FINE -> List.of("Fine: ", "All-time corpse Fine: ");
			case SHAFT_TIME -> List.of("Inside: ");
			case COINS_PER_SHAFT -> List.of("Coins/shaft: ", "All-time avg/shaft: ", "Avg coins/shaft: ", "All-time avg coins/shaft: ");
			case CLOCK -> List.of("Time: ");
			case SESSION_SHAFTS -> List.of("All-time shafts: ");
			case AVERAGE_SPAWN -> List.of("All-time avg spawn: ", "This shaft's spawn: ");
			case MINED_METAL -> List.of("All-time mined metal: ", "Metal this shaft: ");
			case COINS -> List.of("All-time coins: ");
			case OUTSIDE_COINS -> List.of("Outside shafts: ", "All-time outside shafts: ");
			default -> List.of();
		};
		if (old.contains(prefix)) return true;
		for (String target : targets()) {
			String name = targetName(target);
			boolean had = switch (target()) {
				case SHAFT_TYPE -> prefix.equals(name + " dry: ");
				case CORPSE_TYPE -> this == CORPSES_LOOTED && (prefix.equals(name + " looted: ") || prefix.equals("All-time " + name + " looted: ")
						|| prefix.equals(name + " looted this shaft: "));
				case PERSONAL_BEST -> {
					PersonalBests.Def def = personalBest(target);
					String was = def == null ? null : PersonalBests.oldName(def, ShaftNames.defaults());
					yield was != null && prefix.equals("PB " + was + ": ");
				}
				case NONE -> false;
			};
			if (had) return true;
		}
		return false;
	}

	public boolean isDefaultPrefix(String prefix) {
		if (prefix == null || oldDefaultPrefix(prefix) || prefix.equals(defaultPrefix)) return true;
		List<String> targets = target() == Target.NONE ? Collections.singletonList(null) : targets();
		for (String target : targets) {
			if (prefix.equals(defaultPrefix(null, target))) return true;
			for (Range range : ranges) {
				if (prefix.equals(defaultPrefix(range, target))) return true;
			}
		}
		return false;
	}

	public String defaultPrefix(Range range) {
		return defaultPrefix(range, defaultTarget());
	}

	public String defaultPrefix(Range range, String target) {
		if (target() == Target.NONE && ranges.isEmpty() || multiRow()) return defaultPrefix;
		String name = targetName(target == null ? defaultTarget() : target);
		String noun = switch (target()) {
			case PERSONAL_BEST -> "PB " + name;
			case SHAFT_TYPE -> name + " drystreak";
			case CORPSE_TYPE -> this == CORPSES_LEFT ? name + " left" : name + " corpses";
			case NONE -> defaultPrefix.substring(0, defaultPrefix.length() - 2);
		};
		if (!hasRange(range)) return noun + ": ";
		return switch (range) {
			case SHAFT -> switch (this) {
				case SESSION_POWDER -> "Powder this shaft: ";
				case AVERAGE_SPAWN -> "Spawn time this shaft: ";
				default -> noun + " this shaft: ";
			};
			case SESSION -> noun + ": ";
			case PER_HOUR -> noun + "/h: ";
			case ALL_TIME -> noun + " all-time: ";
		};
	}

	public String defaultColor() {
		return defaultColor(defaultTarget());
	}

	public String defaultColor(String target) {
		switch (target()) {
			case CORPSE_TYPE -> {
				String label = targetName(target);
				return CorpseType.of(label) == null ? null : CorpseType.color(label).substring(1);
			}
			case SHAFT_TYPE -> {
				String code = shaftCode(target);
				Character color = code == null ? null : ShaftNames.defaults().hudColor(code);
				return color == null ? null : String.valueOf(color);
			}
			case PERSONAL_BEST, NONE -> {
			}
		}
		return switch (this) {
			case COINS, COINS_PER_SHAFT, OUTSIDE_COINS, SHAFT_CAMPFIRES, GOAL, GOAL_LEFT, GEM_PRICE -> "6";
			case SESSION_POWDER, SHAFT_COLD, FREEZE_IN -> "b";
			case SESSION_CORPSE_FINE -> "9";
			case FOSSIL_ESSENCE -> "d";
			case PITY -> "e";
			case PRISTINE_POTATO -> "5";
			case FILET_O_FORTUNE -> "9";
			case COLD_RESISTANCE -> "b";
			default -> null;
		};
	}

	public int defaultFormat() {
		if (this == SHAFT_COOLDOWN) return 2;
		if (this == MINING_XP || this == NEXT_LEVEL) return 1;
		return consumable() != null || this == GOAL_TIME ? 3 : 0;
	}

	public Consumable consumable() {
		return switch (this) {
			case PRISTINE_POTATO -> Consumable.PRISTINE_POTATO;
			case FILET_O_FORTUNE -> Consumable.FILET_O_FORTUNE;
			case COLD_RESISTANCE -> Consumable.COLD_RESISTANCE;
			case FIESTA_FLASK -> Consumable.FIESTA_FLASK;
			default -> null;
		};
	}

	public boolean hidesWhenOff() {
		return consumable() != null || ability() || this == DEPLOYABLE || this == PORTAL_LEFT || this == SHAFT_COOLDOWN || this == COINS_WITH_METER || standing();
	}

	public boolean followsShaft(Range range) {
		return group == Group.SHAFT || range == Range.SHAFT;
	}

	public boolean hasFormatChoice() {
		return this != SHAFT_CAMPFIRES && this != CORPSES_LEFT && this != CORPSE_COUNT && this != FPS && this != PING && this != SHAFTS_TODAY && this != EFFICIENCY && !estimate();
	}

	public Target target() {
		return switch (this) {
			case DRYSTREAK -> Target.SHAFT_TYPE;
			case CORPSES_LOOTED, CORPSES_LEFT -> Target.CORPSE_TYPE;
			case PERSONAL_BEST -> Target.PERSONAL_BEST;
			default -> Target.NONE;
		};
	}

	public String defaultTarget() {
		return switch (target()) {
			case SHAFT_TYPE -> "jasper";
			case CORPSE_TYPE -> "lapis";
			case PERSONAL_BEST -> {
				List<PersonalBests.Def> list = personalBests.list();
				yield PersonalBests.key(list.isEmpty() ? PersonalBests.DEFAULTS.getFirst() : list.getFirst());
			}
			case NONE -> null;
		};
	}

	public List<String> targets() {
		return switch (target()) {
			case SHAFT_TYPE -> Fixed.SHAFTS;
			case CORPSE_TYPE -> Fixed.CORPSES;
			case PERSONAL_BEST -> personalBests.keys();
			case NONE -> List.of();
		};
	}

	public boolean hasTarget(String target) {
		return target != null && targets().contains(target);
	}

	public boolean acceptsTarget(String target) {
		if (target() != Target.PERSONAL_BEST) return hasTarget(target);
		// looser than hasTarget: a removed personal best stays on its line, and settings may load after hud.json
		if (target == null) return false;
		for (PersonalBests.Stat stat : PersonalBests.Stat.values()) {
			if (target.equals(stat.id()) || target.startsWith(stat.id() + "_")) return true;
		}
		return false;
	}

	// always saves the target: the first personal best can change, and {corpses} alone is another value
	public boolean pinsTarget() {
		return target() == Target.PERSONAL_BEST || this == CORPSES_LEFT;
	}

	public String targetOrDefault(String target) {
		return acceptsTarget(target) ? target : defaultTarget();
	}

	public String targetName(String target) {
		if (target == null) return "";
		return switch (target()) {
			case SHAFT_TYPE -> {
				String code = shaftCode(target);
				yield code == null ? target : ShaftNames.defaults().name(code);
			}
			case CORPSE_TYPE -> {
				for (String label : CorpseType.ORDER) {
					if (targetTag(label).equals(target)) yield label;
				}
				yield target;
			}
			case PERSONAL_BEST -> {
				PersonalBests.Def def = personalBest(target);
				yield def == null ? target : PersonalBests.name(def, ShaftNames.defaults());
			}
			case NONE -> target;
		};
	}

	private static String shaftCode(String tag) {
		ShaftNames names = ShaftNames.defaults();
		for (String code : names.codes()) {
			if (targetTag(names.name(code)).equals(tag)) return code;
		}
		return null;
	}

	public static String targetTag(String name) {
		return name.toLowerCase(Locale.ROOT).replace(' ', '_');
	}

	public String description() {
		return switch (this) {
			case SESSION_SHAFTS -> "Shafts you finished.";
			case SHAFTS_PER_HOUR -> "Shafts per hour of this session, counted up to now.";
			case AVERAGE_SPAWN -> "Average mining time it took to spawn a shaft. Spawn time of this shaft is how long the shaft "
					+ "you're in (or the last one) took. Only mining in the Dwarven Mines counts, gaps over 40 s count as 40 s.";
			case SESSION_POWDER -> "Glacite Powder from shafts: corpse loot plus the bonus for leaving. Not powder from mining.";
			case SESSION_CORPSE_FINE -> "Gemstones from corpse loot, counted in Fine. 80 Rough make a Flawed, 80 Flawed a Fine.";
			case MINED_METAL -> "Tungsten mined in Tungsten shafts and Umber in Umber shafts, in your Metal tier setting. "
					+ "Counted from Sacks messages, so it goes up every 30 s.";
			case FOSSIL_ESSENCE -> "Fossil Essence from mining fossils in shafts. The game only shows the last block's, so it's "
					+ "the fossil blocks you broke times the average shown.";
			case SPAWN_TIMER -> "Mining time since your last shaft. Block hits and pickaxe abilities in the Dwarven Mines "
					+ "count, gaps over 40 s count as 40 s.";
			case DRYSTREAK -> "Shafts since your last shaft of one type, like Jasper. Any variant counts. 0 while you're in one.";
			case PITY -> "The game's shaft pity from the tab list: a shaft is guaranteed when it reaches the second number. "
					+ "Needs the Pity widget in your tab list, else it shows -.";
			case SINCE_LAST_SHAFT -> "Time since you left your last shaft. - while you're in one.";
			case PORTAL_LEFT -> "Time until your shaft portal despawns, 30 s after it spawns. Hidden while you have none.";
			case SHAFT_COOLDOWN -> "Time until you can enter a shaft again, from your last entry. Hidden when it's over.";
			case MINING_XP, MINING_LEVEL, NEXT_LEVEL, COLEWEIGHT, COLEWEIGHT_TOTAL, COLEWEIGHT_PLACE, COLEWEIGHT_NEXT, COLEWEIGHT_TIME, COLEWEIGHT_GOAL, COLEWEIGHT_GOAL_PLACE, COLEWEIGHT_GOAL_TIME -> skillDescription();
			case CORPSES_LOOTED -> "Corpses you looted of one type, like Lapis.";
			case SESSION_TIME -> "The time per hour counts for this session: breaks and paused time left out.";
			case SHAFTS_TODAY -> "Shafts you finished today.";
			case EFFICIENCY -> "Blocks you broke against the blocks nonstop mining at your speed would break. In a shaft from "
					+ "your first gem block, in the tunnels since you left the last shaft. Starts over after 2 min without mining. "
					+ "Gemstone Spread doesn't count.";
			case PERSONAL_BEST -> "One of your personal bests from Stats, over all your shafts.";
			case SHAFT_TYPE -> "The type of the shaft you're in, or the last one, like Jade, in its own colour.";
			case SHAFT_NAME -> "The shaft you're in, or the last one, with its layout, like Jade 1, in its own colour.";
			case SHAFT_TIME -> "How long you've been in this shaft, or how long you were in the last one.";
			case SHAFT_CORPSES -> "Corpses looted out of all corpses in this shaft (or the last one), per type: L Lapis, U Umber, T Tungsten, "
					+ "V Vanguard. A type turns its own colour once one is looted. From the tab list.";
			case SHAFT_COLD -> "Your Cold in this shaft, from the scoreboard. After leaving, the Cold you left with.";
			case SHAFT_CAMPFIRES -> "Portable Campfires you placed in this shaft, or in the last one.";
			case KEY_CORPSES -> "Each Umber and Tungsten corpse you haven't looted: what looting it makes, key paid. Worth less "
					+ "the later you loot it.";
			case CAMPFIRE_GAIN -> "What one more campfire makes over leaving: its extra minutes of mining, minus its cost. A 2nd "
					+ "adds less.";
			case SHAFT_GAIN -> "What mining this shaft makes over leaving, by its gem and corpses, like the Calculator. "
					+ "- outside a gem shaft and until your mining is tracked.";
			case FREEZE_IN -> "Time until you freeze in this shaft, from how fast your Cold builds here. Starts from your earlier "
					+ "shafts and moves when a campfire warms you. - outside a shaft.";
			case COINS -> "Net coins from shafts: everything they gave, minus keys and campfires, at your price settings. "
					+ "Session, per hour and all-time also count what you mine outside shafts. Coins this shaft are "
					+ "live while you're inside.";
			case COINS_WITH_METER -> "Coins per hour plus your progress to the drop picked on your corpse RNG meter. Hidden without one.";
			case COINS_PER_SHAFT -> "Average net coins per shaft. Shafts only.";
			case OUTSIDE_COINS -> "Coins from what you mine in the Dwarven Mines outside shafts, from the Sacks messages, at "
					+ "your price settings. Items that go to your material stash aren't counted.";
			case DROPS -> "What your coins are made of, one row per item, biggest first. Gems count as Fine.";
			case PRISTINE_POTATO, FILET_O_FORTUNE, COLD_RESISTANCE, FIESTA_FLASK -> "Time left on your " + displayName
					+ ". Starts when you use one and follows the tab list and /effects. Hidden while it's off.";
			case FPS, PING, TPS, CLOCK, MOD_VERSION, MINECRAFT_VERSION -> gameDescription();
			case CLOSE_CALL -> "The Calculator's Yellow up to in this shaft, in coins. For colour rules, like {shaft_gain} < {close_call} &e.";
			case GAP -> "An empty row.";
			case RNG_METER -> "How full your corpse RNG meter is, and the Lapis, keys or Vanguards that fill the rest.";
			case PICKAXE_ABILITY -> "Your pickaxe ability's cooldown, from the tab list's Pickaxe Ability widget and chat. "
					+ "Mining Speed Boost shows how long it's active first. Ready counts up in red while you mine with it ready.";
			case ABILITY_NAME -> "Your pickaxe ability's name, like Mining Speed Boost.";
			case ABILITY_TIME -> "Your pickaxe ability's time, like 23s or Ready.";
			case DEPLOYABLE -> "Time left on your Will-o'-wisp or lantern, read from its countdown. In a shaft anyone's Will-o'-wisp "
					+ "or Glacite Lantern counts, the other lanterns within 30 blocks. Hidden while none is out.";
			case CORPSES_LEFT -> "Corpses of one type in this shaft (or the last one) you haven't looted yet, like {corpses:lapis}. "
					+ "From the tab list.";
			case CORPSE_COUNT -> "All corpses in this shaft, or in the last one. From the tab list.";
			case CORPSE_LIST -> "This shaft's corpses by type in their colours, like 3 corpses: 2 Lapis, Umber. The entry title's line.";
			case MAYHEM -> "The buff your Mineshaft Mayhem perk gave in this shaft, or in the last one.";
			case SHAFT_EVENT -> "The event running in this shaft, like Fortunate Freezing. Empty when there's none.";
			case FIESTA -> "Fiesta or Fiesta + flask while Mining Fiesta is on. Empty when it's off.";
			case FOSSIL -> "Fossil when this shaft's layout has a fossil. Empty when it doesn't.";
			case GEM_PRICE -> "Price of one gem of this shaft at your Gem tier.";
			case VERDICT -> "Mine, Skip or Your call with the gain over leaving, like the Calculator. Empty outside a gem shaft "
					+ "and until the corpses show.";
			case GOAL -> "Coins made for your Upgrades goal, against its price.";
			case GOAL_LEFT -> "Coins left for your Upgrades goal.";
			case GOAL_TIME -> "Shafting time left for your Upgrades goal, at your Coins / h.";
		};
	}

	private String gameDescription() {
		return switch (this) {
			case FPS -> "Frames per second.";
			case PING -> "Time from your block breaks and clicks to the server's answer. Updates while you mine.";
			case TPS -> "Server ticks per second, 20 is full speed. Shows - where the server doesn't send tick pings.";
			case CLOCK -> "Your computer's time.";
			case MOD_VERSION -> "The Surveyor version you're running.";
			case MINECRAFT_VERSION -> "The Minecraft version you're running.";
			default -> "";
		};
	}

	private String skillDescription() {
		return switch (this) {
			case MINING_XP -> "Mining XP from your action bar, only what Surveyor saw.";
			case MINING_LEVEL -> "Your Mining level from the action bar. Past 60 by SkyHanni's overflow rule.";
			case NEXT_LEVEL -> "Time to your next Mining level at this session's XP per hour.";
			case COLEWEIGHT -> "Coleweight from what you mined, Mining XP and shaft powder. Powder from mining isn't counted.";
			case COLEWEIGHT_TOTAL -> "Your Coleweight on ninjune.dev plus what you mined since. Hidden while you're not on its list.";
			case COLEWEIGHT_PLACE -> "Your place on ninjune.dev's leaderboard with what you mined since.";
			case COLEWEIGHT_NEXT -> "Coleweight you need for the next place.";
			case COLEWEIGHT_TIME -> "Time to the next place at the pace of your last 5 sessions.";
			case COLEWEIGHT_GOAL -> "Coleweight you need for the next round place, like the top 1,000.";
			case COLEWEIGHT_GOAL_PLACE -> "The next round place, like the top 1,000.";
			case COLEWEIGHT_GOAL_TIME -> "Time to the next round place at the pace of your last 5 sessions.";
			default -> "";
		};
	}

	public List<Range> ranges() {
		return ranges;
	}

	public HudValue family() {
		return this == SHAFTS_TODAY || this == SHAFTS_PER_HOUR ? SESSION_SHAFTS : this;
	}

	public boolean inAddLine() {
		return family() == this && this != CLOSE_CALL && this != GAP && this != ABILITY_NAME && this != ABILITY_TIME;
	}

	// needs the leaderboard, so a line with one of these makes the mod ask for it
	boolean standing() {
		return this == COLEWEIGHT_TOTAL || this == COLEWEIGHT_PLACE || this == COLEWEIGHT_NEXT || this == COLEWEIGHT_TIME
				|| this == COLEWEIGHT_GOAL || this == COLEWEIGHT_GOAL_PLACE || this == COLEWEIGHT_GOAL_TIME;
	}

	// seconds would say more than a pace over a few sessions knows
	boolean estimate() {
		return this == COLEWEIGHT_TIME || this == COLEWEIGHT_GOAL_TIME;
	}

	public boolean ability() {
		return this == PICKAXE_ABILITY || this == ABILITY_NAME || this == ABILITY_TIME;
	}

	public List<Period> periods() {
		if (family() != this) return family().periods();
		if (this == SESSION_SHAFTS) {
			return List.of(Period.of(this, Range.SESSION), new Period("Today", "today", SHAFTS_TODAY.description().replace(".", ""),
					SHAFTS_TODAY, null), new Period(Range.PER_HOUR.displayName(), "/h", Range.PER_HOUR.description(), SHAFTS_PER_HOUR, null),
					Period.of(this, Range.ALL_TIME));
		}
		if (ranges.size() < 2) return List.of();
		return ranges.stream().map(range -> Period.of(this, range)).toList();
	}

	public Period period(Range range) {
		for (Period period : periods()) {
			if (period.shows(this, range)) return period;
		}
		return null;
	}

	public String lineName(Range range, String target) {
		String name = targetName(target == null ? defaultTarget() : target);
		String noun = switch (this) {
			case SESSION_SHAFTS -> "Shafts";
			case AVERAGE_SPAWN -> range == Range.SHAFT ? "Spawn time of" : "Average spawn";
			case SESSION_POWDER -> range == Range.SHAFT ? "Powder from" : "Shaft powder";
			case SESSION_CORPSE_FINE -> "Corpse Fine";
			case CORPSES_LOOTED -> name + " corpses";
			case CORPSES_LEFT -> name + " corpses left";
			case DRYSTREAK -> name + " drystreak";
			case SHAFT_CORPSES -> "Corpses in this shaft";
			case PERSONAL_BEST -> name;
			default -> displayName;
		};
		if (!hasRange(range)) return noun;
		return noun + switch (range) {
			case SHAFT -> " this shaft";
			case SESSION -> " this session";
			case PER_HOUR -> " per hour";
			case ALL_TIME -> " all-time";
		};
	}

	public boolean hasRange(Range range) {
		return range != null && ranges.contains(range);
	}

	public Range defaultRange() {
		// session first, because lines and tags from before ranges all meant the session
		return hasRange(Range.SESSION) ? Range.SESSION : ranges.isEmpty() ? null : ranges.getFirst();
	}

	public String unit() {
		return unit;
	}

	public Graph graph(Range range) {
		return switch (this) {
			case PITY, GOAL, MINING_LEVEL -> Graph.BAR;
			case EFFICIENCY -> Graph.LINE;
			case AVERAGE_SPAWN -> range == Range.SESSION || range == Range.ALL_TIME ? Graph.CHART : Graph.NONE;
			default -> Graph.NONE;
		};
	}

	public boolean hasNumber() {
		return kind != Kind.TEXT;
	}

	public boolean isTag() {
		return !multiRow() && this != GAP;
	}

	public boolean multiRow() {
		return this == DROPS || this == RNG_METER;
	}

	public static HudValue byTag(String name) {
		for (HudValue value : values()) {
			if (value.isTag() && value.tag().equals(name)) return value;
		}
		HudValue value = byId(name);
		return value == null || !value.isTag() ? null : value;
	}

	public static List<HudValue> listed() {
		return Fixed.LISTED;
	}

	public static HudValue byId(String id) {
		for (HudValue value : values()) {
			if (value.id.equals(id)) return value;
		}
		return null;
	}
}
