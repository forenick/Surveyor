package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.CorpseCount;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.journal.Picked;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.SavedPrices;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.review.SessionReview.NotEnough;
import dev.skysurveyor.review.SessionReview.Reviewed;
import dev.skysurveyor.settings.JournalLayout;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.ScreenParts.label;

// an open session: its shafts, and in the answer all of it or the shaft that was clicked
final class SessionPage implements Page, ShaftList.Host {
	private static final int NAME_ROOM = 160;
	private static final int NARROW_NAME_ROOM = 110;
	private static final int SWITCH_ROW = 14;
	// the answer and the corpses already show these
	private static final Set<String> SHOWN_ELSEWHERE = Set.of("length", "shafts", "coins", "coinRate", "corpses", "lapis");

	private final PageHost host;
	private final JournalData data;
	private final SessionsPage sessions;
	private final Runnable close;
	private final String back;
	private final ItemIcons icons = new ItemIcons();
	private final Font font = Minecraft.getInstance().font;
	private final Picked<Long> picked = new Picked<>();
	private final ShaftList list;
	private final LayoutCard layout;
	private final ReviewBlock block;
	private long id;
	private Long open; // when the clicked shaft was entered, null = the whole session
	private JournalLayout builtLayout;
	private int builtReviews;

	SessionPage(PageHost host, JournalData data, SessionsPage sessions, long id, String back, Runnable close) {
		this.host = host;
		this.data = data;
		this.sessions = sessions;
		this.id = id;
		this.back = back;
		this.close = close;
		block = new ReviewBlock(host);
		list = new ShaftList(host, this, data, icons, picked);
		layout = new LayoutCard(host, new LayoutCard.Columns(ShaftColumns.SET.ids(), () -> ShaftColumns.shown(saved()), name -> ShaftColumns.SET.of(name).title(),
				ids -> change(ShaftColumns.with(saved(), ids)), () -> change(saved().withShafts(null).withCard(null))), this::numberRows);
	}

	private static JournalLayout saved() {
		return Surveyor.SETTINGS.get().journalLayout();
	}

	private static void change(JournalLayout layout) {
		Surveyor.SETTINGS.change(s -> s.withJournalLayout(layout));
	}

	long id() {
		return id;
	}

	// null when it was archived or its shafts are gone
	SessionSummary session() {
		return data.sessions().stream().filter(s -> s.id() == id).findFirst().orElse(null);
	}

	private JournalEntry openShaft() {
		return open == null ? null : session().entries().stream().filter(shaft -> shaft.enteredAt() == open).findFirst().orElse(null);
	}

	private Worth worth() {
		return Surveyor.MONEY.sessionMoney().of(session());
	}

	@Override
	public void open(JournalEntry shaft) {
		open = isOpen(shaft) ? null : Long.valueOf(shaft.enteredAt());
		layout.close();
		host.rebuild(true);
	}

	void show(JournalEntry shaft) {
		list.unfold(session(), shaft);
		open = shaft.enteredAt();
	}

	@Override
	public boolean isOpen(JournalEntry shaft) {
		return open != null && open == shaft.enteredAt();
	}

	@Override
	public void editLayout() {
		if (!layout.open()) layout.toggle();
	}

	@Override
	public Answer answer() {
		if (!picked.isEmpty()) return new PickedShafts(session(), picked).answer();
		SessionSummary session = session();
		String shafts = session.shafts() + (session.shafts() == 1 ? " shaft" : " shafts");
		Worth worth = worth();
		String length = Format.duration(worth.moneyMillis());
		Reviewed review = data.review(session, worth.perHour()) instanceof Reviewed reviewed ? reviewed : null;
		return SessionSum.rated("§f" + shafts, "§7" + length, length + ", " + shafts, worth, review == null ? "average" : "usual",
				review == null ? sessions.average() : Double.valueOf(review.usual()));
	}

	@Override
	public void bar(ViewBar bar) {
		SessionSummary session = session();
		int at = data.sessions().indexOf(session);
		String name = Surveyor.JOURNAL.sessionBook().name(id);
		String when = day(session.start()) + ", " + clock(session.start()) + " to " + clock(session.end());
		UIComponent title = label("§f" + (name == null ? when : ScreenParts.clip(font, name, host.wide() ? NAME_ROOM : NARROW_NAME_ROOM)));
		if (name != null) ScreenParts.tip(title, List.of("§f" + name, "§7" + when));
		title.margins(Insets.horizontal(3));
		bar.left(Parts.button("< " + back, close)).left(UIContainers.horizontalFlow(Sizing.fixed(5), Sizing.fixed(1)));
		bar.left(step("<", at + 1)).left(title).left(step(">", at - 1));
		if (host.wide()) bar.right(layout.button());
		else ends().forEach(bar::right);
	}

	private ButtonComponent step(String text, int to) {
		ButtonComponent button = Parts.button(text, () -> go(to));
		button.active(to >= 0 && to < data.sessions().size());
		return button;
	}

	private void go(int index) {
		if (index < 0 || index >= data.sessions().size()) return;
		id = data.sessions().get(index).id();
		open = null;
		picked.clear();
		host.rebuild(false);
	}

	private List<ButtonComponent> ends() {
		List<ButtonComponent> ends = new ArrayList<>();
		SessionSummary session = session();
		if (session.shafts() > 0 && !Objects.equals(JournalData.activeNow(), id)) {
			ends.add(Parts.button("Copy card", () -> CardScreen.open(host.screen(), data.shareCard(session()))));
		}
		ButtonComponent archive = sessions.archiveButton(List.of(session), close);
		if (archive != null) ends.add(archive);
		return ends;
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		return list.build(look, width);
	}

	@Override
	public UIComponent stripPart(int room) {
		if (!picked.isEmpty()) return null;
		FlowLayout out = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		out.gap(8);
		for (MinedGems gems : MinedGems.of(session().entries())) {
			String amount = gems.amount(icons) + " Fine " + gems.gem();
			room -= ItemSprite.SIZE + 4 + font.width(amount) + 8;
			if (room < 0) break;
			FlowLayout lines = UIContainers.verticalFlow(Sizing.content(), Sizing.content());
			lines.gap(2);
			lines.child(label(amount));
			lines.child(label("§7" + Format.duration(gems.insideMillis())));
			FlowLayout part = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
			part.verticalAlignment(VerticalAlignment.CENTER);
			part.gap(4);
			part.child(UIComponents.item(icons.stack(GemYield.fineName(gems.gem()))));
			out.child(part.child(lines));
		}
		return out;
	}

	@Override
	public Panel panel() {
		if (layout.open()) return layout.panel();
		JournalEntry shaft = openShaft();
		if (shaft == null || !picked.isEmpty()) return null;
		return new ShaftPanel(shaft, data, icons, host.look()).panel(() -> open(shaft), () -> host.rebuild(true));
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		if (!picked.isEmpty()) return new PickedShafts(session(), picked).details(look, width, icons);
		SessionSummary session = session();
		SessionSum sum = SessionSum.of(List.of(session), worth());
		List<FlowLayout> parts = new ArrayList<>();
		String withMeter = CoinBreakdown.withMeter(sum.worth());
		if (withMeter != null) parts.add(Parts.part(Parts.value(look, CoinBreakdown.WITH_METER, withMeter)));
		FlowLayout review = review(look, session, sum.worth(), width);
		if (review != null) parts.add(review);
		if (!sum.mined().isEmpty()) parts.add(SessionSum.minedPart(sum.mined(), icons, width));
		LootSummary loot = sum.loot();
		if (LootSlots.any(loot)) parts.add(LootSlots.part(icons, loot, width, null));
		Map<String, CorpseCount> corpses = CorpseCounts.of(session.entries());
		if (!corpses.isEmpty()) parts.add(CorpseText.part(look, corpses));
		FlowLayout coins = coinsFrom(look, session, sum.worth());
		if (coins != null) parts.add(coins);
		parts.add(numbers(look, session, sum));
		return parts;
	}

	private FlowLayout review(Metrics look, SessionSummary session, Worth worth, int width) {
		return switch (data.review(session, worth.perHour())) {
			case Reviewed review -> block.reviewed(look, review, Surveyor.MONEY.savedPrices(session) == null, width);
			case NotEnough missing -> ReviewBlock.notEnough(missing);
			case null, default -> null;
		};
	}

	private FlowLayout coinsFrom(Metrics look, SessionSummary session, Worth worth) {
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		MoneyStats stats = money.breakdown(session);
		int most = host.screen().height - 10;
		List<CoinBreakdown.Source> sources = CoinBreakdown.sources(stats, most);
		if (sources.isEmpty()) return null;
		double tax = money.tax(session.entries(), session.mining(), stats);
		MoneySettings settings = Surveyor.MONEY.settings();
		List<String> full = new ArrayList<>(CoinBreakdown.session(stats, worth.perHour(), session.breakMillis(), tax, settings, most));
		List<String> brief = new ArrayList<>(CoinBreakdown.sessionShort(stats, worth.perHour(), session.breakMillis(), tax, settings));
		List<String> notes = new ArrayList<>();
		int out = worth.excluded();
		if (out > 0) notes.add("§7" + out + (out == 1 ? " shaft" : " shafts") + " left out, with " + (out == 1 ? "its" : "their") + " time");
		notes.add("§7" + prices(session));
		// here the short one comes first, the rows below it already say where the coins are from
		full.remove(CoinBreakdown.SHIFT_HINT);
		full.addAll(notes);
		brief.addAll(notes);
		brief.add(CoinBreakdown.MORE_HINT);
		FlowLayout title = Parts.section("Coins from");
		ScreenParts.withTips(title, new ShiftTip(brief, full));
		FlowLayout part = Parts.part(title);
		for (CoinBreakdown.Source source : sources) {
			FlowLayout row = Parts.value(look, source.name(), coinText(source.coins()));
			ScreenParts.withTips(row, TooltipLines.of(source.tooltip()));
			part.child(row);
		}
		return part;
	}

	private static String prices(SessionSummary session) {
		SavedPrices saved = Surveyor.MONEY.savedPrices(session);
		if (saved == null) return "Today's prices";
		if (!saved.all()) return "Saved and today's prices";
		String from = day(saved.from()) + " " + clock(saved.from());
		String to = day(saved.to()) + " " + clock(saved.to());
		return "Prices from " + from + (from.equals(to) ? "" : " to " + to);
	}

	private FlowLayout numbers(Metrics look, SessionSummary session, SessionSum sum) {
		FlowLayout part = Parts.part(Parts.section("Session"));
		JournalText.Card card = JournalText.Card.of(session, sum.worth());
		for (CardNumber number : CardNumber.picked(saved().cardList(), JournalLayout.CARD)) {
			if (SHOWN_ELSEWHERE.contains(number.id())) continue;
			String value = switch (number.id()) {
				case "spawn" -> sum.spawn(data.allTimeSpawn());
				case "coleweight" -> PlayersText.session(Surveyor.COLEWEIGHT.session(session), session.rateMillis());
				default -> JournalText.cardValue(number.id(), card);
			};
			if (value != null) part.child(Parts.value(look, number.label(), value));
		}
		if (session.breakMillis() > 0) part.child(Parts.value(look, "Breaks", "§f" + Format.duration(session.breakMillis())));
		return part;
	}

	// which numbers the answer shows under Session
	private FlowLayout numberRows() {
		FlowLayout part = Parts.part(Parts.section("Session"));
		Set<String> shown = new HashSet<>(saved().cardList());
		for (CardNumber number : CardNumber.ALL) {
			if (SHOWN_ELSEWHERE.contains(number.id())) continue;
			part.child(LayoutCard.line(number.label(), new Switch(shown.contains(number.id()), false, on -> {
				List<String> ids = saved().cardList();
				change(saved().withCard(on ? LayoutEdit.show(ids, number.id(), ids.size()) : LayoutEdit.hide(ids, number.id())));
				host.rebuild(true);
			}), SWITCH_ROW));
		}
		return part;
	}

	@Override
	public List<ButtonComponent> buttons() {
		if (picked.isEmpty()) {
			if (host.wide()) return ends();
			return List.of(layout.button());
		}
		List<JournalEntry> shafts = new PickedShafts(session(), picked).shafts().stream().filter(Surveyor.MONEY::canExclude).toList();
		List<ButtonComponent> buttons = new ArrayList<>();
		if (!shafts.isEmpty()) {
			long in = shafts.stream().filter(shaft -> !Surveyor.MONEY.excluded().has(shaft)).count();
			ButtonComponent money = Parts.button(in > 0 ? "Leave " + in + " out" : "Count " + shafts.size() + " again", () -> {
				ShaftList.leaveOut(shafts);
				host.rebuild(true);
			});
			ScreenParts.tip(money, List.of(in > 0 ? "§7Leaves them out of " + ShaftPanel.MONEY_PLACES : "§7Back in " + ShaftPanel.MONEY_PLACES));
			buttons.add(money);
		}
		buttons.add(Parts.button("Deselect", () -> {
			picked.clear();
			host.rebuild(true);
		}));
		return buttons;
	}

	@Override
	public List<Help> help() {
		return List.of(new Help("Shafts", "Click a shaft to see what it made. Click it again, or press Esc, to go back to the session."),
				new Help("Add shafts up", "Drag with the right mouse button. The answer then shows those shafts against the rest."),
				new Help("Leave a shaft out", "Right-click it. It no longer counts in Coins, Coins / h, Stats and personal bests."),
				new Help("Arrow keys", "Up and down go through the shafts, left and right through your sessions."));
	}

	@Override
	public boolean stepBack() {
		if (layout.close()) {
			host.rebuild(true);
		} else if (!picked.isEmpty()) {
			picked.clear();
			host.rebuild(true);
		} else if (openShaft() != null) {
			open = null;
			host.rebuild(true);
		} else {
			return false;
		}
		return true;
	}

	@Override
	public boolean key(KeyEvent key) {
		if (layout.open() || host.dropdown().isOpen()) return false;
		if (key.isSelectAll()) {
			list.pickAll();
			return true;
		}
		if (key.isLeft() || key.isRight()) {
			go(data.sessions().indexOf(session()) + (key.isLeft() ? 1 : -1));
			return true;
		}
		if (!key.isUp() && !key.isDown()) return false;
		List<JournalEntry> order = list.order();
		int at = order.indexOf(openShaft());
		int next = at < 0 ? key.isDown() ? 0 : order.size() - 1 : at + (key.isDown() ? 1 : -1);
		if (next < 0 || next >= order.size()) return true;
		picked.clear();
		open = order.get(next).enteredAt();
		host.rebuild(true);
		list.reveal(order.get(next));
		return true;
	}

	@Override
	public boolean drag(MouseButtonEvent drag) {
		return layout.drag(drag) || list.drag(drag);
	}

	@Override
	public boolean release(MouseButtonEvent release) {
		return layout.release() || list.release(release);
	}

	@Override
	public void tick() {
		list.tick();
	}

	@Override
	public boolean stale() {
		return !saved().equals(builtLayout) || Surveyor.REVIEWS.version() != builtReviews;
	}

	@Override
	public boolean busy() {
		return picked.dragging() || layout.dragging();
	}

	// shafts that are gone since the last look can't stay picked
	@Override
	public void beforeBuild() {
		builtReviews = Surveyor.REVIEWS.version();
		SessionSummary session = session();
		picked.retain(session == null ? List.of() : session.entries().stream().map(JournalEntry::enteredAt).toList());
		// Details can take the list's place, and then list() never runs
		builtLayout = saved();
		list.on(session);
	}
}
