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
		BAZAAR, OFFER_PRICE, OFFER_CONFIRM, RECIPE, SHOP, SACKS, GEM_SACK;

		private boolean inBazaar() {
			return this == BAZAAR || this == OFFER_PRICE || this == OFFER_CONFIRM;
		}
	}

	public enum Menu {
		SACKS("sacks"), BAZAAR("bazaar"), BOOSTER_COOKIE("boostercookie"), RECIPE("viewrecipe");

		private final String command;

		Menu(String command) {
			this.command = command;
		}
	}

	public enum Mark {
		GEM_SACK, SELL_INVENTORY, SELL_SACKS, MANAGE_ORDERS, ITEM, CREATE_OFFER, BEST_OFFER, SUBMIT_OFFER, SELL_INSTANTLY;

		// false = the menu that has it comes after a click here, so no button to go there
		public boolean opens() {
			return this == GEM_SACK || this == SELL_INVENTORY || this == SELL_SACKS || this == MANAGE_ORDERS;
		}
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
			case SELL_INVENTORY, SELL_SACKS, SELL_OFFER, CLAIM, SELL_INSTANTLY -> here != null && here.inBazaar() ? null : Go.of(Menu.BAZAAR, null);
			case FREE_SLOTS, SELL_HERE, DONE -> null;
		};
	}

	public static Go row(Row row) {
		if (!row.tiered()) return null;
		boolean done = row.best().crafts().isEmpty() || row.flawless() && row.toCraft() <= 0;
		String item = done ? row.best().item() : row.best().crafts().getFirst().item();
		return Go.of(Menu.RECIPE, SellAdvice.id(item));
	}

	// page = the item the open menu is about, null when it isn't about one
	public static Mark mark(Step step, Where here, String page) {
		boolean same = page != null && page.equals(step.item());
		if (here == Where.SACKS) return step.kind() == Kind.OPEN_SACK ? Mark.GEM_SACK : null;
		if (here == Where.OFFER_PRICE || here == Where.OFFER_CONFIRM) {
			if (step.kind() != Kind.SELL_OFFER || !same) return null;
			return here == Where.OFFER_PRICE ? Mark.BEST_OFFER : Mark.SUBMIT_OFFER;
		}
		if (here != Where.BAZAAR) return null;
		return switch (step.kind()) {
			case SELL_INVENTORY -> Mark.SELL_INVENTORY;
			case SELL_SACKS -> Mark.SELL_SACKS;
			case CLAIM -> Mark.MANAGE_ORDERS;
			// a click on an item in your inventory opens its page from anywhere in the Bazaar
			case SELL_OFFER -> same ? Mark.CREATE_OFFER : Mark.ITEM;
			case SELL_INSTANTLY -> same ? Mark.SELL_INSTANTLY : Mark.ITEM;
			default -> null;
		};
	}
}
