package dev.skysurveyor.settings;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

final class Records {
	private Records() {
	}

	static <T> T or(T value, T fallback) {
		return value == null ? fallback : value;
	}

	static int clamp(Integer value, int fallback, int min, int max) {
		return value == null ? fallback : Math.clamp(value, min, max);
	}

	static int within(Integer value, int min, int max, int fallback) {
		return value == null || value < min || value > max ? fallback : value;
	}

	static double within(Double value, double min, double max, double fallback) {
		return value == null || !(value >= min && value <= max) ? fallback : value;
	}

	@SuppressWarnings("unchecked")
	static <R extends Record> R with(R record, String name, Object value) {
		Shape shape = SHAPES.get(record.getClass());
		int at = shape.names.indexOf(name);
		if (at < 0) throw new IllegalArgumentException(record.getClass().getSimpleName() + " has no " + name);
		Object[] values = new Object[shape.accessors.length];
		try {
			for (int i = 0; i < values.length; i++) values[i] = i == at ? value : shape.accessors[i].invoke(record);
			return (R) shape.constructor.newInstance(values);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private record Shape(List<String> names, Method[] accessors, Constructor<?> constructor) {
	}

	// getRecordComponents is slow, read once
	private static final ClassValue<Shape> SHAPES = new ClassValue<>() {
		@Override
		protected Shape computeValue(Class<?> type) {
			RecordComponent[] parts = type.getRecordComponents();
			try {
				return new Shape(Arrays.stream(parts).map(RecordComponent::getName).toList(),
						Arrays.stream(parts).map(RecordComponent::getAccessor).toArray(Method[]::new),
						type.getDeclaredConstructor(Arrays.stream(parts).map(RecordComponent::getType).toArray(Class<?>[]::new)));
			} catch (NoSuchMethodException e) {
				throw new IllegalStateException(e);
			}
		}
	};
}
