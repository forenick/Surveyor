package dev.skysurveyor.settings;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import com.google.gson.JsonObject;

import dev.skysurveyor.util.Guard;

public final class LiveSettings {
	private final List<BiConsumer<Settings, Settings>> listeners = new CopyOnWriteArrayList<>();
	private volatile ConfigFile config;
	private volatile UnaryOperator<CalculatorSettings> tidy = calculator -> calculator;
	private Executor io;

	// io has to be one thread: an older save or reload that runs late would undo a newer one
	public void start(Path folder, Executor io) {
		this.io = io;
		config = new ConfigFile(folder);
	}

	public Settings get() {
		return config == null ? Settings.DEFAULTS : config.get();
	}

	public Settings change(Function<Settings, Settings> change) {
		Settings before = get();
		Settings after = tidied(before, change.apply(before));
		if (config == null || after.equals(before)) return after;
		for (ConfigSection<?> section : ConfigSection.ALL) apply(section, before, after);
		for (BiConsumer<Settings, Settings> listener : listeners) listener.accept(before, after);
		return after;
	}

	public void tidyCalculator(UnaryOperator<CalculatorSettings> tidy) {
		this.tidy = tidy;
	}

	private Settings tidied(Settings before, Settings after) {
		return after.calculator().equals(before.calculator()) ? after : after.withCalculator(tidy.apply(after.calculator()));
	}

	private <T> void apply(ConfigSection<T> section, Settings before, Settings after) {
		T old = section.of(before);
		T value = section.of(after);
		if (value.equals(old)) return;
		config.change(section, value);
		io.execute(() -> config.saveChange(section, old, value));
	}

	// runs on the thread that called change(), and not for a hand edit of config.json
	public void onChange(BiConsumer<Settings, Settings> listener) {
		listeners.add(listener);
	}

	public void onChange(String step, BiConsumer<Settings, Settings> listener) {
		listeners.add((before, after) -> Guard.run(step, () -> listener.accept(before, after)));
	}

	public static JsonObject toJson(Settings settings) {
		return ConfigFile.json(settings);
	}

	public static Settings fromJson(JsonObject json) {
		return ConfigFile.parse(json);
	}

	public String saveError() {
		return config == null ? null : config.saveError();
	}

	public boolean readCleanly() {
		return config != null && config.readCleanly();
	}

	public boolean badgesReadCleanly() {
		return config != null && config.readCleanly(ConfigSection.BADGES.key());
	}

	public boolean skillsReadCleanly() {
		return config != null && config.readCleanly(ConfigSection.SKILLS.key());
	}

	public void reloadIfChanged() {
		if (config != null) config.reloadIfChanged();
	}
}
