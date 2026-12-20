package dev.skysurveyor.settings;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

import dev.skysurveyor.calc.NumberId;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

public sealed interface Setting permits Setting.Choice, Setting.Number, Setting.Toggle, Setting.Flags, Setting.Action {
	String name();

	String description();

	String line(Settings settings);

	boolean isDefault(Settings settings);

	Settings reset(Settings settings);

	String defaultText();

	Unused unusedWhen();

	default String unused(Settings settings) {
		Unused rule = unusedWhen();
		return rule != null && rule.why() != null && rule.when().test(settings) ? rule.why() : null;
	}

	default boolean folded(Settings settings) {
		Unused rule = unusedWhen();
		return rule != null && rule.fold() && rule.when().test(settings);
	}

	default boolean isChild() {
		return unusedWhen() != null && unusedWhen().fold();
	}

	default List<String> searchText() {
		return List.of(name(), description());
	}

	default boolean matches(String query) {
		String q = query.strip().toLowerCase(Locale.ROOT);
		if (q.isEmpty()) return true;
		for (String text : searchText()) {
			if (text.toLowerCase(Locale.ROOT).contains(q)) return true;
		}
		return false;
	}

	record Option<T>(T value, String label, String tip, Integer rgb) {
		public Option(T value, String label, String tip) {
			this(value, label, tip, null);
		}
	}

	record Unused(Predicate<Settings> when, String why, boolean fold) {
		public Unused(Predicate<Settings> when, String why) {
			this(when, why, false);
		}
	}

	record Swatch(String name, ToIntFunction<Settings> get, BiFunction<Settings, Integer, Settings> set) {
	}

	record Choice<T>(String name, String description, List<Option<T>> options, Function<Settings, T> get,
			BiFunction<Settings, T, Settings> set, Unused unusedWhen) implements Setting {
		public Choice(String name, String description, List<Option<T>> options, Function<Settings, T> get,
				BiFunction<Settings, T, Settings> set) {
			this(name, description, options, get, set, null);
		}

		public boolean isDefault(Settings settings) {
			return get.apply(settings).equals(get.apply(Settings.DEFAULTS));
		}

		public Settings reset(Settings settings) {
			return set.apply(settings, get.apply(Settings.DEFAULTS));
		}

		public boolean isDefault(Option<T> option) {
			return option.value().equals(get.apply(Settings.DEFAULTS));
		}

		public String defaultText() {
			T value = get.apply(Settings.DEFAULTS);
			return options.stream().filter(o -> o.value().equals(value)).map(Option::label).findFirst().orElse(String.valueOf(value));
		}

		public String line(Settings settings) {
			return description;
		}

		public List<String> searchText() {
			List<String> text = new ArrayList<>(List.of(name, description));
			options.forEach(o -> text.add(o.label()));
			return text;
		}
	}

	record Number(String name, String description, String line, String unit, double min, double max, ToDoubleFunction<Settings> get,
			BiFunction<Settings, Double, Settings> set, Unused unusedWhen, double step, NumberId reads) implements Setting {
		public static final String COINS = " coins";

		public Number(String name, String description, String line, String unit, double min, double max, ToDoubleFunction<Settings> get,
				BiFunction<Settings, Double, Settings> set, Unused unusedWhen) {
			this(name, description, line, unit, min, max, get, set, unusedWhen, 0);
		}

		public Number(String name, String description, String line, String unit, double min, double max, ToDoubleFunction<Settings> get,
				BiFunction<Settings, Double, Settings> set, Unused unusedWhen, double step) {
			this(name, description, line, unit, min, max, get, set, unusedWhen, step, null);
		}

		public boolean slider() {
			return step > 0;
		}

		public Number(String name, String description, String line, String unit, double min, double max, ToDoubleFunction<Settings> get,
				BiFunction<Settings, Double, Settings> set) {
			this(name, description, line, unit, min, max, get, set, null);
		}

		public String line(Settings settings) {
			return line;
		}

		public List<String> searchText() {
			return List.of(name, description, line);
		}

		public boolean isDefault(Settings settings) {
			return get.applyAsDouble(settings) == get.applyAsDouble(Settings.DEFAULTS);
		}

		public Settings reset(Settings settings) {
			return set.apply(settings, get.applyAsDouble(Settings.DEFAULTS));
		}

		public String defaultText() {
			return show(get.applyAsDouble(Settings.DEFAULTS)) + unit;
		}

		public Double parse(String text) {
			if (reads != null) {
				Double value = reads.parse(text);
				return value != null && value >= min && value <= max ? value : null;
			}
			// comma is thousands here
			if (COINS.equals(unit)) {
				Double value = NumberId.coins(text);
				return value != null && Double.isFinite(value) && value >= min && value <= max ? value : null;
			}
			String t = text.strip().replace(',', '.');
			// parseDouble accepts 1d and hex
			if (!t.matches("\\d+(\\.\\d*)?|\\.\\d+")) return null;
			try {
				double value = Double.parseDouble(t);
				return Double.isFinite(value) && value >= min && value <= max ? value : null;
			} catch (NumberFormatException e) {
				return null;
			}
		}

		public String show(double value) {
			if (reads == null && COINS.equals(unit)) {
				String text = Coins.whole(value);
				return Double.valueOf(value).equals(NumberId.coins(text)) ? text : format(value);
			}
			if (reads == null) return format(value);
			if (NumberId.isShare(value)) return format(BigDecimal.valueOf(value).movePointRight(2).doubleValue()) + "%";
			// bare 50 would parse as percent
			return value < 100 ? format(BigDecimal.valueOf(value).movePointLeft(3).doubleValue()) + "k" : format(value);
		}

		public String hint() {
			return reads != null ? "Type " + reads.hint() : "Not a number from " + format(min) + " to " + format(max);
		}

		public static String format(double value) {
			return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
		}
	}

	record Toggle(String name, String description, String line, Predicate<Settings> get,
			BiFunction<Settings, Boolean, Settings> set, Unused unusedWhen, Swatch swatch, Number beside, String panel, Choice<?> pick)
			implements Setting {
		public Toggle(String name, String description, String line, Predicate<Settings> get,
				BiFunction<Settings, Boolean, Settings> set, Unused unusedWhen, Swatch swatch, Number beside, String panel) {
			this(name, description, line, get, set, unusedWhen, swatch, beside, panel, null);
		}

		public Toggle(String name, String description, String line, Predicate<Settings> get,
				BiFunction<Settings, Boolean, Settings> set, Unused unusedWhen, Swatch swatch, Number beside) {
			this(name, description, line, get, set, unusedWhen, swatch, beside, null);
		}

		public Toggle(String name, String description, String line, Predicate<Settings> get,
				BiFunction<Settings, Boolean, Settings> set) {
			this(name, description, line, get, set, null, null, null);
		}

		public Toggle(String name, String description, String line, Predicate<Settings> get,
				BiFunction<Settings, Boolean, Settings> set, Unused unusedWhen) {
			this(name, description, line, get, set, unusedWhen, null, null);
		}

		public Toggle(String name, String description, String line, Predicate<Settings> get,
				BiFunction<Settings, Boolean, Settings> set, Unused unusedWhen, Swatch swatch) {
			this(name, description, line, get, set, unusedWhen, swatch, null);
		}

		public String line(Settings settings) {
			return line;
		}

		public List<String> searchText() {
			List<String> text = new ArrayList<>(List.of(name, description, line));
			if (beside != null) text.add(beside.name());
			if (pick != null) text.addAll(pick.searchText());
			return text;
		}

		public boolean isDefault(Settings settings) {
			return get.test(settings) == get.test(Settings.DEFAULTS) && (beside == null || beside.isDefault(settings))
					&& (pick == null || pick.isDefault(settings))
					&& (swatch == null || swatch.get().applyAsInt(settings) == swatch.get().applyAsInt(Settings.DEFAULTS));
		}

		public Settings reset(Settings settings) {
			Settings reset = set.apply(settings, get.test(Settings.DEFAULTS));
			if (beside != null) reset = beside.reset(reset);
			if (pick != null) reset = pick.reset(reset);
			return swatch == null ? reset : swatch.set().apply(reset, swatch.get().applyAsInt(Settings.DEFAULTS));
		}

		public String defaultText() {
			String onOff = get.test(Settings.DEFAULTS) ? "On" : "Off";
			if (beside != null) onOff += ", " + beside.name() + " " + beside.defaultText();
			if (pick != null) onOff += ", " + pick.name() + " " + pick.defaultText();
			return swatch == null ? onOff : onOff + ", " + Format.hex(swatch.get().applyAsInt(Settings.DEFAULTS));
		}
	}

	record Flag(String label, String tip, Predicate<Settings> get, BiFunction<Settings, Boolean, Settings> set) {
	}

	record Flags(String name, String description, List<Flag> flags, Unused unusedWhen) implements Setting {
		public String line(Settings settings) {
			return description;
		}

		public boolean isDefault(Settings settings) {
			return flags.stream().allMatch(f -> f.get().test(settings) == f.get().test(Settings.DEFAULTS));
		}

		public Settings reset(Settings settings) {
			Settings reset = settings;
			for (Flag flag : flags) reset = flag.set().apply(reset, flag.get().test(Settings.DEFAULTS));
			return reset;
		}

		public String defaultText() {
			List<String> on = flags.stream().filter(f -> f.get().test(Settings.DEFAULTS)).map(Flag::label).toList();
			return on.isEmpty() ? "None" : String.join(", ", on);
		}

		public List<String> searchText() {
			List<String> text = new ArrayList<>(List.of(name, description));
			flags.forEach(f -> text.add(f.label()));
			return text;
		}
	}

	record Action(String id, String name, String description, String line, String button) implements Setting {
		public String line(Settings settings) {
			return line;
		}

		public boolean isDefault(Settings settings) {
			return true;
		}

		public Settings reset(Settings settings) {
			return settings;
		}

		public String defaultText() {
			return "";
		}

		public Unused unusedWhen() {
			return null;
		}

		public List<String> searchText() {
			return List.of(name, description, line, button);
		}
	}
}
