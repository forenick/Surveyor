package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.gui.Font;

import dev.skysurveyor.ability.BoostHold;
import dev.skysurveyor.ability.LiveAbility;
import dev.skysurveyor.deployable.DeployableAlert;
import dev.skysurveyor.effects.Consumable;
import dev.skysurveyor.effects.RanOutAlert;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.hud.EntryTitleOverlay;
import dev.skysurveyor.hud.FossilWaypoint;
import dev.skysurveyor.hud.ToastRenderer;
import dev.skysurveyor.journal.SummaryText;
import dev.skysurveyor.journal.ToastText;
import dev.skysurveyor.settings.EntryTitleSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList.Preview;
import dev.skysurveyor.settings.SummarySettings;
import dev.skysurveyor.settings.TitleSettings;


// help pane, drawn w/ the real renderers and made up numbers
final class SettingsPreviews {
	// display choices
	private static final float TITLE_SIZE = 0.5f;
	private static final int CHAT_BACK = 0x60000000;
	private static final int TITLE_BACK = 0x40000000;
	private static final int WAYPOINT_FILL = 0x30000000;

	interface Painter {
		void paint(OwoUIGraphics graphics, int x, int y);
	}

	static final class Drawn extends BaseUIComponent {
		private final Painter painter;

		Drawn(int width, int height, Painter painter) {
			this.painter = painter;
			horizontalSizing(Sizing.fixed(width));
			verticalSizing(Sizing.fixed(height));
		}

		@Override
		public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
			painter.paint(graphics, x, y);
		}
	}

	private SettingsPreviews() {
	}

	// focus = the hovered setting, its part stays bright
	static List<UIComponent> of(Preview preview, Settings settings, Font font, int width, String focus) {
		List<UIComponent> out = new ArrayList<>();
		switch (preview) {
			case TOAST -> toast(out, settings.summary(), font, width);
			case TITLE -> title(out, settings.entryTitle(), font, width, focus);
			case WAYPOINT -> waypoint(out, settings.waypoints().isFossil(), settings.waypoints().colorRgb(), font);
			case PITY -> alert(out, settings.mining().isPityAlert(), settings.titles().text(AlertText.PITY, null), font, width);
			case EFFECT -> alert(out, settings.mining().isEffectAlert(),
					RanOutAlert.text(List.of(Consumable.PRISTINE_POTATO), settings.titles()), font, width);
			case DEPLOYABLE -> deployable(out, settings.mining().isDeployableAlert(), settings.titles(), font, width);
			case HOLD -> alert(out, settings.mining().isHoldBoostAlert(), BoostHold.text(null, settings.titles()), font, width);
			case READY -> alert(out, settings.mining().isReadyTitle(),
					LiveAbility.readyText("Mining Speed Boost", settings.titles()), font, width);
		}
		return out;
	}

	// room above the next one, no caption (Nick 12-08)
	private static void space(List<UIComponent> out) {
		out.add(UIContainers.verticalFlow(Sizing.fixed(1), Sizing.fixed(out.isEmpty() ? 4 : 2)));
	}

	private static void toast(List<UIComponent> out, SummarySettings summary, Font font, int width) {
		if (summary.show().toast()) {
			space(out);
			ToastText text = ToastText.example();
			ToastRenderer.Size size = ToastRenderer.size(font, text, summary.style());
			float scale = Math.min(1, width / (float) size.width());
			out.add(new Drawn(Math.round(size.width() * scale), Math.round(size.height() * scale), (graphics, x, y) -> {
				graphics.pose().pushMatrix();
				graphics.pose().translate(x, y);
				graphics.pose().scale(scale, scale);
				ToastRenderer.draw(graphics, font, text, summary.style(), size, 1);
				graphics.pose().popMatrix();
			}));
		}
		if (summary.show().chat()) {
			space(out);
			List<String> lines = SummaryText.example();
			int widest = 0;
			for (String line : lines) widest = Math.max(widest, font.width(line));
			int pad = 3;
			float scale = Math.min(1, (width - 2 * pad) / (float) widest);
			int lineHeight = font.lineHeight;
			int height = Math.round(lines.size() * lineHeight * scale) + 2 * pad;
			out.add(new Drawn(width, height, (graphics, x, y) -> {
				graphics.fill(x, y, x + width, y + height, CHAT_BACK);
				graphics.pose().pushMatrix();
				graphics.pose().translate(x + pad, y + pad);
				graphics.pose().scale(scale, scale);
				for (int i = 0; i < lines.size(); i++) graphics.text(font, lines.get(i), 0, i * lineHeight, 0xFFFFFFFF, true);
				graphics.pose().popMatrix();
			}));
		}
	}

	private static void title(List<UIComponent> out, EntryTitleSettings shown, Font font, int width, String focus) {
		if (!shown.isShow()) return;
		boolean verdict = "Mine or skip".equals(focus);
		space(out);
		EntryTitle.Text example = EntryTitle.example(shown.isVerdict());
		// mine or skip = its line only (player review 12-04)
		EntryTitle.Text text = verdict && shown.isVerdict() ? dimmedBut(example, example.lines().size() - 1) : example;
		drawTitle(out, text, font, width);
	}

	private static void alert(List<UIComponent> out, boolean on, EntryTitle.Text text, Font font, int width) {
		if (!on) return;
		space(out);
		drawTitle(out, text, font, width);
	}

	private static void deployable(List<UIComponent> out, boolean on, TitleSettings titles, Font font, int width) {
		if (!on) return;
		space(out);
		drawTitle(out, DeployableAlert.text(new DeployableAlert.Alert(DeployableAlert.Type.RAN_OUT, "Will-o'-wisp"), titles), font, width);
		drawTitle(out, DeployableAlert.text(new DeployableAlert.Alert(DeployableAlert.Type.NONE, "Will-o'-wisp"), titles), font, width);
	}

	private static void drawTitle(List<UIComponent> out, EntryTitle.Text text, Font font, int width) {
		int pad = 6;
		int height = Math.round(EntryTitleOverlay.height(font, text, TITLE_SIZE)) + 2 * pad;
		float top = (font.lineHeight + 1) * 3 * TITLE_SIZE;
		out.add(new Drawn(width, height, (graphics, x, y) -> {
			graphics.fill(x, y, x + width, y + height, TITLE_BACK);
			EntryTitleOverlay.draw(graphics, font, text, x + width / 2f, y + pad + top, width - 2 * pad, TITLE_SIZE);
		}));
	}

	// grey, but line keep stays as is
	private static EntryTitle.Text dimmedBut(EntryTitle.Text text, int keep) {
		List<String> lines = new ArrayList<>();
		for (int i = 0; i < text.lines().size(); i++) {
			String line = text.lines().get(i);
			lines.add(i == keep ? line : "§8" + ScreenParts.strip(line));
		}
		return new EntryTitle.Text("§8" + ScreenParts.strip(text.title()), lines, text.alpha());
	}

	private static void waypoint(List<UIComponent> out, boolean on, int rgb, Font font) {
		if (!on) return;
		space(out);
		String label = FossilWaypoint.label(23);
		int boxW = 40;
		int boxH = 24;
		int width = Math.max(boxW, font.width(label)) + 4;
		int height = 10 + boxH + 2;
		out.add(new Drawn(width, height, (graphics, x, y) -> {
			int color = 0xFF000000 | rgb;
			graphics.text(font, label, x + (width - font.width(label)) / 2, y, color, true);
			int bx = x + (width - boxW) / 2;
			int by = y + 11;
			graphics.fill(bx, by, bx + boxW, by + boxH, WAYPOINT_FILL | rgb);
			graphics.fill(bx, by, bx + boxW, by + 1, color);
			graphics.fill(bx, by + boxH - 1, bx + boxW, by + boxH, color);
			graphics.fill(bx, by, bx + 1, by + boxH, color);
			graphics.fill(bx + boxW - 1, by, bx + boxW, by + boxH, color);
		}));
	}
}
