package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.badges.BadgeList;
import dev.skysurveyor.badges.LiveBadges;
import dev.skysurveyor.coleweight.LiveColeweight;
import dev.skysurveyor.coleweight.Standing;
import dev.skysurveyor.coleweight.WeightBoard;
import dev.skysurveyor.coleweight.WeightBoard.Row;
import dev.skysurveyor.util.Format;

import static dev.skysurveyor.screen.ScreenParts.label;

// the Coleweight leaderboard, with you on the place you have now
final class PlayersPage implements Page {
	private static final int SEARCH = 130;
	private static final int MIDDLE_ROWS = 4;
	private static final long OLD_MILLIS = 2 * 60 * 60_000L;
	private static final String YOU = "§b";
	private static final ListTable.Column PLACE = new ListTable.Column("place", "#", true, 0, 0);
	private static final ListTable.Column NAME = new ListTable.Column("name", "Player", false, 1, 0);
	private static final ListTable.Column WEIGHT = new ListTable.Column("weight", "Coleweight", true, 0, 0);
	private static final ListTable.Column TO_PASS = new ListTable.Column("pass", "To pass", true, 0, 1);
	private static final ListTable.Column TIME = new ListTable.Column("time", "At your pace", true, 0, 2);

	private final PageHost host;
	private final LiveColeweight coleweight = Surveyor.COLEWEIGHT;
	private final Font font = Minecraft.getInstance().font;
	private WeightBoard source;
	private boolean failed;
	private WeightBoard board;
	private Standing you;
	private boolean around = true;
	private boolean reveal = true;
	private String query = "";
	private String pointed;
	private Metrics look;
	private int width;
	private int height;
	private TextBoxComponent search;
	private FlowLayout table;

	PlayersPage(PageHost host) {
		this.host = host;
	}

	@Override
	public void beforeBuild() {
		coleweight.wanted();
		source = coleweight.board();
		failed = coleweight.failed();
		you = coleweight.standing();
		board = source == null ? null : source.with(you);
		search = null;
	}

	private Row shown() {
		Row row = pointed == null ? null : board.find(pointed);
		return row != null || you == null ? row : board.at(you.place());
	}

	// with To pass and At your pace, both are empty below you
	private boolean passing() {
		return you != null && (query.isEmpty() ? around : jump() != null && jump() < you.place());
	}

	private Integer jump() {
		return PlayersText.placeIn(query);
	}

	private boolean isYou(Row row) {
		return you != null && row.place() == you.place();
	}

	@Override
	public Answer answer() {
		if (board == null) return null;
		Row row = shown();
		if (row == null) return new Answer(YOU + coleweight.name(), "", "", "§7Not on ninjune.dev's list", "");
		boolean own = isYou(row);
		String side = "§7" + PlayersText.place(row.place());
		String line = own && you.pace() != null ? "§f" + PlayersText.perHour(you.pace()) : "";
		return new Answer((own ? YOU : "§f") + row.name(), side, "§f" + PlayersText.weight(row.weight()), line, "");
	}

	@Override
	public void bar(ViewBar bar) {
		if (board == null) return;
		if (you != null) bar.views(List.of("Around you", "Top"), () -> !query.isEmpty() ? -1 : around ? 0 : 1, at -> {
			around = at == 0;
			reveal = around;
			query = "";
			pointed = null;
			host.rebuild(false);
		});
		search = UIComponents.textBox(Sizing.fixed(SEARCH));
		search.verticalSizing(Sizing.fixed(Parts.SQUARE));
		search.setMaxLength(16);
		search.text(query);
		search.setHint(Component.literal("Name or #2500").setStyle(EditBox.SEARCH_HINT_STYLE));
		bar.right(search);
	}

	@Override
	public UIComponent list(Metrics look, int width, int height) {
		this.look = look;
		this.width = width;
		this.height = height;
		if (board == null) return nothing();
		table = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		fill();
		FlowLayout page = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		page.child(table);
		FlowLayout credit = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		credit.horizontalAlignment(HorizontalAlignment.RIGHT);
		credit.margins(Insets.top(look.pad() / 2));
		page.child(credit.child(label("§7From ninjune.dev" + age())));
		return page;
	}

	private String age() {
		long age = System.currentTimeMillis() - board.at();
		return age < OLD_MILLIS ? "" : ", " + Format.ago(age);
	}

	private UIComponent nothing() {
		if (coleweight.on()) return Parts.message(failed ? "§7Couldn't get the leaderboard" : "§7Getting the leaderboard...");
		FlowLayout off = Parts.message("§7The leaderboard is off");
		off.child(Parts.button("Turn on", () -> {
			Surveyor.SETTINGS.change(s -> s.withSkills(s.skills().withColeweightList(true)));
			host.rebuild(false);
		}));
		return off;
	}

	private List<Row> rows() {
		if (query.isEmpty()) return board.rows();
		if (jump() != null) return jump() > board.rows().size() ? List.of() : board.rows();
		String name = query.toLowerCase(Locale.ROOT);
		return board.rows().stream().filter(row -> row.name().toLowerCase(Locale.ROOT).contains(name)).toList();
	}

	// where the list opens, null = at the top
	private Row start() {
		if (!query.isEmpty()) return jump() == null ? null : board.at(jump());
		return around && you != null ? board.at(you.place()) : null;
	}

	private boolean pinned(List<Row> rows) {
		if (you == null || query.isEmpty() && around) return false;
		if (rows.size() < board.rows().size()) return rows.stream().noneMatch(this::isYou);
		Row start = start();
		return Math.abs(you.place() - (start == null ? 1 : start.place())) * look.row() > height;
	}

	private String text(ListTable.Column column, Row row) {
		boolean above = you != null && row.place() < you.place();
		return switch (column.key()) {
			case "place" -> "§7" + Format.number(row.place());
			case "name" -> (isYou(row) ? YOU : "§f") + row.name();
			case "weight" -> "§f" + PlayersText.weight(row.weight());
			case "pass" -> above ? "§7" + PlayersText.weight(you.to(row)) : "";
			default -> above ? "§7" + PlayersText.time(you.millisTo(row)) : "";
		};
	}

	private void fill() {
		table.clearChildren();
		List<Row> rows = rows();
		if (rows.isEmpty()) {
			String size = Format.number(board.rows().size());
			table.child(Parts.message(jump() == null ? "§7Nobody by that name in the top " + size : "§7The list stops at #" + size));
			return;
		}
		List<ListTable.Column> columns = new ArrayList<>(List.of(PLACE, NAME, WEIGHT));
		if (passing()) {
			columns.add(TO_PASS);
			if (you.pace() != null) columns.add(TIME);
		}
		Row own = pinned(rows) ? board.at(you.place()) : null;
		int[] content = new int[columns.size()];
		for (int c = 0; c < content.length; c++) {
			ListTable.Column column = columns.get(c);
			content[c] = Stream.concat(rows.stream(), Stream.ofNullable(own)).mapToInt(row -> width(column, row)).max().orElse(0);
		}
		ListTable cells = new ListTable(look, ListTable.fit(font, look, columns, content, width - KeptScroll.GUTTER));
		LongList body = new LongList(rows.size(), look.row(), i -> view(cells, columns, rows.get(i)));
		KeptScroll scroll = host.scroll(Sizing.fill(100), Sizing.expand(), body);
		body.in(scroll);
		// a rebuild keeps the place of a list with the same tag, and this one opens at you
		scroll.tag(query.isEmpty() && around && you != null ? "players-around" : "players");
		table.child(cells.titles()).child(scroll);
		Row start = start();
		if (reveal && start != null) {
			int top = (start.place() - 1) * look.row();
			scroll.reveal(top, top + look.row(), query.isEmpty() ? MIDDLE_ROWS * look.row() : height / 3);
			reveal = false;
		}
		if (own == null) return;
		FlowLayout foot = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		foot.padding(Insets.right(KeptScroll.GUTTER));
		foot.margins(Insets.top(look.pad() / 2));
		table.child(foot.child(view(cells, columns, own)));
	}

	private ListRow view(ListTable cells, List<ListTable.Column> columns, Row row) {
		ListRow view = new ListRow(look.row(), () -> row.name().equals(pointed) || pointed == null && isYou(row), () -> {
			pointed = row.name();
			host.answerChanged();
		});
		if (isYou(row)) view.surface(Parts.picked(true, true));
		for (ListTable.Column column : columns) {
			if (!cells.has(column)) continue;
			Component badge = column == NAME ? badge(row) : null;
			view.child(badge == null ? cells.text(column, text(column, row)) : cells.cell(column, new SafeLabel(badge), label(text(column, row))));
		}
		return view;
	}

	@Override
	public Component titleBadge() {
		Row row = board == null ? null : shown();
		return row == null ? null : badge(row);
	}

	// null without one
	private static Component badge(Row row) {
		BadgeList.Holder holder = Surveyor.BADGES.known().holder(Surveyor.BADGES.list(), row.name());
		return holder == null ? null : LiveBadges.badges(holder);
	}

	private int width(ListTable.Column column, Row row) {
		Component badge = column == NAME ? badge(row) : null;
		return font.width(text(column, row)) + (badge == null ? 0 : font.width(badge) + ListTable.PART_GAP);
	}

	@Override
	public List<FlowLayout> details(Metrics look, int width) {
		if (board == null) return List.of();
		Row row = shown();
		if (row == null) return notListed(look);
		if (you == null) return List.of();
		if (isYou(row)) return yours(look);
		if (row.place() > you.place()) {
			return List.of(Parts.part(Parts.section("Behind you"), Parts.value(look, "Coleweight", "§f" + PlayersText.weight(-you.to(row)))));
		}
		FlowLayout pass = Parts.part(Parts.section("To pass"), Parts.value(look, "Coleweight", "§f" + PlayersText.weight(you.to(row))));
		if (you.pace() != null) pass.child(Parts.value(look, "At your pace", "§f" + PlayersText.time(you.millisTo(row))));
		return List.of(pass);
	}

	private List<FlowLayout> yours(Metrics look) {
		List<FlowLayout> parts = new ArrayList<>();
		double since = you.weight() - you.listed();
		if (PlayersText.shows(since)) {
			parts.add(Parts.part(Parts.section("Your total"), Parts.value(look, "On ninjune.dev", "§f" + PlayersText.weight(you.listed())),
					Parts.value(look, "Mined since " + JournalText.day(you.since()), PlayersText.gained(since))));
		}
		addSession(parts, look);
		List<PlayersText.Mark> marks = PlayersText.marks(board, you.place());
		if (marks.isEmpty()) return parts;
		FlowLayout next = Parts.part(Parts.section("Next"));
		for (PlayersText.Mark mark : marks) next.child(Parts.value(look, mark.name(), PlayersText.toGo(you, mark.row())));
		parts.add(next);
		return parts;
	}

	private void addSession(List<FlowLayout> parts, Metrics look) {
		Double session = coleweight.thisSession();
		if (session == null || !PlayersText.shows(session)) return;
		FlowLayout part = Parts.part(Parts.section("This session"), Parts.value(look, "Coleweight", PlayersText.gained(session)));
		int places = you == null ? 0 : source.place(you.name(), you.weight() - session) - you.place();
		if (places > 0) part.child(Parts.value(look, "Places", "§a+" + Format.number(places)));
		parts.add(part);
	}

	private List<FlowLayout> notListed(Metrics look) {
		List<FlowLayout> parts = new ArrayList<>();
		addSession(parts, look);
		LiveColeweight.Counted counted = coleweight.counted();
		if (counted != null) {
			parts.add(Parts.part(Parts.section("Counted by Surveyor"),
					Parts.value(look, "Since " + JournalText.day(counted.from()), "§f" + PlayersText.weight(counted.weight()))));
		}
		Row last = board.rows().getLast();
		parts.add(Parts.part(Parts.section("Place " + Format.number(last.place())), Parts.value(look, "Coleweight", "§f" + PlayersText.weight(last.weight()))));
		return parts;
	}

	@Override
	public List<Help> help() {
		return List.of(new Help("Coleweight", "all you ever mined"), new Help("Your total", "ninjune.dev plus mined since"),
				new Help("Your pace", "your last 5 sessions"), new Help("Not on the list", "not high enough, or nobody looked you up yet"));
	}

	@Override
	public void tick() {
		coleweight.wanted();
		if (search == null || search.getValue().strip().equals(query)) return;
		query = search.getValue().strip();
		reveal = true;
		List<Row> found = query.isEmpty() ? List.of() : rows();
		Row first = found.isEmpty() ? null : jump() == null ? found.getFirst() : start();
		pointed = first == null ? null : first.name();
		fill();
		host.answerChanged();
	}

	@Override
	public boolean stale() {
		return coleweight.board() != source || coleweight.failed() != failed || !PlayersText.same(coleweight.standing(), you);
	}

	@Override
	public boolean stepBack() {
		if (query.isEmpty()) return false;
		query = "";
		reveal = true;
		pointed = null;
		host.rebuild(false);
		return true;
	}

	@Override
	public void leave() {
		query = "";
		pointed = null;
		around = true;
		reveal = true;
	}
}
