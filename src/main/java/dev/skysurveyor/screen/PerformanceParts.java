package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.Setting.Action;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.util.FrameTimes;

import static dev.skysurveyor.screen.ScreenParts.label;

// what the Performance page reads from the game instead of from the settings
final class PerformanceParts {
	// builds chunks by a setting of its own and never reads Chunk Builder
	private static final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium");

	private PerformanceParts() {
	}

	// null for a setting without one
	static String value(Setting setting, Settings settings) {
		if (setting instanceof Action action) return value(action);
		return setting.name().equals(SettingsList.FAR_PLAYERS) && settings.performance().farPlayers() && !Surveyor.FAR.isPartyKnown() ? "§6Needs /p list" : null;
	}

	static String value(Action action) {
		return switch (action.id()) {
			case SettingsList.VIDEO_SETTINGS -> {
				int slow = (transparency() ? 1 : 0) + (blocking() ? 1 : 0);
				yield slow == 0 ? "§aGood" : slow == 1 ? "§61 costs fps" : "§6" + slow + " cost fps";
			}
			case SettingsList.FRAME_TIME -> {
				FrameTimes.Average average = Surveyor.FRAMES.average();
				yield average == null ? "" : String.format(Locale.ROOT, "%.2f of %.1f ms", average.own(), average.frame());
			}
			default -> null;
		};
	}

	// about 1.5 ms a frame with ice and glass in view
	private static boolean transparency() {
		return Minecraft.getInstance().options.improvedTransparency().get();
	}

	// fully blocking waits for the chunk each time a block near you changes, 6 to 10 ms in a frame
	private static boolean blocking() {
		return !SODIUM && Minecraft.getInstance().options.prioritizeChunkUpdates().get() == PrioritizeChunkUpdates.NEARBY;
	}

	static List<UIComponent> video() {
		List<UIComponent> out = new ArrayList<>();
		out.add(Parts.pair("§fImproved Transparency", transparency() ? "§6On" : "§aOff"));
		if (SODIUM) return out;
		Component builder = Minecraft.getInstance().options.prioritizeChunkUpdates().get().caption();
		out.add(Parts.pair("§fChunk Builder", (blocking() ? "§6" : "§a") + builder.getString()));
		return out;
	}

	static List<UIComponent> frames() {
		FrameTimes.Average average = Surveyor.FRAMES.average();
		if (average == null) return List.of(label("§7Nothing measured yet"));
		List<UIComponent> rows = new ArrayList<>();
		for (Map.Entry<FrameTimes.Part, Double> part : average.parts().entrySet()) {
			String name = part.getKey().label;
			rows.add(Parts.pair("§f" + name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1), String.format(Locale.ROOT, "§7%.2f ms", part.getValue())));
		}
		return rows;
	}
}
