package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.journal.JournalStats.AllTime;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.tip;

// Stats: what some sessions made together, a chart of them, and the personal bests in them
final class StatsPage implements Page {
	private static final int SIDE_GAP = 8;
	private static final String NOTHING = "§7No shafts in this range";

	private enum View {
		COINS("Coins"), SHAFTS("Shafts"), BESTS("Personal bests");

		final String label;

		View(String label) {
			this.label = label;
		}
	}

	private final PageHost host;
	private final JournalData data;
	private final SessionsPage sessions;
	private final ItemIcons icons = new ItemIcons();
	private final Font font = Minecraft.getInstance().font;
	private final StatsBests bests;
	private View view = View.COINS;
	private int meterShown;
	private boolean onlyPicked;

	StatsPage(PageHost host, JournalData data, SessionsPage sessions) {
		this.host = host;
		this.data = data;
		this.sessions = sessions;
		bests = new StatsBests(host);
	}

	void showPicked() {
		onlyPicked = true;
		view = View.COINS;
	}

	private int picked() {
		return sessions.pickedSessions().size();
	}

	// null is the sessions picked on Sessions
	private StatsRange rangeOn() {
		return onlyPicked ? null : Surveyor.SETTINGS.get().journal().statsRange();
	}

	private JournalData.Stats range() {
		StatsRange on = rangeOn();
		return on == null ? data.stats(sessions.pickedSessions()) : data.stats(on);
	}

	private boolean empty() {
		return data.sessions().isEmpty();
	}

	@Override
	public void beforeBuild() {
		meterShown = Surveyor.METER.changes();
		if (picked() == 0) onlyPicked = false;
		bests.beforeBuild(range());
	}

	@Override
	public Answer answer() {
		if (empty()) return null;
		JournalData.Stats range = range();
		String name = ViewBar.rangeName(rangeOn(), picked());
		String count = SessionsPage.count(range.sessions().size());
		if (range.stats() == null) return new Answer("§f" + name, "§7" + count, "§7-", "", "");
		JournalData.Money money = data.money(range);
		if (view == View.BESTS) return bests.answer(money.perHour());
		Double total = money.money().total();
		String coins = total == null ? "§7No prices yet" : "§f" + Coins.signed(total) + " coins";
		AllTime stats = range.stats();
		String length = "§7" + Format.duration(money.moneyMillis());
		String full = length + ", " + stats.shafts() + (stats.shafts() == 1 ? " shaft" : " shafts");
		boolean fits = !host.wide() || font.width(coins) + SIDE_GAP + font.width(full) <= host.look().card() - 2 * AnswerView.PAD;
		String big = money.perHour() == null ? "§7-" : JournalText.rate(money.perHour()) + " / h";
		Answer answer = new Answer("§f" + name, "§7" + count, big, coins, fits ? full : length)
				.tips(StatsText.perHour(money.moneyMillis(), data.breakAfter(), !Surveyor.MONEY.excluded().isEmpty()), List.of());
		if (total == null) return answer;
		int most = host.screen().height - 10;
		return answer.tips(answer.bigTip(), CoinBreakdown.detailed(money.money(), money.perHour(), money.moneyMillis(), beforeOutside(range), money.tax(), most))
				.shift(CoinBreakdown.basic(money.money(), money.perHour(), money.moneyMillis()));
	}

	// the first sessions are from before coins outside shafts were counted
	private boolean beforeOutside(JournalData.Stats range) {
		if (data.mining().isEmpty()) return false;
		long first = data.mining().getFirst().sessionId();
		return range.sessions().stream().anyMatch(session -> session.id() < first);
	}

	@Override
	public void bar(ViewBar bar) {
		if (empty()) return;
		bar.views(Arrays.stream(View.values()).map(v -> v.label).toList(), view.ordinal(), at -> show(View.values()[at]));
		if (view != View.BESTS || !bests.editing()) bar.right(ranges());
		if (view == View.BESTS && range().stats() != null) bests.buttons().forEach(bar::right);
	}

	private ButtonComponent ranges() {
		ButtonComponent button = ViewBar.ranges(font, host, rangeOn(), picked(), this::pick);
		tip(button, List.of("§fRange", "§7Which sessions the whole page counts"));
		return button;
	}

	private void pick(StatsRange range) {
		onlyPicked = range == null;
		if (range != null) Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withStatsRange(range)));
		host.rebuild(true);
	}

	private void show(View to) {
		view = to;
		bests.leave();
		host.rebuild(true);
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		if (empty()) return Parts.message("§fNo shafts yet", "§7Fills in from your first shaft.");
		JournalData.Stats range = range();
		if (range.stats() == null) return Parts.message(NOTHING);
		int room = width - KeptScroll.GUTTER;
		if (view == View.BESTS) return bests.list(look, room);
		StatsLists lists = new StatsLists(host, look, range, data.money(range), rangeOn() == StatsRange.ALL_TIME, room);
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		rows.padding(Insets.right(KeptScroll.GUTTER));
		(view == View.COINS ? lists.coins() : lists.shafts(icons)).forEach(rows::child);
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), rows);
		scroll.tag("stats " + view.label);
		return scroll;
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		JournalData.Stats range = range();
		if (range.stats() == null) return look.wide() ? List.of() : List.of(Parts.part(label(NOTHING)));
		if (view == View.BESTS) return bests.details(look);
		StatsParts parts = new StatsParts(look, data, range, rangeOn() == StatsRange.ALL_TIME, host.screen().height - 10);
		List<FlowLayout> shown = new ArrayList<>(view == View.COINS ? List.of(parts.time(), parts.corpses(), parts.mining()) : parts.shafts());
		FlowLayout meter = parts.withMeter();
		if (meter != null) shown.addFirst(meter);
		return shown;
	}

	@Override
	public int detailColumns() {
		return 2;
	}

	@Override
	public List<ButtonComponent> buttons() {
		return view == View.BESTS && range().stats() != null ? bests.open() : List.of();
	}

	@Override
	public Panel panel() {
		return view == View.BESTS ? bests.panel() : null;
	}

	@Override
	public List<Help> help() {
		return List.of(new Help("Coins / h", "Earned minus spent, over the time you were shafting. Breaks don't count."),
				new Help("Charts", "One bar per session, the line is the average. Click a bar to open its session."),
				new Help("Personal bests", "Edit adds your own. Click one to open its session."));
	}

	@Override
	public boolean stepBack() {
		return view == View.BESTS && bests.stepBack();
	}

	@Override
	public boolean key(KeyEvent key) {
		return key.isConfirmation() && bests.enter();
	}

	@Override
	public boolean drag(MouseButtonEvent drag) {
		return bests.drag(drag.y());
	}

	@Override
	public boolean release(MouseButtonEvent release) {
		return bests.release();
	}

	@Override
	public void tick() {
		bests.tick();
	}

	@Override
	public boolean stale() {
		return meterShown != Surveyor.METER.changes();
	}

	@Override
	public boolean busy() {
		return bests.busy();
	}

	@Override
	public void leave() {
		bests.leave();
	}
}
