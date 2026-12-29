package dev.skysurveyor.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.screen.PerItemScreen;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CoinRuleShots {
	private CoinRuleShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE).withIronman(false))));
		openSettings(context, "Per item");
		click(context, button("Edit"), "Per item Edit");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof PerItemScreen)) throw new AssertionError("Edit didnt open the panel");
		shot(context, "per-item-scale" + scale);
		Finder part = up(label("Mined gems…"), 3);
		if (!has(context, part)) {
			skip("per-item-open-scale" + scale + " (no mined gems)");
			context.setScreen(() -> null);
			return;
		}
		click(context, child(child(part, 0), 0), "fold Mined gems");
		context.waitTicks(5);
		clickChip(context, child(part, 1), 1);
		clickChip(context, child(sibling(part, 1), 1), 2);
		click(context, child(sibling(part, 2), -1), "2nd gem switch");
		click(context, child(up(label("Glossy Gemstones"), 3), -1), "Glossy switch");
		context.waitTicks(5);
		ItemRules rules = context.computeOnClient(mc -> Surveyor.SETTINGS.get().money().rules());
		if (rules.get(ItemRules.part(ShaftValue.Part.MINED)).sell() != ItemRules.Sell.SELL_OFFER || rules.rules().size() != 4
				|| !Boolean.FALSE.equals(rules.get(ItemRules.part(ShaftValue.Part.GLOSSY)).count())) {
			throw new AssertionError("Panel clicks gave " + rules.rules());
		}
		shot(context, "per-item-open-scale" + scale);
		hover(context, child(child(sibling(part, 1), 0), 0), "1st gem name");
		shot(context, "per-item-hover-scale" + scale);
		parkCursor(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(true))));
		context.waitTicks(5);
		shot(context, "per-item-ironman-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(false))));
		context.waitTicks(5);
		if (scale == 2) {
			clickButton(context, "Done");
			context.waitTicks(10);
			shot(context, "settings-per-item-help-scale2");
			click(context, button("Edit"), "Per item Edit");
			context.waitTicks(10);
		}
		clickButton(context, "Reset all");
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().money().rules().isEmpty())) throw new AssertionError("Reset all left rules");
		context.setScreen(() -> null);
	}

	private static void clickChip(ClientGameTestContext context, Finder chips, int i) {
		reveal(context, chips, "chips");
		double[] at = context.computeOnClient(mc -> {
			UIComponent c = need(mc, chips, "chips");
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(c.x() + c.width() * (i + 0.5) / 4) * scale, (c.y() + c.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(3);
	}
}
