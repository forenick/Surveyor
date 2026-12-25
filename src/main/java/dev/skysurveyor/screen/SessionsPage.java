package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.journal.Archived;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.Picked;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.settings.JournalLayout;

import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.ScreenParts.label;

final class SessionsPage implements Page {
	private static final int CHOICE = 19;
	private static final String EMPTY_SHAFT = "Jade";

	private final PageHost host;
	private final JournalData data;
	private final ItemIcons icons = new ItemIcons();
	private final Font font = Minecraft.getInstance().font;
	private final Picked<Long> picked = new Picked<>();
	private final SessionList list;
	private final LayoutCard layout;
	private final SessionFields fields = new SessionFields();
	private final GroupPopup groupPopup = new GroupPopup(this::groupsChanged);
	private List<Long> undo;
	private boolean undoOver;
	private JournalLayout builtLayout;
	private boolean byDay;

	SessionsPage(PageHost host, JournalData data) {
		this.host = host;
		this.data = data;
		list = new SessionList(host, data, icons, picked, this::openGroup);
		layout = new LayoutCard(host, new LayoutCard.Columns(SessionColumns.SET.ids(), () -> SessionColumns.shown(saved()),
				id -> SessionColumns.SET.of(id).title(), ids -> Surveyor.SETTINGS.change(s -> s.withJournalLayout(SessionColumns.with(s.journalLayout(), ids))),
				() -> Surveyor.SETTINGS.change(s -> s.withJournalLayout(s.journalLayout().withSessions(null)))), this::layoutRows);
	}

	private static JournalLayout saved() {
		return Surveyor.SETTINGS.get().journalLayout();
	}

	private static boolean byDaySetting() {
		return Surveyor.SETTINGS.get().journal().byDay();
	}

	Double average() {
		JournalData.Stats all = data.stats(StatsRange.ALL_TIME);
		return all.stats() == null ? null : data.money(all).perHour();
	}

	List<SessionSummary> pickedSessions() {
		return data.sessions().stream().filter(s -> picked.contains(s.id())).toList();
	}

	@Override
	public Answer answer() {
		if (data.sessions().isEmpty()) return null;
		if (!picked.isEmpty()) return pickedAnswer(pickedSessions());
		SessionSum sum = list.pointed();
		SessionSummary session = sum.sessions().getFirst();
		if (list.pointsAtDay()) {
			String day = day(session.start());
			return sum.answer("§f" + day, "§7" + count(sum.sessions().size()), day, average());
		}
		String when = when(session);
		boolean last = session == data.sessions().getFirst();
		String name = Surveyor.JOURNAL.sessionBook().name(session.id());
		String title = name != null ? name : !last ? when : Objects.equals(data.active(), session.id()) ? "This session" : "Last session";
		boolean dated = !title.equals(when);
		return sum.answer("§f" + ScreenParts.clip(font, title, SessionList.NAME_ROOM), dated ? "§7" + when : "", dated ? title + ", " + when : when, average());
	}

	private static String when(SessionSummary session) {
		return day(session.start()) + ", " + clock(session.start());
	}

	private Answer pickedAnswer(List<SessionSummary> pick) {
		String first = day(pick.getLast().start());
		String last = day(pick.getFirst().start());
		String dates = first.equals(last) ? first : first + " to " + last;
		SessionBook.Group group = pickedGroup(pick);
		String title = group == null || group.name() == null ? count(pick.size()) : ScreenParts.clip(font, group.name(), SessionList.NAME_ROOM);
		if (group == null && pick.size() == 1) {
			String name = Surveyor.JOURNAL.sessionBook().name(pick.getFirst().id());
			title = name == null ? when(pick.getFirst()) : ScreenParts.clip(font, name, SessionList.NAME_ROOM);
			if (name == null) dates = "";
		}
		return SessionSum.of(pick, Surveyor.MONEY.sessionMoney().of(pick)).answer((group == null ? ScreenLook.on() : "§" + group.color()) + title, dates.isEmpty() ? "" : "§7" + dates,
				dates.isEmpty() ? title : title + ", " + dates, average());
	}

	static String count(int sessions) {
		return sessions + (sessions == 1 ? " session" : " sessions");
	}

	@Override
	public void bar(ViewBar bar) {
		boolean list = host.wide() && !data.sessions().isEmpty();
		if (list) bar.left(summary());
		if (undo != null) {
			List<Long> ids = undo;
			bar.right(label("§7Archived " + ids.size() + " "));
			bar.right(Parts.button("Undo", () -> archive(Surveyor.JOURNAL.archived().without(ids), null)));
		}
		if (list) bar.right(layout.button());
	}

	private UIComponent summary() {
		int count = data.sessions().size();
		Double average = average();
		return label("§f" + count + (count == 1 ? " §7session" : " §7sessions") + (average == null ? "" : ", average §f" + Coins.format(average) + " / h"));
	}

	@Override
	public List<ButtonComponent> stripButtons() {
		return picked.isEmpty() ? List.of(layout.button()) : List.of();
	}

	@Override
	public UIComponent stripPart(int room) {
		return picked.isEmpty() ? new LootSlots(icons, list.pointed().loot()).row(room) : null;
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		FlowLayout out = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		started(out);
		out.child(data.sessions().isEmpty() ? empty(width) : list.build(look, width, average()));
		return out;
	}

	private void started(FlowLayout out) {
		Long active = data.active();
		if (active == null || data.sessions().stream().anyMatch(s -> active.equals(s.id()))) return;
		long now = System.currentTimeMillis();
		Journal.Session session = Surveyor.JOURNAL.activeSession(now);
		if (session == null) return;
		List<MiningEntry> outside = data.mining().stream().filter(m -> m.sessionId() == session.id()).toList();
		List<BreakEntry> paused = data.breaks().stream().filter(b -> b.sessionId() == session.id()).toList();
		Double coins = Surveyor.MONEY.sessionMoney().live(session.id(), List.of(), outside, paused, data.breakAfter(), now, null).outside();
		UIComponent line = ScreenParts.wrapped("§7Session started. It shows up here after your first shaft."
				+ (coins == null || Math.round(coins) == 0 ? "" : " Mined outside shafts so far " + CoinBreakdown.coins(coins)));
		line.margins(Insets.of(5, 5, Parts.BUTTON_GAP, 0));
		out.child(line);
	}

	private UIComponent empty(int width) {
		FlowLayout box = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		box.alignment(HorizontalAlignment.CENTER, VerticalAlignment.CENTER);
		box.gap(5);
		UIComponent picture = ShaftPicture.of(EMPTY_SHAFT, Parts.readable(ShaftNames.defaults().minedColor(EMPTY_SHAFT)), width, ShaftPicture.HEIGHT);
		picture.margins(Insets.bottom(8));
		box.child(picture);
		box.child(label("§fNo shafts yet"));
		box.child(label("§7Each shaft shows up here when you leave it."));
		if (!Surveyor.JOURNAL.archived().isEmpty()) box.child(Parts.button("Show archived", () -> showArchived(true)));
		return box;
	}

	private FlowLayout layoutRows() {
		FlowLayout part = Parts.part(Parts.section("Rows"));
		FlowLayout choice = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		choice.gap(Parts.BUTTON_GAP);
		choice.child(Parts.button("Session", !byDaySetting(), () -> byDay(false)));
		choice.child(Parts.button("Day", byDaySetting(), () -> byDay(true)));
		part.child(LayoutCard.line("One row per", choice, CHOICE));
		int archived = Surveyor.JOURNAL.archived().sessions().size();
		if (archived > 0) part.child(LayoutCard.line("Archived sessions §7" + archived, new Switch(data.showArchived(), false, this::showArchived), CHOICE));
		return part;
	}

	private void byDay(boolean on) {
		Surveyor.SETTINGS.change(s -> s.withJournal(s.journal().withByDay(on)));
		host.rebuild(false);
	}

	private void showArchived(boolean show) {
		data.showArchived(show);
		data.take();
		picked.clear();
		host.rebuild(true);
	}

	@Override
	public Panel panel() {
		return layout.panel();
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		if (picked.isEmpty()) return list.pointed().details(look, width, icons, data.allTimeSpawn());
		List<SessionSummary> pick = pickedSessions();
		List<FlowLayout> parts = new ArrayList<>();
		SessionBook.Group group = pickedGroup(pick);
		if (pick.size() == 1) {
			long id = pick.getFirst().id();
			// what was typed for the session picked before goes with its boxes
			fields.save();
			parts.add(Parts.part(Parts.section("Name"), fields.nameBox(id), fields.noteBox(id)));
		} else if (group != null && group.note() != null) {
			parts.add(Parts.part(Parts.section("Note"), ScreenParts.wrapped("§7" + group.note())));
		}
		parts.addAll(SessionSum.of(pick, Surveyor.MONEY.sessionMoney().of(pick)).details(look, width, icons, data.allTimeSpawn()));
		return parts;
	}

	@Override
	public List<ButtonComponent> buttons() {
		if (picked.isEmpty()) return List.of();
		List<SessionSummary> pick = pickedSessions();
		List<ButtonComponent> buttons = new ArrayList<>();
		ButtonComponent archive = archiveButton(pick, () -> { });
		if (archive != null) buttons.add(archive);
		SessionBook.Group group = pickedGroup(pick);
		ButtonComponent[] self = new ButtonComponent[1];
		self[0] = Parts.button(group == null ? "Group" : "Edit group", () -> {
			host.dropdown().close();
			if (group == null) groupPopup.startNew(pick.stream().map(SessionSummary::id).toList(), self[0]);
			else groupPopup.startEdit(pick.getFirst().id(), self[0]);
			showPopup(self[0]);
		});
		buttons.add(self[0]);
		ButtonComponent stats = Parts.button("Stats", host::openPickedStats);
		ScreenParts.tip(stats, List.of("§7Stats on just these sessions"));
		buttons.add(stats);
		buttons.add(Parts.button("Deselect", () -> {
			picked.clear();
			host.rebuild(true);
		}));
		return buttons;
	}

	// a session that's gone since the last look can't stay picked
	@Override
	public void beforeBuild() {
		// on a small screen Layout takes the list's place, and then list() never runs
		builtLayout = saved();
		byDay = byDaySetting();
		picked.retain(data.sessions().stream().map(SessionSummary::id).toList());
	}

	void show(long session) {
		list.show(session);
	}

	ButtonComponent archiveButton(List<SessionSummary> pick, Runnable first) {
		Long active = JournalData.activeNow();
		List<Long> visible = pick.stream().filter(s -> !JournalData.archived(s) && !Objects.equals(active, s.id())).map(SessionSummary::id).toList();
		List<Long> archived = pick.stream().filter(JournalData::archived).map(SessionSummary::id).toList();
		if (visible.isEmpty() && archived.isEmpty()) return null;
		boolean restore = visible.isEmpty();
		ButtonComponent button = Parts.button((restore ? "Restore" : "Archive") + (pick.size() == 1 ? "" : " " + (restore ? archived : visible).size()), () -> {
			first.run();
			if (restore) archive(Surveyor.JOURNAL.archived().without(archived), null);
			else archive(Surveyor.JOURNAL.archived().with(visible), visible);
		});
		ScreenParts.tip(button, List.of(restore ? "§7Back in the list, Stats, personal bests and the HUD" : "§7Leaves the list, Stats, personal bests and the HUD"));
		return button;
	}

	private void archive(Archived now, List<Long> justArchived) {
		Surveyor.archive(now);
		undo = justArchived;
		undoOver = false;
		picked.clear();
		if (Surveyor.JOURNAL.archived().isEmpty()) data.showArchived(false);
		data.take();
		host.rebuild(true);
	}

	private SessionBook.Group pickedGroup(List<SessionSummary> pick) {
		SessionBook.Group group = Surveyor.JOURNAL.sessionBook().group(pick.getFirst().id());
		return group != null && Set.copyOf(list.members(group)).equals(pick.stream().map(SessionSummary::id).collect(Collectors.toSet())) ? group : null;
	}

	private void openGroup(long member, UIComponent bar) {
		host.dropdown().close();
		groupPopup.startEdit(member, bar);
		showPopup(bar);
	}

	private void showPopup(UIComponent anchor) {
		host.dropdown().toggle(GroupPopup.KEY, anchor, () -> groupPopup.build(host.screen().width, host.screen().height, host.margin(), () -> {
			if (groupPopup.editing()) host.rebuild(true);
			else host.dropdown().refresh();
		}), groupPopup::closed);
		if (!groupPopup.editing()) groupPopup.focusName(host.focus());
	}

	private void groupsChanged() {
		if (host.dropdown().close()) return;
		data.take();
		host.rebuild(true);
	}

	@Override
	public List<Help> help() {
		return List.of(new Help("Sessions", "Point at a session to see it here. Click it to open it."),
				new Help("Pick more than one", "Drag with the right mouse button, or click a date. Then archive them, group them or see them added up."),
				new Help("Mined (Fine)", "Your gems, counted in Fine. A few gems on the way to a corpse don't count."),
				new Help("Coins / h", "Green is above your average. Breaks are left out."));
	}

	@Override
	public boolean stepBack() {
		if (!layout.close() && picked.isEmpty()) return false;
		picked.clear();
		host.rebuild(true);
		return true;
	}

	@Override
	public boolean key(KeyEvent key) {
		if (key.isConfirmation() && fields.nameFocused()) {
			fields.save();
			host.rebuild(true);
			return true;
		}
		if (key.isConfirmation() && groupPopup.nameFocused()) {
			if (groupPopup.editing()) host.dropdown().close();
			else groupPopup.group();
			return true;
		}
		if (fields.focused() || host.dropdown().isOpen()) return false;
		return list.key(key);
	}

	@Override
	public boolean click(MouseButtonEvent click) {
		// any click ends the undo offer. after the click, or the Undo button would be gone before it's pressed
		undoOver = undo != null;
		return false;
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
		if (fields.poll()) host.rebuild(true);
		if (!undoOver) return;
		undoOver = false;
		undo = null;
		host.rebuild(true);
	}

	@Override
	public boolean stale() {
		return !saved().equals(builtLayout) || byDaySetting() != byDay;
	}

	@Override
	public boolean busy() {
		return picked.dragging() || layout.dragging();
	}

	@Override
	public void leave() {
		fields.save();
		groupPopup.save();
	}
}
