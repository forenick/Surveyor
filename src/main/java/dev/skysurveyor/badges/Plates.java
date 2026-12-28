package dev.skysurveyor.badges;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

public interface Plates {
	Plates NONE = new Plates() {
		@Override
		public Object version() {
			return null;
		}

		@Override
		public Around behind(String name, Component drawn, Style style, boolean chat) {
			return null;
		}
	};

	// null while nobody has a plate, else something that isn't equal anymore once a plate changed
	Object version();

	// what goes before the level and rank, and what goes after the name
	record Around(Component before, Component after) {
	}

	// drawn is all that has to fit on it, style the one of the name. null for a player without a plate
	Around behind(String name, Component drawn, Style style, boolean chat);
}
