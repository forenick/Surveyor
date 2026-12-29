package dev.skysurveyor.screen;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.NativeImage;
import io.wispforest.owo.ui.base.BaseUIComponent;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;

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
	private static final int TITLE_Y = 6;
	private static final int DARK_TITLE = 0xFF404040;
	private static final int LIGHT_TITLE = 0xFFAAAAAA;
	private static final int BACK = 0xE833363D;
	private static final int SOLID = 0xC0;

	record Slot(int row, int column, Item item, String count, int tint, String name, Supplier<List<String>> tip, Consumer<MouseButtonEvent> click) {
	}

	private final Map<Item, ItemStack> stacks = new HashMap<>();
	private final String title;
	private List<Slot> slots = List.of();
	private String lit;
	private String next;
	private String over;
	private BooleanSupplier packSeesThrough = () -> false;
	private ClientTooltipPositioner tipPlace = ScreenParts.FIT;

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

	void next(String name) {
		next = name;
	}

	// the perk under the mouse
	String over() {
		return over;
	}

	// a dark back and a light title, for a pack whose chest lets the world through
	void seeThrough(BooleanSupplier pack) {
		packSeesThrough = pack;
	}

	// what stands right of the chest stays readable
	void tipsLeft() {
		tipPlace = (screenW, screenH, mouseX, mouseY, w, h) -> {
			int left = ScreenParts.clamp(x - 2 * ScreenParts.TIP_MARGIN - w, w, screenW);
			boolean clear = left + w + ScreenParts.TIP_MARGIN <= mouseX - SLOT;
			int top = clear ? mouseY - 12 : mouseY + SLOT + h <= screenH - ScreenParts.TIP_MARGIN ? mouseY + SLOT : mouseY - SLOT - h;
			return new Vector2i(left, ScreenParts.clamp(top, h, screenH));
		};
	}

	// reads the pack's picture, so never on the render thread
	static boolean packSeesThrough() {
		Optional<Resource> chest = Minecraft.getInstance().getResourceManager().getResource(TEXTURE);
		if (chest.isEmpty()) return false;
		try (InputStream in = chest.get().open(); NativeImage image = NativeImage.read(in)) {
			return ARGB.alpha(image.getPixel(WIDTH / 2 * image.getWidth() / 256, TITLE_Y * image.getHeight() / 256)) < SOLID;
		} catch (IOException e) {
			return false;
		}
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
		boolean seeThrough = packSeesThrough.getAsBoolean();
		if (seeThrough) graphics.fill(x, y, x + width, y + height, BACK);
		background(graphics);
		graphics.text(font, title, x + 8, y + TITLE_Y, seeThrough ? LIGHT_TITLE : DARK_TITLE, false);
		Slot hovered = isInBoundingBox(mouseX, mouseY) ? at(mouseX - x, mouseY - y) : null;
		over = hovered == null ? null : hovered.name();
		for (Slot s : slots) {
			int left = x + LEFT + 1 + s.column() * SLOT;
			int top = y + TOP + 1 + s.row() * SLOT;
			boolean light = s == hovered || lit != null && lit.equals(s.name());
			if (s.tint() != 0) graphics.fill(left, top, left + 16, top + 16, s.tint());
			if (light) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HIGHLIGHT_BACK, left - 4, top - 4, 24, 24);
			ItemStack stack = stacks.computeIfAbsent(s.item(), ItemIcons::of);
			graphics.fakeItem(stack, left, top);
			if (s.count() != null) graphics.itemDecorations(font, stack, left, top, s.count());
			if (light) graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HIGHLIGHT_FRONT, left - 4, top - 4, 24, 24);
			if (next != null && next.equals(s.name())) graphics.drawRectOutline(left - 1, top - 1, 18, 18, 0xFF000000 | ScreenLook.onRgb());
		}
	}

	private void background(GuiGraphicsExtractor graphics) {
		int rows = (height - TOP - BOTTOM) / SLOT;
		int last = rows - 1;
		// a pack can frame the whole grid, so the picture's last row has the bottom edge and only fits at the end
		int first = Math.min(last, TEXTURE_ROWS - 1);
		piece(graphics, 0, TOP + first * SLOT, 0);
		for (int row = first; row < last; row++) piece(graphics, TOP + row * SLOT, SLOT, TOP + SLOT);
		piece(graphics, TOP + last * SLOT, SLOT, TOP + (TEXTURE_ROWS - 1) * SLOT);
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
		McCompat.tooltip(graphics, Minecraft.getInstance().font, ScreenParts.tips(lines), mouseX, mouseY, tipPlace);
	}

	@Override
	public boolean onMouseDown(MouseButtonEvent event, boolean doubled) {
		Slot s = at(event.x(), event.y());
		if (s == null || s.click() == null) return super.onMouseDown(event, doubled);
		Guard.run("hotm plan click", () -> s.click().accept(event));
		return true;
	}
}
