package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

// plain sprite from the items atlas, no ItemStack (title screen)
public final class ItemSprite {
	public static final int SIZE = 16;
	public static final Identifier CLOCK = item("clock_00");
	public static final Identifier XP_BOTTLE = item("experience_bottle");
	public static final Identifier COMPARATOR = item("comparator");
	public static final Identifier REPEATER = item("repeater");
	public static final Identifier ITEM_FRAME = item("item_frame");

	private ItemSprite() {
	}

	public static Identifier item(String name) {
		return Identifier.withDefaultNamespace("item/" + name);
	}

	// looked up per draw, a pack reload swaps the atlas. unknown id = missing texture
	public static void draw(GuiGraphicsExtractor graphics, Identifier id, int x, int y, int size) {
		TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS).getSprite(id);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, size, size);
	}

	public static UIComponent component(Identifier id) {
		FlowLayout box = UIContainers.horizontalFlow(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
		box.surface((graphics, c) -> draw(graphics, id, c.x(), c.y(), SIZE));
		return box;
	}
}
