package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.screen.SellPanel.View;
import dev.skysurveyor.sell.PanelLayout;
import dev.skysurveyor.sell.SellAdvice;
import dev.skysurveyor.sell.SellGo;
import dev.skysurveyor.sell.SellPlan;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Row;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Format;

// draws the open Sell plan once, a new one every frame
final class SellPaint {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GOLD = 0xFFFFAA00;
	private static final int FOCUS = 0x30FFFFFF;
	private static final int DIM = 0xA6131313;
	private static final int SWITCH_GAP = 4;
	private static final int GREEN = 0xFF55FF55;
	private static ItemIcons icons;
	private static ItemStack sacksIcon;

	private final GuiGraphicsExtractor g;
	private final Font font;
	private final PanelLayout layout;
	private final int mouseX;
	private final int mouseY;
	private final List<SellGo.Go> links = new ArrayList<>();
	private List<SellAdvice.Tip> tip;

	record Look(Row focus, boolean shop, SellAdvice.Step step, String foot, SellGo.Go go) {
	}

	SellPaint(GuiGraphicsExtractor g, Font font, PanelLayout layout, int mouseX, int mouseY) {
		this.g = g;
		this.font = font;
		this.layout = layout;
		this.mouseX = mouseX;
		this.mouseY = mouseY;
	}

	// what a click on each row opens
	List<SellGo.Go> links() {
		return links;
	}

	List<SellAdvice.Tip> tip() {
		return tip;
	}

	static void toggle(GuiGraphicsExtractor g, PanelLayout.Box b, boolean on, int mouseX, int mouseY) {
		sprite(g, b, on, mouseX, mouseY);
		ItemSprite.SPYGLASS.draw(g, b.x() + 2, b.y() + 2, 16);
	}

	static int switchWidth(Font font, String text) {
		return font.width(text) + SWITCH_GAP + Switch.TRACK_WIDTH;
	}

	void paint(View view, MoneySettings money, Look look) {
		PanelLayout.Box box = layout.panel();
		int x = box.x();
		int right = box.x() + box.w() - layout.pad();
		Parts.panelOnHud(g, x, box.y(), box.w(), box.h());
		PanelLayout.Box toggle = layout.toggle();
		boolean buttonLeft = toggle.x() == x;
		toggle(g, toggle, true, mouseX, mouseY);
		int headY = box.y() + (toggle.h() - 8) / 2;
		Plan plan = view.plan();
		String total = Math.round(plan.total()) > 0 ? Coins.format(plan.total()) : "";
		g.text(font, total, (buttonLeft ? right : toggle.x() - layout.pad()) - font.width(total), headY, GOLD, true);
		g.text(font, "Sell plan", buttonLeft ? x + toggle.w() + layout.pad() : x + layout.pad(), headY, WHITE, true);
		if (Math.round(plan.gain()) > 0) total(plan.gain());
		onOff(layout.npc(), "NPC", money.npcOn());
		onOff(layout.offer(), "Offer", money.offerOn());
		if (!view.priced()) {
			g.text(font, ScreenParts.clip(font, "§7No Bazaar prices yet", box.w() - 2 * layout.pad()), x + layout.pad(), layout.rowsY() + 5, WHITE, true);
			return;
		}
		if (look.step().kind() == SellAdvice.Kind.DONE) {
			g.text(font, "§7" + look.step().text(), x + layout.pad(), layout.rowsY() + 5, WHITE, true);
			return;
		}
		rows(plan, look);
		foot(look);
	}

	private void total(double coins) {
		int x = layout.panel().x() + layout.pad();
		int room = layout.npc().x() - x - layout.pad();
		BigText.draw(g, font, "§a" + Coins.signed(coins), x, layout.gainY(), room);
		if (new PanelLayout.Box(x, layout.gainY(), room, PanelLayout.GAIN).contains(mouseX, mouseY)) tip = List.of(new SellAdvice.Tip("More than Sell Sacks Now", null));
	}

	private void onOff(PanelLayout.Box b, String text, boolean on) {
		g.text(font, text, b.x(), b.y() + (b.h() - 8) / 2, WHITE, true);
		Switch.track(g, b.x() + b.w() - Switch.TRACK_WIDTH, b.y() + (b.h() - Switch.TRACK_HEIGHT) / 2, on, b.contains(mouseX, mouseY));
	}

	private void strip(int y) {
		PanelLayout.Box box = layout.panel();
		Parts.row(g, box.x() + layout.pad() / 2, y, box.w() - layout.pad() / 2 * 2, PanelLayout.ROW);
	}

	private void light(int y, int colour) {
		PanelLayout.Box box = layout.panel();
		g.fill(box.x() + layout.pad() / 2, y, box.x() + box.w() - layout.pad() / 2, y + PanelLayout.ROW, colour);
	}

	private static void sprite(GuiGraphicsExtractor g, PanelLayout.Box b, boolean on, int mouseX, int mouseY) {
		g.blitSprite(RenderPipelines.GUI_TEXTURED, PackButton.SPRITES.get(on, b.contains(mouseX, mouseY)), b.x(), b.y(), b.w(), b.h());
	}

	private void rows(Plan plan, Look look) {
		if (icons == null) icons = new ItemIcons();
		List<Row> rows = plan.rows();
		int room = layout.rows();
		if (room <= 0) return;
		int gems = rows.size() + 1 > room ? Math.max(0, room - 2) : rows.size();
		int x = layout.panel().x();
		int w = layout.panel().w();
		int left = x + layout.pad();
		int gainRight = x + w - layout.pad();
		double more = 0;
		for (int i = gems; i < rows.size(); i++) more += rows.get(i).gain();
		double biggest = more;
		for (Row row : rows) biggest = Math.max(biggest, row.gain());
		boolean millions = biggest >= 999_950;
		int gainColumn = font.width(gain(more, millions));
		int wayColumn = 0;
		for (int i = 0; i < gems; i++) {
			gainColumn = Math.max(gainColumn, font.width(gain(rows.get(i).gain(), millions)));
			wayColumn = Math.max(wayColumn, font.width(way(rows.get(i).best().way())));
		}
		int gap = layout.narrow() ? 3 : 6;
		int wayRight = gainRight - gainColumn - gap;
		int nameX = left + 20;
		int nameRoom = wayRight - wayColumn - gap - nameX;
		Columns columns = new Columns(left, nameX, nameRoom, wayRight, gainRight, millions);
		int y = layout.rowsY();
		int pointed = layout.row(mouseX, mouseY);
		for (int i = 0; i < gems; i++, y += PanelLayout.ROW) {
			SellGo.Go link = look.shop() ? null : SellGo.row(rows.get(i));
			links.add(link);
			row(columns, rows.get(i), y, look, link, pointed == i);
		}
		if (gems < rows.size() && room >= 2) {
			strip(y);
			if (pointed == gems) {
				light(y, HoverFlow.ROW);
				tip = SellAdvice.moreTip(rows.subList(gems, rows.size()));
			}
			g.text(font, "§7" + (rows.size() - gems) + " more", nameX, y + 5, WHITE, true);
			String gain = gain(more, millions);
			g.text(font, gain, gainRight - font.width(gain), y + 5, GREEN, true);
			y += PanelLayout.ROW;
		}
		strip(y);
		if (sacksIcon == null) sacksIcon = new ItemStack(Items.CAULDRON);
		g.item(sacksIcon, left, y + 1);
		g.text(font, "§7Left in sacks", left + 20, y + 5, WHITE, true);
		String sacks = Coins.format(plan.sacksAfter());
		g.text(font, sacks, gainRight - font.width(sacks), y + 5, 0xFFAAAAAA, true);
	}

	private record Columns(int icon, int name, int nameRoom, int wayRight, int gainRight, boolean millions) {
	}

	private void row(Columns at, Row row, int y, Look look, SellGo.Go link, boolean over) {
		strip(y);
		if (row == look.focus() || over) light(y, row == look.focus() ? FOCUS : HoverFlow.ROW);
		if (over) {
			tip = new ArrayList<>(SellAdvice.rowTip(row));
			if (link != null) {
				tip.add(SellAdvice.Tip.GAP);
				tip.add(new SellAdvice.Tip("§eClick to view recipe!", null));
			}
		}
		ItemStack stack = icons.stack(row.best().item());
		g.item(stack, at.icon(), y + 1);
		g.itemDecorations(font, stack, at.icon(), y + 1, Coins.whole(row.best().count()));
		String way = way(row.best().way());
		g.text(font, "§7" + way, at.wayRight() - font.width(way), y + 5, WHITE, true);
		String gain = gain(row.gain(), at.millions());
		g.text(font, gain, at.gainRight() - font.width(gain), y + 5, GREEN, true);
		g.text(font, ScreenParts.clip(font, name(row, layout.narrow()), at.nameRoom()), at.name(), y + 5, WHITE, true);
		if (look.shop() && row.best().way() != SellPlan.Way.NPC) light(y, DIM);
	}

	private void foot(Look look) {
		int x = layout.panel().x() + layout.pad();
		int width = layout.panel().w() - 2 * layout.pad();
		g.text(font, "§7Next", x, layout.nextY(), WHITE, true);
		g.fill(x + font.width("Next") + 5, layout.nextY() + 4, x + width, layout.nextY() + 5, Parts.LINE);
		PanelLayout.Box big = layout.go();
		if (look.go() != null && big != null) {
			sprite(g, big, true, mouseX, mouseY);
			String text = label(look.go(), big.w() - 8);
			g.text(font, text, big.x() + (big.w() - font.width(text) + 1) / 2, big.y() + (big.h() - 8) / 2, WHITE, true);
			g.outline(big.x() - 1, big.y() - 1, big.w() + 2, big.h() + 2, GREEN);
		}
		SellAdvice.Step next = look.step();
		String on = ScreenLook.on();
		String line = look.foot() != null ? on + look.foot()
				: next.kind() == SellAdvice.Kind.SELL_HERE ? on + "Sell the §a" + next.count() + " green" + on + " here" : on + next.text();
		if (font.width(line) > width) line = on + (look.foot() == null ? next.shortText() : look.foot().split(", then ")[0]);
		if (font.width(line) > width) line = line.replace("Enchanted ", "Ench. ");
		if (font.width(line) > width) line = line.replace("Ench. ", "");
		g.text(font, ScreenParts.clip(font, line, width), x, layout.nextY() + PanelLayout.STEP, WHITE, true);
	}

	private String label(SellGo.Go go, int width) {
		for (String text : List.of("Open " + go.place(), go.place(), go.gem())) {
			if (!text.isEmpty() && font.width(text) <= width) return text;
		}
		return ScreenParts.clip(font, go.place(), width);
	}

	private static String name(Row row, boolean narrow) {
		ItemNames names = ItemNames.current();
		if (!row.tiered()) return narrow ? names.styled(row.gem()).replace("Enchanted ", "") : names.styled(row.gem());
		String item = row.best().item();
		String plain = SellAdvice.shortName(item);
		if (!narrow) return SellAdvice.shortName(names.styled(item));
		int space = plain.indexOf(' ');
		return "§" + names.color(item) + (space < 0 ? plain : plain.substring(space + 1));
	}

	private static String gain(double coins, boolean millions) {
		return millions ? "+" + Format.decimal(coins / 1e6) + "M" : Coins.signed(coins);
	}

	private static String way(SellPlan.Way way) {
		return switch (way) {
			case NPC -> "NPC";
			case INSTA -> "Insta";
			case OFFER -> "Offer";
			case SACKS -> "";
		};
	}
}
