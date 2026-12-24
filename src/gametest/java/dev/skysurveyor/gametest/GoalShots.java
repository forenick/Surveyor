package dev.skysurveyor.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.progression.ProgressionList;

import static dev.skysurveyor.gametest.ShotKit.*;

final class GoalShots {
	private GoalShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String top = context.computeOnClient(mc -> Surveyor.PROGRESSION_ROWS.result().list().stream()
				.filter(r -> r.priced() && r.valued().gain() > 0).map(r -> r.name()).findFirst().orElse(null));
		if (top == null) {
			skip("goal-reached-scale" + scale);
			return;
		}
		context.runOnClient(mc -> {
			ProgressionList.Row row = Surveyor.PROGRESSION_ROWS.result().list().getFirst();
			Surveyor.PROGRESSION.setGoal(row.id(), row.tier());
		});
		context.waitTicks(20);
		if (scale == 2) {
			String before = context.computeOnClient(mc -> Surveyor.HUD.layout().toJson());
			context.runOnClient(mc -> {
				HudLayout layout = HudLayout.fromJson(before);
				HudLayout.Box box = new HudLayout.Box();
				box.id = "goal-shot";
				box.title = "Goal";
				box.showElsewhere = true;
				box.anchorX = HudLayout.Anchor.MIDDLE;
				box.anchorY = HudLayout.Anchor.MIDDLE;
				for (HudLayout.ShowAs as : HudLayout.ShowAs.values()) {
					HudLayout.Line line = new HudLayout.Line(HudValue.GOAL);
					line.showAs(as);
					box.lines.add(line);
				}
				box.lines.add(new HudLayout.Line(HudValue.GOAL_LEFT));
				box.lines.add(new HudLayout.Line(HudValue.GOAL_TIME));
				layout.boxes.add(box);
				Surveyor.HUD.setLayout(layout);
			});
			openHudEditor(context);
			context.takeScreenshot("hud-goal-lines-scale2");
			context.setScreen(() -> null);
			context.runOnClient(mc -> Surveyor.HUD.setLayout(HudLayout.fromJson(before)));
			context.waitTicks(5);
		}
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.GOAL_ALERT.show(top, System.currentTimeMillis()));
		context.waitTicks(10);
		context.takeScreenshot("goal-reached-scale" + scale);
		context.runOnClient(mc -> Surveyor.PROGRESSION.clearGoal());
	}
}
