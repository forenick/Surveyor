package dev.skysurveyor.sell;

import java.util.Locale;
import java.util.regex.Pattern;

import dev.skysurveyor.sell.SellAdvice.Kind;
import dev.skysurveyor.sell.SellAdvice.Step;
import dev.skysurveyor.sell.SellPlan.Plan;
import dev.skysurveyor.sell.SellPlan.Row;

public final class SellGo {
	private static final Pattern GEM_ID = Pattern.compile("^(?:ROUGH|FLAWED|FINE|FLAWLESS|PERFECT)_[A-Z]+_GEM$");

	public enum Where {
		BAZAAR, RECIPE, SHOP, SACKS, GEM_SACK
	}

	public enum Menu {
		SACKS("sacks"), BAZAAR("bazaar"), BOOSTER_COOKIE("boostercookie"), RECIPE("viewrecipe");

		private final String command;

		Menu(String command) {
			this.command = command;
		}
	}

	public enum Mark {
		GEM_SACK, SELL_INVENTORY, SELL_SACKS, MANAGE_ORDERS
	}

	public record Go(Menu menu, String id) {
		public static Go of(Menu menu, String id) {
			if (menu == Menu.RECIPE) return id != null && GEM_ID.matcher(id).matches() ? new Go(menu, id) : null;
			return new Go(menu, null);
		}

		public String command() {
			return id == null ? menu.command : menu.command + " " + id;
		}

		public String place() {
			return switch (menu) {
				case SACKS -> "Sacks";
				case BAZAAR -> "Bazaar";
				case BOOSTER_COOKIE -> "NPC sell menu";
				case RECIPE -> gem() + " recipe";
			};
		}

		public String gem() {
			if (id == null) return "";
			StringBuilder name = new StringBuilder();
			for (String part : id.substring(0, id.length() - "_GEM".length()).split("_")) {
				name.append(name.isEmpty() ? "" : " ").append(part.charAt(0)).append(part.substring(1).toLowerCase(Locale.ROOT));
			}
			return name.toString();
		}
	}

	public static Go go(Plan plan, Step step, Where here, String recipePage) {
		return switch (step.kind()) {
			case OPEN_SACK, TAKE_OUT -> here == Where.SACKS || here == Where.GEM_SACK ? null : Go.of(Menu.SACKS, null);
			case SUPERCRAFT, CRAFT_IN_SACKS -> {
				Row row = SellAdvice.craftFirst(plan, step.kind() == Kind.SUPERCRAFT, here == Where.RECIPE ? recipePage : null);
				String item = row == null ? null : row.best().crafts().getFirst().item();
				if (item == null || here == Where.RECIPE && item.equals(recipePage)) yield null;
				yield Go.of(Menu.RECIPE, SellAdvice.id(item));
			}
			case SELL_NPC -> here == Where.SHOP ? null : Go.of(Menu.BOOSTER_COOKIE, null);
			case SELL_INVENTORY, SELL_SACKS, SELL_OFFER, CLAIM, SELL_INSTANTLY -> here == Where.BAZAAR ? null : Go.of(Menu.BAZAAR, null);
			case FREE_SLOTS, SELL_HERE, DONE -> null;
		};
	}

	public static Go row(Row row) {
		if (!row.tiered()) return null;
		boolean done = row.best().crafts().isEmpty() || row.flawless() && row.toCraft() <= 0;
		String item = done ? row.best().item() : row.best().crafts().getFirst().item();
		return Go.of(Menu.RECIPE, SellAdvice.id(item));
	}

	public static Mark mark(Step step, Where here) {
		if (here == Where.SACKS) return step.kind() == Kind.OPEN_SACK ? Mark.GEM_SACK : null;
		if (here != Where.BAZAAR) return null;
		return switch (step.kind()) {
			case SELL_INVENTORY -> Mark.SELL_INVENTORY;
			case SELL_SACKS -> Mark.SELL_SACKS;
			case CLAIM -> Mark.MANAGE_ORDERS;
			default -> null;
		};
	}
}
