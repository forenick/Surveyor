package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

// an ItemStack can't be made before a world is loaded, so icons draw their texture instead
public final class ItemSprite {
	public static final int SIZE = 16;
	public static final ItemSprite EMERALD = item("emerald");
	public static final ItemSprite SPYGLASS = item("spyglass");

	private final Identifier id;

	private ItemSprite(Identifier id) {
		this.id = id;
	}

	public static ItemSprite item(String name) {
		return new ItemSprite(Identifier.withDefaultNamespace("item/" + name));
	}

	// looked up every draw, a resource pack reload replaces the atlas
	public void draw(GuiGraphicsExtractor graphics, int x, int y, int size) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.ITEMS).getSprite(id), x, y, size, size);
	}

	public UIComponent component() {
		FlowLayout box = UIContainers.horizontalFlow(Sizing.fixed(SIZE), Sizing.fixed(SIZE));
		box.surface((graphics, c) -> draw(graphics, c.x(), c.y(), SIZE));
		return box;
	}
}
