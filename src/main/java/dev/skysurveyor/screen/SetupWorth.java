package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.progression.ProgressionList;
import dev.skysurveyor.progression.ProgressionText;
import dev.skysurveyor.progression.SetupCost;
import dev.skysurveyor.util.Guard;

import static dev.skysurveyor.screen.ScreenParts.label;

// what your setup is worth by item, a click opens an item's parts
final class SetupWorth {
	private static final Set<String> opened = new HashSet<>();

	private SetupWorth() {
	}

	static List<UIComponent> rows(ProgressionList.Result result, int width, Font font, String faint, Runnable changed) {
		List<UIComponent> out = new ArrayList<>();
		SetupCost.Worth worth = result.worth();
		for (SetupCost.Group g : result.breakdown()) {
			boolean open = opened.contains(g.name());
			boolean parts = g.items().size() > 1;
			String share = worth.coins() > 0 ? " " + faint + Math.round(100 * g.coins() / worth.coins()) + "%" : "";
			String name = parts ? (open ? "▼ " : "▶ ") + g.name() : g.name();
			FlowLayout row = ProgressionSide.kv(ScreenParts.clip(font, name, width - 70), ProgressionText.GOLD + ProgressionText.price(g.coins()) + share);
			if (parts) {
				row.cursorStyle(CursorStyle.POINTER);
				row.mouseDown().subscribe((event, doubleClick) -> {
					if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
					Guard.run("progression worth group", () -> {
						if (!opened.remove(g.name())) opened.add(g.name());
						changed.run();
					});
					return true;
				});
			}
			out.add(row);
			if (!open || !parts) continue;
			for (SetupCost.Item item : g.items()) {
				out.add(ProgressionSide.kv(ScreenParts.clip(font, "  " + item.plain().name(), width - 50), faint + ProgressionText.price(item.coins())));
			}
		}
		if (worth.uncounted() > 0) out.add(label(faint + worth.uncounted() + (worth.uncounted() == 1 ? " item" : " items") + " not counted"));
		return out;
	}
}
