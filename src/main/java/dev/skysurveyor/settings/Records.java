package dev.skysurveyor.settings;

import java.lang.reflect.RecordComponent;

final class Records {
	private Records() {
	}

	static <T> T or(T value, T fallback) {
		return value == null ? fallback : value;
	}

	static int within(Integer value, int min, int max, int fallback) {
		return value == null || value < min || value > max ? fallback : value;
	}

	static double within(Double value, double min, double max, double fallback) {
		return value == null || !(value >= min && value <= max) ? fallback : value;
	}

	@SuppressWarnings("unchecked")
	static <R extends Record> R with(R record, String name, Object value) {
		RecordComponent[] parts = record.getClass().getRecordComponents();
		Class<?>[] types = new Class<?>[parts.length];
		Object[] values = new Object[parts.length];
		boolean found = false;
		try {
			for (int i = 0; i < parts.length; i++) {
				boolean named = parts[i].getName().equals(name);
				types[i] = parts[i].getType();
				values[i] = named ? value : parts[i].getAccessor().invoke(record);
				found |= named;
			}
			if (!found) throw new IllegalArgumentException(record.getClass().getSimpleName() + " has no " + name);
			return (R) record.getClass().getDeclaredConstructor(types).newInstance(values);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}
}
