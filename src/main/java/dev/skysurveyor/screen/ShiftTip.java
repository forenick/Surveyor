package dev.skysurveyor.screen;

import java.util.AbstractList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;

// a tooltip that shows more while Shift is held
final class ShiftTip extends AbstractList<ClientTooltipComponent> {
	private final List<ClientTooltipComponent> brief;
	private final List<ClientTooltipComponent> full;

	ShiftTip(List<String> brief, List<String> full) {
		this.brief = TooltipLines.of(brief);
		this.full = TooltipLines.of(full);
	}

	private List<ClientTooltipComponent> now() {
		return Minecraft.getInstance().hasShiftDown() ? full : brief;
	}

	@Override
	public ClientTooltipComponent get(int index) {
		return now().get(index);
	}

	@Override
	public int size() {
		return now().size();
	}
}
