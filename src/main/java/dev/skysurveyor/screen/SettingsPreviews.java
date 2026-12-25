package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.ability.BoostHold;
import dev.skysurveyor.ability.LiveAbility;
import dev.skysurveyor.cosmetics.LiveCosmetics;
import dev.skysurveyor.cosmetics.Look;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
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
import dev.skysurveyor.looks.XmasPaint;
import dev.skysurveyor.settings.EntryTitleSettings;
import dev.skysurveyor.settings.LooksSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList.Preview;
import dev.skysurveyor.settings.SummarySettings;
import dev.skysurveyor.settings.TitleSettings;
import dev.skysurveyor.util.Guard;

final class SettingsPreviews {
	private static final float TITLE_SIZE = 0.5f;
	private static final int CHAT_BACK = 0x60000000;
	private static final int TITLE_BACK = 0x40000000;
	private static final int WAYPOINT_FILL = 0x30000000;

	interface Painter {
		void paint(OwoUIGraphics graphics, int x, int y);
	}

	private static final int BACKGROUND_HEIGHT = 56;
	private static final int TAG_LINE = 10;
	private static final int WEAR_HEIGHT = 130;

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

	static List<UIComponent> of(Preview preview, Settings settings, Font font, int width, String focus) {
		List<UIComponent> out = new ArrayList<>();
		switch (preview) {
			case TOAST -> toast(out, settings.summary(), font, width);
			case TITLE -> title(out, settings.entryTitle(), font, width, focus);
			case WAYPOINT -> waypoint(out, settings.waypoints().isFossil(), settings.waypoints().colorRgb(), FossilWaypoint.label(23), 40, 24, font);
			case CORPSE -> waypoint(out, settings.waypoints().isCorpse(), settings.waypoints().corpseRgb(), "Corpse 14m", 12, 30, font);
			case PITY -> alert(out, settings.mining().isPityAlert(), settings.titles().text(AlertText.PITY, null), font, width);
			case EFFECT -> alert(out, settings.mining().isEffectAlert(),
					RanOutAlert.text(List.of(Consumable.PRISTINE_POTATO), settings.titles()), font, width);
			case DEPLOYABLE -> deployable(out, settings.mining().isDeployableAlert(), settings.titles(), font, width);
			case HOLD -> alert(out, settings.mining().isHoldBoostAlert(), BoostHold.text(null, settings.titles()), font, width);
			case SWAP -> alert(out, settings.mining().isSwapDrillAlert(),
					settings.titles().text(AlertText.SWAP_DRILL, Integer.toString(settings.mining().swapDrillCold())), font, width);
			case GOAL -> alert(out, settings.mining().isGoalAlert(), settings.titles().text(AlertText.GOAL, "Perfect Topaz"), font, width);
			case COOLDOWN -> {
				if (!settings.mining().isCooldownAlert()) break;
				space(out);
				drawTitle(out, settings.titles().text(AlertText.COOLDOWN_WAIT, "12s"), font, width);
				drawTitle(out, settings.titles().text(AlertText.COOLDOWN_OVER, null), font, width);
			}
			case LEVEL_UP -> alert(out, settings.mining().isLevelUpAlert(), settings.titles().text(AlertText.LEVEL_UP, "84"), font, width);
			case COUNTDOWN -> alert(out, settings.mining().isCountdownAlert(),
					LiveAbility.countText(settings.mining().countdownSeconds(), settings.titles()), font, width);
			case BACKGROUND -> background(out, settings.looks(), font, width);
			case LOOKS -> looks(out, settings.looks(), font, width);
			case READY -> alert(out, settings.mining().isReadyAlert(),
					LiveAbility.readyText("Mining Speed Boost", settings.titles()), font, width);
			case NAMETAG -> {
				if (!settings.cosmetics().look().equals(Look.NONE)) nametag(out, settings.cosmetics().look(), font, width);
				status(out, Surveyor.COSMETICS::lookStatus, font, width);
			}
			case WEAR -> {
				space(out);
				int wide = Math.min(width, ShaftPicture.WIDE);
				out.add(new Drawn(wide, WEAR_HEIGHT, (graphics, x, y) -> {
					ShaftPicture.paint(graphics, "sapphire", x, y, wide, WEAR_HEIGHT);
					Surveyor.WEAR.preview(graphics, x, y, wide, WEAR_HEIGHT);
				}));
			}
			case SERVER -> status(out, Surveyor.COSMETICS::deleteStatus, font, width);
			case PORTAL -> {
				if (!settings.portal().isShow()) break;
				space(out);
				out.add(PortalPreview.of(settings.portal(), font, width, width / 2));
			}
		}
		return out;
	}

	// a panel and a HUD box over a shaft with bright ice, the worst that can be behind them
	private static void background(List<UIComponent> out, LooksSettings looks, Font font, int width) {
		space(out);
		int wide = Math.min(width, ShaftPicture.WIDE);
		out.add(new Drawn(wide, BACKGROUND_HEIGHT, (graphics, x, y) -> {
			ShaftPicture.paint(graphics, "sapphire", x, y, wide, BACKGROUND_HEIGHT);
			int half = wide / 2;
			graphics.fill(x + 6, y + 6, x + half - 2, y + BACKGROUND_HEIGHT - 6, looks.panelColour());
			graphics.text(font, "§" + looks.highlight().code + "Sessions", x + 11, y + 11, 0xFFFFFFFF, true);
			graphics.text(font, "§7Coins", x + 11, y + 23, 0xFFFFFFFF, true);
			graphics.text(font, "§6+39.2M", x + 11, y + 35, 0xFFFFFFFF, true);
			graphics.fill(x + half + 2, y + 6, x + wide - 6, y + 32, looks.boxColour());
			graphics.text(font, "§7Shafts: §f8", x + half + 5, y + 9, 0xFFFFFFFF, true);
			graphics.text(font, "§7Spawn: §f1m 32s", x + half + 5, y + 20, 0xFFFFFFFF, true);
		}));
	}

	private static void nametag(List<UIComponent> out, Look look, Font font, int width) {
		space(out);
		User user = Minecraft.getInstance().getUser();
		Component name = CardScreen.nameTag(user.getName(), Surveyor.ownRank(user.getProfileId()), Surveyor.BADGES.list().byUuid(user.getProfileId()), null);
		int above = look.plate().above();
		out.add(new Drawn(width, 2 * TAG_LINE + 2 + 2 * above, (graphics, x, y) -> {
			int middle = x + width / 2;
			int line = y + 1 + TAG_LINE + above;
			if (look.plate() == Plate.NONE) tagLine(graphics, font, name, middle, line);
			else {
				int left = middle - font.width(name) / 2;
				Surveyor.COSMETICS.drawPlate(graphics, look.plate(), font.width(name), left, line);
				graphics.text(font, name, left, line, 0xFFFFFFFF, false);
			}
			if (look.title() != Title.NONE) tagLine(graphics, font, LiveCosmetics.line(look.title()), middle, line - TAG_LINE - above);
		}));
	}

	private static void tagLine(OwoUIGraphics graphics, Font font, Component text, int middle, int y) {
		int wide = font.width(text);
		int left = middle - wide / 2;
		graphics.fill(left - 1, y - 1, left + wide, y + 9, TITLE_BACK);
		graphics.text(font, text, left, y, 0xFFFFFFFF, false);
	}

	// read every frame, the answer comes from another thread
	private static void status(List<UIComponent> out, Supplier<String> status, Font font, int width) {
		space(out);
		out.add(new Drawn(width, 10, (graphics, x, y) -> {
			String now = status.get();
			if (now != null) graphics.text(font, now, x, y + 1, 0xFFFFFFFF, true);
		}));
	}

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
		drawTitle(out, EntryTitleOverlay.example(shown, verdict && shown.isVerdict()), font, width);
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

	private static void waypoint(List<UIComponent> out, boolean on, int rgb, String label, int boxW, int boxH, Font font) {
		if (!on) return;
		space(out);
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

	private static final String[][] LOOK_ROWS = { { "§eSession", "§fShafts: §f8", "§fShafts/h: §f9.6" },
			{ "§eSession profit", "§fTotal: §639.2M", "§fPer hour: §646.9M" } };

	private static void looks(List<UIComponent> out, LooksSettings looks, Font font, int width) {
		boolean on = looks.look() != LooksSettings.Look.OFF && looks.isHud();
		int[][] rects = new int[2][];
		int[][] rooms = new int[2][];
		int y = on ? 20 : 4;
		int widest = 0;
		for (int i = 0; i < 2; i++) {
			int[] room = on ? XmasPaint.room(looks.style()) : new int[4];
			int tw = 0;
			for (String row : LOOK_ROWS[i]) tw = Math.max(tw, font.width(row));
			int w = tw + 6 + room[0] + room[2];
			int h = LOOK_ROWS[i].length * 10 - 1 + 6 + room[1] + room[3];
			rects[i] = new int[] { 8, y, w, h };
			rooms[i] = room;
			y += h + 4;
			widest = Math.max(widest, w);
		}
		int height = y + 6;
		space(out);
		out.add(new Drawn(Math.min(width, widest + 16), height, (graphics, x, top) -> {
			int[][] at = new int[2][];
			for (int i = 0; i < 2; i++) at[i] = new int[] { x + rects[i][0], top + rects[i][1], rects[i][2], rects[i][3] };
			if (on) Guard.run("looks preview", () -> Surveyor.LOOKS.preview(graphics, looks, at));
			for (int i = 0; i < 2; i++) {
				if (!on) graphics.fill(at[i][0], at[i][1], at[i][0] + at[i][2], at[i][1] + at[i][3], looks.boxColour());
				for (int r = 0; r < LOOK_ROWS[i].length; r++) {
					graphics.text(font, LOOK_ROWS[i][r], at[i][0] + rooms[i][0] + 3, at[i][1] + rooms[i][1] + 3 + r * 10, 0xFFFFFFFF, true);
				}
			}
		}));
	}
}
