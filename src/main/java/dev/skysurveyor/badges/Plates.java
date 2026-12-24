package dev.skysurveyor.badges;

import net.minecraft.network.chat.Component;

public interface Plates {
	Plates NONE = new Plates() {
		@Override
		public Object version() {
			return null;
		}

		@Override
		public Around behind(String name, Component drawn) {
			return null;
		}
	};

	// null while nobody has a plate, else something that isn't equal anymore once a plate changed
	Object version();

	// what goes right before and after the name
	record Around(Component before, Component after) {
	}

	// null for a player without a plate
	Around behind(String name, Component drawn);
}
