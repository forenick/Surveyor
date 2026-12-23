package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;

final class HotmChest extends BaseUIComponent {
	static final int WIDTH = 176;
	private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
	private static final Identifier HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/slot_highlight_back");
	private static final Identifier HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/slot_highlight_front");
	private static final int SLOT = 18;
	private static final int LEFT = 7;
	private static final int TOP = 17;
	private static final int BOTTOM = 7;
	private static final int TEXTURE_BOTTOM = 215;
	private static final int TEXTURE_ROWS = 6;
	private static final int COLUMNS = 9;

	record Slot(int row, int column, Item item, String count, int tint, String name, Supplier<List<String>> tip, Consumer<MouseButtonEvent> click) {
	}

	private final Map<Item, ItemStack> stacks = new HashMap<>();
	private final String title;
	private List<Slot> slots = List.of();
	private String lit;

	HotmChest(String title) {
		this.title = title;
		horizontalSizing(Sizing.fixed(WIDTH));
	}

	static int height(int rows) {
		return TOP + rows * SLOT + BOTTOM;
	}

	void slots(List<Slot> list) {
		slots = List.copyOf(list);
	}

	void light(String name) {
		lit = name;
	}

	private Slot at(double left, double top) {
		if (left < LEFT || top < TOP) return null;
		int column = (int) (left - LEFT) / SLOT;
		int row = (int) (top - TOP) / SLOT;
		return slots.stream().filter(s -> s.row() == row && s.column() == column).findFirst().orElse(null);
	}

	@Override
	public void draw(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		Font font = Minecraft.getInstance().font;
		background(graphics);
		graphics.text(font, title, x + 8, y + 6, 0xFF404040, false);
		Slot hovered = isInBoundingBox(mouseX, mouseY) ? at(mouseX - x, mouseY - y) : null;
		for (Slot s : slots) {
			int left = x + LEFT + 1 + s.column() * SLOT;
			int top = y + TOP + 1 + s.row() * SLOT;
			boolean light = s == hovered || lit != null && lit.equals(s.name());
			if (s.tint() != 0) graphics.fill(left, top, left + 16, top + 16, s.tint());
			if (light) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HIGHLIGHT_BACK, left - 4, top - 4, 24, 24);
			ItemStack stack = stacks.computeIfAbsent(s.item(), ItemStack::new);
			graphics.fakeItem(stack, left, top);
			if (s.count() != null) graphics.itemDecorations(font, stack, left, top, s.count());
			if (light) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HIGHLIGHT_FRONT, left - 4, top - 4, 24, 24);
		}
	}

	private void background(GuiGraphicsExtractor graphics) {
		int rows = (height - TOP - BOTTOM) / SLOT;
		int first = Math.min(rows, TEXTURE_ROWS);
		piece(graphics, 0, TOP + first * SLOT, 0);
		for (int row = first; row < rows; row++) piece(graphics, TOP + row * SLOT, SLOT, TOP + SLOT);
		piece(graphics, TOP + rows * SLOT, BOTTOM, TEXTURE_BOTTOM);
	}

	private void piece(GuiGraphicsExtractor graphics, int at, int high, int from) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y + at, 0, from, WIDTH, high, 256, 256);
	}

	@Override
	public boolean shouldDrawTooltip(double mouseX, double mouseY) {
		Slot s = isInBoundingBox(mouseX, mouseY) ? at(mouseX - x, mouseY - y) : null;
		return s != null && s.tip() != null;
	}

	@Override
	public void drawTooltip(OwoUIGraphics graphics, int mouseX, int mouseY, float partialTicks, float delta) {
		if (!shouldDrawTooltip(mouseX, mouseY)) return;
		List<Component> lines = new ArrayList<>();
		for (String line : at(mouseX - x, mouseY - y).tip().get()) lines.add(Component.literal(line));
		McCompat.tooltip(graphics, Minecraft.getInstance().font, ScreenParts.tips(lines), mouseX, mouseY, ScreenParts.FIT);
	}

	@Override
	public boolean onMouseDown(MouseButtonEvent event, boolean doubled) {
		Slot s = at(event.x(), event.y());
		if (s == null || s.click() == null) return super.onMouseDown(event, doubled);
		Guard.run("hotm plan click", () -> s.click().accept(event));
		return true;
	}
}
