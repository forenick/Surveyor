package dev.skysurveyor.util;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class Listeners<T> {
	private record Step<T>(String name, Consumer<? super T> listener) {
	}

	private final String name;
	private final List<Step<T>> steps = new ArrayList<>();

	public Listeners(String name) {
		this.name = name;
	}

	public void add(Consumer<? super T> listener) {
		add(name, listener);
	}

	public void add(String step, Consumer<? super T> listener) {
		steps.add(new Step<>(step, listener));
	}

	public void each(T value) {
		for (Step<T> step : steps) Guard.run(step.name(), () -> step.listener().accept(value));
	}
}
