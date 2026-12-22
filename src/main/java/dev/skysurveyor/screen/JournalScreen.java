package dev.skysurveyor.screen;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.BoxComponent;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.ItemComponent;
import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.component.TextAreaComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.StackLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.CursorStyle;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIGraphics;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.Surface;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.core.VerticalAlignment;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.GameData;
import dev.skysurveyor.calc.Learner;
import dev.skysurveyor.card.ShareCard;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.data.ItemNames;
import dev.skysurveyor.data.ShaftNames;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.ItemCount;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.hud.HudFormat;
import dev.skysurveyor.hud.HudLayout;
import dev.skysurveyor.hud.HudValue;
import dev.skysurveyor.journal.Archived;
import dev.skysurveyor.journal.BreakEntry;
import dev.skysurveyor.journal.CorpseCounts;
import dev.skysurveyor.journal.DayText;
import dev.skysurveyor.journal.FiestaUse;
import dev.skysurveyor.journal.FlaskUse;
import dev.skysurveyor.journal.GemYield;
import dev.skysurveyor.journal.Journal;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.JournalStats;
import dev.skysurveyor.journal.JournalStats.AllTime;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.journal.LootSummary;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.journal.NotMined;
import dev.skysurveyor.journal.OutsideMining;
import dev.skysurveyor.journal.Picked;
import dev.skysurveyor.journal.SessionBook;
import dev.skysurveyor.journal.SessionTotals;
import dev.skysurveyor.journal.ShaftLoops;
import dev.skysurveyor.journal.ShaftLoops.Loop;
import dev.skysurveyor.journal.StatsRange;
import dev.skysurveyor.journal.SummaryText;
import dev.skysurveyor.mining.Efficiency;
import dev.skysurveyor.mining.EfficiencyStats;
import dev.skysurveyor.mining.MiningText;
import dev.skysurveyor.money.ChartTips;
import dev.skysurveyor.money.CoinBreakdown;
import dev.skysurveyor.money.Coins;
import dev.skysurveyor.money.Excluded;
import dev.skysurveyor.money.MoneyStats;
import dev.skysurveyor.money.PriceRules;
import dev.skysurveyor.money.PristineCoins;
import dev.skysurveyor.money.RareDrops;
import dev.skysurveyor.money.SessionMoney;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.money.ShaftValue.Line;
import dev.skysurveyor.money.ShaftValue.Part;
import dev.skysurveyor.money.Valuer;
import dev.skysurveyor.money.Worth;
import dev.skysurveyor.screen.JournalText.Card;
import dev.skysurveyor.screen.TableColumns.Column;
import dev.skysurveyor.settings.JournalLayout;
import dev.skysurveyor.settings.JournalSettings;
import dev.skysurveyor.settings.JournalSettings.ChartType;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.Setting;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.skills.SkillLevels;
import dev.skysurveyor.skills.XpRoad;
import dev.skysurveyor.util.Format;
import dev.skysurveyor.util.TextUtil;

import static dev.skysurveyor.screen.JournalTable.barCell;
import static dev.skysurveyor.screen.JournalTable.cell;
import static dev.skysurveyor.screen.JournalTable.tableRow;
import static dev.skysurveyor.screen.JournalText.cardValue;
import static dev.skysurveyor.screen.JournalText.clock;
import static dev.skysurveyor.screen.JournalText.coinText;
import static dev.skysurveyor.screen.JournalText.corpses;
import static dev.skysurveyor.screen.JournalText.day;
import static dev.skysurveyor.screen.JournalText.efficiency;
import static dev.skysurveyor.screen.JournalText.minedColor;
import static dev.skysurveyor.screen.JournalText.sessionNumber;
import static dev.skysurveyor.screen.JournalText.shaftCell;
import static dev.skysurveyor.screen.JournalText.slowestSpawn;
import static dev.skysurveyor.screen.JournalText.spawn;
import static dev.skysurveyor.screen.JournalText.spawnCell;
import static dev.skysurveyor.screen.ScreenParts.OVERLAY;
import static dev.skysurveyor.screen.ScreenParts.PADDING;
import static dev.skysurveyor.screen.ScreenParts.PANEL;
import static dev.skysurveyor.screen.ScreenParts.applyTooltip;
import static dev.skysurveyor.screen.ScreenParts.divider;
import static dev.skysurveyor.screen.ScreenParts.label;
import static dev.skysurveyor.screen.ScreenParts.panelWith;
import static dev.skysurveyor.screen.ScreenParts.withTips;
import static dev.skysurveyor.screen.ScreenParts.wrapped;

public final class JournalScreen extends OwoScreen {
	private enum Tab { OVERVIEW, STATS, GUIDE, PROGRESSION }

	private record StatsData(List<SessionSummary> sessions, List<JournalEntry> entries, List<MiningEntry> mining, AllTime stats,
			JournalStats.Campfires campfires, Long recentSpawn, Long allTimeSpawn) {
	}

	private record MoneyData(StatsData of, int changes, MoneyStats money, double tax, List<Worth> sessionWorths, MoneyStats mined,
			long moneyMillis, PristineCoins pristine, RareDrops rare) {
		Double perHour() {
			return SessionMoney.perHour(money, rare, moneyMillis);
		}
	}

	private record ShiftTip(FlowLayout row, List<ClientTooltipComponent> normal, List<ClientTooltipComponent> shifted) {
	}

	private static final Surface ROW_EVEN = Surface.flat(0x0DFFFFFF);
	private static final Surface ROW_DAY = Surface.flat(0x1CFFFFFF);
	private static final Surface ROW_HOVER = Surface.flat(HoverFlow.ROW);
	private static final Surface ROW_SELECTED = Surface.flat(0x26FFFFFF).and(Surface.outline(0x50FFFFFF));
	private static final Surface ROW_FOLDED = Surface.flat(0x0AFFFFFF);
	private static final int FOLD_INDEX = -2; // the "not mined" fold row, real rows use their shaft's index
	private static final Surface SLOT = Surface.flat(0xFF8B8B8B).and(Surface.outline(0xFF373737));
	private static final int BAR_GREEN = 0xCC55FF55;
	private static final int BAR_GOLD = 0xCCFFAA00;
	private static final int BAR_RED = 0xCCFF5555;
	private static final int ROW_HEIGHT = JournalTable.ROW_HEIGHT;
	private static final int GAP = 5;
	private static final int COLUMN_PADDING = 6;
	private static final int SECTION_GAP = 6;
	private static final int KEY_GAP = 6;
	private static final int TABLE_CHROME = 10 + 4 + 4;
	private static final int STATS_LEFT = 32;
	private static final int STATS_RIGHT = 27;
	private static final int STATS_NARROW = 560;
	private static final int NARROW_BAR = KeptScroll.GUTTER;
	private static final int BAR_PADDING = 4;
	private static final int BAR_GAP = 4;
	private static final int TAB_SLACK = 40;
	private static final int LOGO = 16;
	private static final String TITLE = "Surveyor /sv";
	private static final int BAR_NAME = 62;
	private static final int BAR_VALUE = 26;
	private static final int BAR_ROW_GAP = 4;
	private static final int BAR_MIN = 24;
	private static final int INDENT = 6;
	private static final int NAME_ROOM = 100;
	private static final int GROUP_BAR = 3;
	private static final int TIP_WIDTH = 200;
	private static final int DAY_GAP = 8;
	private static final int LINE_GAP = 8;
	private static final int SIDE_MIN_WIDTH = 700;
	private static final int STRIP_WIDTH = 12;
	private static final int SIDE_PADDING = 3;
	private static final String ARCHIVE = "Archive session";
	private static final int RECENT_SESSIONS = 5;
	private static final ZoneId ZONE = ZoneId.systemDefault();
	private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.ROOT);

	private List<JournalEntry> entries;
	private Long allTimeSpawn;
	private Map<String, Double> usualEfficiency;
	private List<MiningEntry> mining;
	private List<BreakEntry> breaks;
	private List<SessionSummary> sessions;
	private int seenEntries;
	private JournalEntry seenFirstEntry;
	private int seenMining;
	private MiningEntry seenFirstMining;
	private int seenBreaks;
	private BreakEntry seenFirstBreak;
	private long seenBreakAfter;
	private int seenViews;
	private Long seenActive;
	private final ItemIcons icons = new ItemIcons();
	private final ShaftNames shaftNames = ShaftNames.defaults();
	final Dropdown.Open dropdown = new Dropdown.Open();
	private final PbPanel pbs = new PbPanel(this);
	private final GuidePanel guide = new GuidePanel(this);
	private final ProgressionPanel progression = new ProgressionPanel(this);
	private final LayoutPanel layout = new LayoutPanel(this);
	private JournalLayout builtLayout;
	private final JournalTable tables = new JournalTable(font, () -> rebuild(true));
	private Tab tab;
	private boolean viewing;
	private boolean editSessions;
	private int sampleSession = -1;
	private boolean touched;
	private boolean current;
	private boolean started;
	private boolean byDay = byDaySetting();
	private int sessionIndex;
	private int selected;
	private boolean revealSelected = true;
	private KeptScroll tableScroll;
	private FlowLayout root;
	private FlowLayout detail;
	private int detailInner;
	private final List<KeptScroll> scrolls = new ArrayList<>();
	private boolean rebuildOnReturn;
	private final List<ShiftTip> shiftTips = new ArrayList<>();
	private final Map<Object, StatsData> statsCache = new HashMap<>();
	private final Map<Object, MoneyData> moneyCache = new HashMap<>();
	private final Picked<Long> picked = new Picked<>();
	private boolean pickedStats;
	private final PickTable<Long> sessionRows = new PickTable<>(picked, this::plainSurface);
	private final Picked<Long> pickedShafts = new Picked<>();
	private final PickTable<Long> shaftRows = new PickTable<>(pickedShafts, this::plainSurface);
	private double dragY = Double.NaN;
	private boolean showArchived;
	private List<Long> undo;
	private final SessionFields fields = new SessionFields();
	private final GroupPopup groupPopup = new GroupPopup(() -> {
		if (!dropdown.close()) rebuild(true);
	});
	private int[] shaftOrder = new int[0];
	private int shaftGutter;
	private final Set<Long> openFolds = new HashSet<>();
	private int foldAt = -1;
	private List<Long> foldKeys = List.of();
	private Set<Integer> foldIndexes = Set.of();
	private Columns statsColumns;
	private int statsColumnsWidth = -1;
	private boolean shiftShown;
	private int moneyChanges = Surveyor.MONEY.changes();
	private boolean stripOpen;
	private KeptScroll sideScroll;
	private Double keptSideOffset;

	public JournalScreen() {
		super(Component.literal("Shaft Journal"));
		snapshot();
		apply(JournalRefresh.opened(sessions, seenActive));
		tab = Tab.OVERVIEW;
		Surveyor.GUIDE.refresh();
	}

	public static JournalScreen onProgression() {
		Surveyor.MONEY.refresh();
		JournalScreen screen = new JournalScreen();
		screen.tab = Tab.PROGRESSION;
		return screen;
	}

	private void snapshot() {
		JournalRun journal = Surveyor.JOURNAL;
		seenEntries = journal.entryCount();
		seenFirstEntry = journal.firstEntry();
		seenMining = journal.miningCount();
		seenFirstMining = journal.firstMining();
		seenBreaks = journal.breakCount();
		seenFirstBreak = journal.firstBreak();
		seenBreakAfter = breakAfter();
		seenViews = journal.views();
		seenActive = activeId();
		boolean all = showArchived && !journal.archived().isEmpty();
		entries = all ? journal.allEntries() : journal.entries();
		allTimeSpawn = JournalStats.averageSearch(all ? journal.entries() : entries);
		usualEfficiency = EfficiencyStats.usual(journal.entries());
		mining = all ? journal.allMining() : journal.mining(0);
		breaks = all ? journal.allBreaks() : journal.breaks();
		sessions = JournalStats.sessions(entries, mining, breaks, seenBreakAfter, journal.sessionBook());
	}

	private static long breakAfter() {
		return journalSettings().tracking().breakMillis();
	}

	private static Long activeId() {
		Journal.Session active = Surveyor.JOURNAL.activeSession(System.currentTimeMillis());
		return active == null ? null : active.id();
	}

	private boolean journalChanged() {
		JournalRun journal = Surveyor.JOURNAL;
		return journal.entryCount() != seenEntries || journal.firstEntry() != seenFirstEntry || journal.miningCount() != seenMining
				|| journal.firstMining() != seenFirstMining || journal.breakCount() != seenBreaks || journal.firstBreak() != seenFirstBreak || journal.views() != seenViews
				|| !Objects.equals(activeId(), seenActive) || breakAfter() != seenBreakAfter;
	}

	private boolean busy() {
		if (pbs.busy() || dropdown.isOpen() || layout.busy() || picked.dragging() || pickedShafts.dragging()) return true;
		return typing();
	}

	private boolean typing() {
		FocusHandler focus = root == null ? null : root.focusHandler();
		UIComponent focused = focus == null ? null : focus.focused();
		return (focused instanceof TextBoxComponent || focused instanceof TextAreaComponent) && focused.root() == root;
	}

	private void takeChanges() {
		List<SessionSummary> before = sessions;
		JournalRefresh.View view = new JournalRefresh.View(sessionIndex, selected, viewing, current, started);
		JournalEntry shown = selectedEntry();
		snapshot();
		picked.retain(sessions.stream().map(SessionSummary::id).toList());
		if (picked.isEmpty()) pickedStats = false;
		apply(JournalRefresh.after(before, sessions, view, seenActive, !touched));
		pickedShafts.retain(viewing && sessionIndex >= 0 && sessionIndex < sessions.size()
				? sessions.get(sessionIndex).entries().stream().map(JournalEntry::enteredAt).toList()
				: List.of());
		if (!Objects.equals(selectedEntry(), shown)) revealSelected = true;
		pbs.forget();
		statsCache.clear();
		moneyCache.clear();
		moneyChanges = Surveyor.MONEY.changes();
	}

	private void apply(JournalRefresh.View view) {
		sessionIndex = view.sessionIndex();
		selected = view.selected();
		viewing = view.viewing();
		current = view.current();
		started = view.started();
	}

	@Override
	protected void onTick() {
		if ((picked.dragging() || pickedShafts.dragging()) && tableScroll != null && !Double.isNaN(dragY) && tableScroll.nudge(dragY)) dragPick();
		// Caxton cancels onValueChange, so owo's onChanged never fires: poll the text
		pbs.updatePreview();
		if (tab == Tab.GUIDE && !viewing) guide.poll();
		if (tab == Tab.PROGRESSION && !viewing) progression.poll();
		if (fields.poll()) {
			rebuild(true);
			return;
		}
		if (byDayChanged()) {
			rebuild();
			return;
		}
		if (journalChanged() && !busy()) {
			takeChanges();
			rebuild(true);
			return;
		}
		if (!journalLayout().equals(builtLayout) && !busy()) {
			rebuild(true);
			return;
		}
		if (tab == Tab.GUIDE && !viewing) Surveyor.GUIDE.refresh();
		if (tab == Tab.GUIDE && !viewing && guide.stale() && !busy()) {
			rebuild(true);
			return;
		}
		if (tab == Tab.PROGRESSION && !viewing) Surveyor.PROGRESSION_ROWS.refresh();
		if (tab == Tab.PROGRESSION && !viewing && progression.stale() && !busy()) {
			rebuild(true);
			return;
		}
		int changes = Surveyor.MONEY.changes();
		if (changes == moneyChanges || busy()) return;
		moneyChanges = changes;
		rebuild(true);
	}

	@Override
	protected boolean onKey(KeyEvent key) {
		if (key.isEscape() && stepBack()) return true;
		if (key.isSelectAll() && pickAll()) return true;
		if (key.isConfirmation() && fields.nameFocused()) {
			rebuild(true);
			return true;
		}
		if (key.isConfirmation() && groupPopup.nameFocused()) {
			if (groupPopup.editing()) dropdown.close();
			else groupPopup.group();
			return true;
		}
		if (key.isConfirmation() && tab == Tab.GUIDE && !viewing && guide.enter()) return true;
		if (key.isConfirmation() && tab == Tab.PROGRESSION && !viewing && progression.enter()) return true;
		if (arrowKey(key)) return true;
		return super.onKey(key);
	}

	private boolean arrowKey(KeyEvent key) {
		boolean sideways = key.isLeft() || key.isRight();
		if (!sideways && !key.isUp() && !key.isDown()) return false;
		if (detail == null || busy() || stripOpen && width < SIDE_MIN_WIDTH) return false;
		if (sideways) {
			if (!viewing) return false;
			int target = key.isLeft() ? sessionIndex + 1 : sessionIndex - 1;
			if (target >= 0 && target < sessions.size()) showSession(target);
			return true;
		}
		int position = -1;
		for (int i = 0; i < shaftOrder.length; i++) {
			if (shaftOrder[i] == selected) position = i;
		}
		int next = position < 0 ? (key.isDown() ? 0 : shaftOrder.length - 1) : position + (key.isDown() ? 1 : -1);
		if (next < 0 || next >= shaftOrder.length || next == position) return true;
		select(shaftOrder[next]);
		if (tableScroll != null) tableScroll.reveal(next * ROW_HEIGHT, (next + 1) * ROW_HEIGHT, ROW_HEIGHT);
		return true;
	}

	private boolean pickAll() {
		if (layout.editing() || typing() || picked.dragging() || pickedShafts.dragging()) return false;
		if (viewing && !shaftRows.order().isEmpty()) {
			pickedShafts.pickAll(shaftRows.order(), false);
		} else if (!viewing && tab == Tab.OVERVIEW && !sessionRows.order().isEmpty()) {
			picked.pickAll(sessionRows.order(), false);
		} else {
			return false;
		}
		rebuild(true);
		return true;
	}

	private boolean stepBack() {
		if (dropdown.close()) return true;
		if (layout.close()) {
			rebuild(true);
			return true;
		}
		if (!viewing && tab == Tab.GUIDE && (guide.enter() || guide.stepBack())) return true;
		if (!viewing && tab == Tab.PROGRESSION && (progression.enter() || progression.stepBack())) return true;
		if (!viewing && tab == Tab.STATS && pbs.stepBack()) {
			rebuild(true);
			return true;
		}
		if (!viewing && tab == Tab.OVERVIEW && !picked.isEmpty()) {
			picked.clear();
		} else if (viewing && !pickedShafts.isEmpty()) {
			pickedShafts.clear();
		} else if (stripOpen && width < SIDE_MIN_WIDTH && viewing) {
			stripOpen = false;
		} else if (viewing && detail != null && selected >= 0) {
			select(selected);
			return true;
		} else if (viewing) {
			back();
			return true;
		} else {
			return false;
		}
		rebuild(true);
		return true;
	}

	@Override
	protected void onRemoved() {
		// saveTyped() lets go of the boxes, so coming back needs new ones
		rebuildOnReturn = guide.hasFields();
		guide.saveTyped();
		fields.save();
		groupPopup.save();
	}

	@Override
	protected void build(FlowLayout root) {
		this.root = root;
		root.surface(Surface.VANILLA_TRANSLUCENT);
		root.padding(Insets.of(PADDING));
		// no gap on the root: owo counts overlays in it too and the page jumps, so the parts have margins
		rebuild();
	}

	@Override
	protected void refill(boolean resized) {
		boolean back = rebuildOnReturn;
		rebuildOnReturn = false;
		boolean journal = journalChanged() && !busy();
		if (journal) takeChanges();
		if (byDayChanged()) rebuild();
		else if (journal || back || resized) rebuild(true);
	}

	private boolean byDayChanged() {
		if (byDaySetting() == byDay) return false;
		byDay = byDaySetting();
		moneyChanges = Surveyor.MONEY.changes();
		return true;
	}

	private static boolean byDaySetting() {
		return journalSettings().byDay();
	}

	private static JournalSettings journalSettings() {
		return Surveyor.SETTINGS.get().journal();
	}

	private static JournalLayout journalLayout() {
		return Surveyor.SETTINGS.get().journalLayout();
	}

	private void editLayout(LayoutPanel.Which part) {
		layout.open(part);
		editSessions = part == LayoutPanel.Which.SESSIONS;
		sampleSession = -1;
		picked.clear();
		pickedShafts.clear();
		rebuild(true);
	}

	private static void changeJournal(UnaryOperator<JournalSettings> change) {
		Surveyor.SETTINGS.change(s -> s.withJournal(change.apply(s.journal())));
	}

	private void rebuild() {
		rebuild(false);
	}

	void rebuild(boolean keepScroll) {
		// a click can rebuild before poll() sees the box lose focus, so save what's typed first
		guide.saveTyped();
		fields.save();
		fields.forget();
		List<KeptScroll> before = keepScroll ? List.copyOf(scrolls) : List.of();
		List<Double> offsets = before.stream().map(KeptScroll::offset).toList();
		scrolls.clear();
		buildScreen();
		if (before.isEmpty()) return;
		List<String> tags = scrolls.stream().map(KeptScroll::tag).toList();
		if (before.stream().map(KeptScroll::tag).toList().equals(tags)) {
			for (int i = 0; i < offsets.size(); i++) scrolls.get(i).offset(offsets.get(i));
			return;
		}
		// a side list that came or went shifts the others, so match them by tag
		for (int i = 0; i < before.size(); i++) {
			String tag = before.get(i).tag();
			if (tag == null || tags.indexOf(tag) != tags.lastIndexOf(tag)) continue;
			int now = tags.indexOf(tag);
			if (now >= 0) scrolls.get(now).offset(offsets.get(i));
		}
	}

	KeptScroll scroll(Sizing horizontalSizing, Sizing verticalSizing, FlowLayout child) {
		KeptScroll scroll = new KeptScroll(horizontalSizing, verticalSizing, child);
		scrolls.add(scroll);
		return scroll;
	}

	private void buildScreen() {
		if (showArchived && !viewing && tab != Tab.OVERVIEW) {
			showArchived = false;
			takeChanges();
		}
		sideScroll = null;
		pbs.beforeBuild();
		layout.beforeBuild();
		builtLayout = journalLayout();
		boolean atTable = viewing ? !editSessions : tab == Tab.OVERVIEW && editSessions && !entries.isEmpty();
		if (!atTable) layout.close();
		// owo keeps a removed box focused, so let go of it first
		if (root.focusHandler() != null) root.focusHandler().focus(null, null);
		root.clearChildren();
		shiftTips.clear();
		detail = null;
		tableScroll = null;
		root.child(topBar());
		FlowLayout content = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		content.gap(GAP);
		content.margins(Insets.top(GAP));
		if (entries.isEmpty() && !viewing && tab == Tab.OVERVIEW && started) {
			sessionStarted(content);
		} else if (entries.isEmpty() && tab != Tab.GUIDE && tab != Tab.PROGRESSION) {
			content.child(panelWith(noShafts(), Sizing.fill(100), Sizing.content()));
		} else {
			if (viewing) buildSessionTab(content);
			else switch (tab) {
				case OVERVIEW -> {
					if (started) sessionStarted(content);
					buildOverviewTab(content);
				}
				case STATS -> buildStatsTab(content);
				case GUIDE -> guide.build(content, width);
				case PROGRESSION -> progression.build(content, width);
			}
		}
		// the content is built before the bar, which shows the menus Progression finds while building
		root.child(pageBar());
		root.child(content);
		if (!viewing && tab == Tab.STATS) pbs.buildBuilder(root);
		if (!viewing && tab == Tab.GUIDE) guide.refocus(root.focusHandler());
		if (!viewing && tab == Tab.PROGRESSION) progression.refocus(root.focusHandler());
		dropdown.attach(root, width, height);
		revealSelected = false;
	}

	private FlowLayout pageBar() {
		int room = width - 2 * PADDING;
		PageBar bar = new PageBar(font, room);
		boolean guideTab = !viewing && tab == Tab.GUIDE;
		if (!viewing && tab == Tab.OVERVIEW) archiveButtons(bar);
		if (!entries.isEmpty() && (viewing || tab == Tab.OVERVIEW)) bar.right(editButton());
		bar.right(guideTab ? guide.help() : PageBar.help(() -> dropdown.isOpen(PageBar.HELP), b -> {
			Dropdown.Anchor anchor = Dropdown.Anchor.of(b);
			dropdown.toggle(PageBar.HELP, b, () -> PageBar.helpCard(font, help(), anchor, height));
		}));
		if (viewing) {
			sessionButtons(bar);
		} else switch (tab) {
			case OVERVIEW -> {
				bar.word(PageBar.LIST, null);
				bar.left(dayChoice("By day", true));
				bar.left(dayChoice("By session", false));
			}
			case STATS -> rangeButtons(bar);
			case GUIDE -> guide.ranges(bar);
			case PROGRESSION -> progression.menus(bar);
		}
		FlowLayout built = bar.build();
		built.margins(Insets.top(GAP));
		return built;
	}

	private ButtonComponent dayChoice(String text, boolean value) {
		return PageBar.choice(text, byDay == value, null, () -> {
			changeJournal(j -> j.withByDay(value));
			if (byDayChanged()) rebuild();
		});
	}

	private void archiveButtons(PageBar bar) {
		if (undo != null) {
			List<Long> ids = undo;
			bar.right(label("§7Archived " + ids.size()));
			bar.right(PageBar.button("Undo", null, () -> archive(Surveyor.JOURNAL.archived().without(ids), null)));
		}
		int count = Surveyor.JOURNAL.archived().sessions().size();
		if (count == 0) return;
		bar.right(PageBar.button((showArchived ? "Hide archived (" : "Show archived (") + count + ")", null, () -> {
			showArchived = !showArchived;
			picked.clear();
			takeChanges();
			rebuild(true);
		}));
	}

	private ButtonComponent editButton() {
		return PageBar.button((layout.editing() ? "§e" : "§f") + "Edit layout", null, () -> {
			if (layout.close()) rebuild(true);
			else editLayout(viewing ? LayoutPanel.Which.CARD : LayoutPanel.Which.SESSIONS);
		});
	}

	private void sessionButtons(PageBar bar) {
		ButtonComponent back = PageBar.button(backText(), null, this::back);
		bar.left(back);
		bar.left(arrow("<", sessionIndex < sessions.size() - 1, () -> showSession(sessionIndex + 1)));
		int room = bar.room() - fixedWidth(back) - 2 * PageBar.SQUARE - 5 * PageBar.GAP;
		int widest = sessions.stream().mapToInt(s -> font.width(sessionRange(s, room))).max().orElse(0);
		LabelComponent date = label("§f" + sessionRange(sessions.get(sessionIndex), room));
		date.horizontalSizing(Sizing.fixed(widest + 4));
		date.horizontalTextAlignment(HorizontalAlignment.CENTER);
		bar.left(date);
		bar.left(arrow(">", sessionIndex > 0, () -> showSession(sessionIndex - 1)));
	}

	private static ButtonComponent arrow(String text, boolean active, Runnable click) {
		ButtonComponent arrow = PageBar.button(text, null, click);
		arrow.horizontalSizing(Sizing.fixed(PageBar.SQUARE));
		arrow.active(active);
		return arrow;
	}

	private List<String> help() {
		if (!viewing && tab == Tab.PROGRESSION) return progression.help();
		if (layout.editing()) return List.of("§fDrag §7a title or a name to move it", "§fDrop §7it on the free room to put it on the other side");
		if (viewing) {
			List<String> lines = new ArrayList<>(List.of("§fClick §7a shaft for details", "§fRight-drag §7over shafts to add them up, §fEsc §7clears",
					"§fArrow keys §7for other sessions and shafts", "§fHover §7a column for what it counts"));
			if (shaftGutter > 0) lines.add(2, "§fClick §7an orange Flask line to add its shafts up");
			return lines;
		}
		if (tab == Tab.OVERVIEW) {
			return List.of("§fClick §7a session to open it", "§fRight-drag §7over sessions to add them up, §fEsc §7clears",
					"§fClick §7a group's bar to pick it, §fright-click §7to edit it", "§fHover §7a column for what it counts");
		}
		return List.of("§fHover §7a row for details", pbs.editing() ? "§fDrag §7the grips to reorder your PBs" : "§fClick §7a PB to open it");
	}

	private FlowLayout topBar() {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		bar.surface(PANEL);
		bar.padding(Insets.of(BAR_PADDING));
		bar.gap(BAR_GAP);
		bar.verticalAlignment(VerticalAlignment.CENTER);
		FlowLayout title = UIContainers.horizontalFlow(Sizing.fixed(LOGO + 3 + font.width(TITLE)), Sizing.content());
		title.gap(3);
		title.verticalAlignment(VerticalAlignment.CENTER);
		title.margins(Insets.of(0, 0, 2, 8));
		title.child(logo());
		title.child(label("§f" + TITLE.replace("/sv", "§7/sv")));
		List<ButtonComponent> tabs = tabs(true);
		IconButton editHud = IconButton.item(Component.literal("Edit HUD"), ItemSprite.ARMOR_STAND,
				b -> minecraft.gui.setScreen(new EditHudScreen(this, Surveyor.HUD)));
		IconButton settings = IconButton.item(Component.literal("§fSettings"), ItemSprite.COMMAND_BLOCK,
				b -> minecraft.gui.setScreen(new SettingsScreen(this)));
		settings.margins(Insets.left(6));
		List<UIComponent> items = new ArrayList<>(tabs);
		items.add(settings);
		items.add(editHud);
		if (barRoom(items) >= fixedWidth(title) + BAR_GAP) {
			bar.child(title);
		} else {
			if (barRoom(items) < TAB_SLACK) {
				tabs = tabs(false);
				items = new ArrayList<>(tabs);
				items.add(settings);
				items.add(editHud);
			}
			if (barRoom(items) < TAB_SLACK) {
				settings.text(Component.empty());
				settings.tooltip(List.of(Component.literal("§fSettings")));
				editHud.text(Component.empty());
				editHud.tooltip(List.of(Component.literal("§fEdit HUD")));
			}
		}
		tabs.forEach(bar::child);
		bar.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
		bar.child(settings);
		bar.child(editHud);
		return bar;
	}

	private List<ButtonComponent> tabs(boolean wip) {
		return List.of(tabButton("Overview", Tab.OVERVIEW), tabButton("Stats", Tab.STATS), tabButton(wip ? "Calculator §7(WIP)" : "Calculator", Tab.GUIDE),
				tabButton("Progression", Tab.PROGRESSION));
	}

	private UIComponent logo() {
		return ItemSprite.SPYGLASS.component();
	}

	private void back() {
		pickedShafts.clear();
		viewing = false;
		stripOpen = false;
		touched = true;
		rebuild();
	}

	private String backText() {
		return tab == Tab.STATS ? "‹ Stats" : "‹ All sessions";
	}

	private ButtonComponent tabButton(String name, Tab target) {
		Component text = Component.literal((tab == target ? "§e" : "§f") + name);
		ItemSprite icon = switch (target) {
			case OVERVIEW -> ItemSprite.COMPASS;
			case STATS -> ItemSprite.GOLDEN_PICKAXE;
			case GUIDE -> ItemSprite.EMERALD;
			case PROGRESSION -> ItemSprite.UPGRADE;
		};
		IconButton button = IconButton.item(text, icon, b -> {
			viewing = false;
			stripOpen = false;
			touched = true;
			pbs.closeBuilder();
			guide.leaveTab();
			dropdown.close();
			tab = target;
			rebuild();
		});
		if (target == Tab.GUIDE) button.tooltip(List.of(Component.literal("§fWhat mining a shaft makes over leaving it")));
		return button;
	}

	private FlowLayout noShafts() {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		panel.gap(4);
		panel.child(wrapped("§fNo shafts yet"));
		if (tab == Tab.STATS) {
			panel.child(wrapped("§7Fills in from your first shaft."));
		} else {
			panel.child(wrapped("§7Each shaft shows up here when you leave it."));
		}
		return panel;
	}

	private void sessionStarted(FlowLayout content) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		panel.gap(4);
		panel.child(wrapped("§7Session started. It shows up here after your first shaft."));
		long now = System.currentTimeMillis();
		Journal.Session active = Surveyor.JOURNAL.activeSession(now);
		List<MiningEntry> outside = active == null ? List.of() : mining.stream().filter(m -> m.sessionId() == active.id()).toList();
		List<BreakEntry> paused = active == null ? List.of() : breaks.stream().filter(b -> b.sessionId() == active.id()).toList();
		Double coins = active == null ? null : Surveyor.MONEY.sessionMoney().live(active.id(), List.of(), outside, paused, seenBreakAfter, now, null)
				.outside();
		if (coins != null && Math.round(coins) != 0) panel.child(wrapped("§7Mined outside shafts so far " + CoinBreakdown.coins(coins)));
		content.child(panelWith(panel, Sizing.fill(100), Sizing.content()));
	}

	private void showSession(int index) {
		touched = true;
		pickedShafts.clear();
		sessionIndex = index;
		selected = -1;
		revealSelected = true;
		viewing = true;
		stripOpen = false;
		rebuild();
	}

	void openShaft(JournalEntry entry) {
		for (int i = 0; i < sessions.size(); i++) {
			int index = sessions.get(i).entries().indexOf(entry);
			if (index >= 0) {
				pickedShafts.clear();
				sessionIndex = i;
				selected = index;
				viewing = true;
				touched = true;
				revealSelected = true;
				rebuild();
				return;
			}
		}
	}

	public void openSession(SessionSummary session) {
		int index = indexOf(session.id());
		if (index >= 0) showSession(index);
	}

	private void revealSelected() {
		if (tableScroll == null) return;
		for (int position = 0; position < shaftOrder.length; position++) {
			if (shaftOrder[position] != selected) continue;
			int top = position * ROW_HEIGHT + (foldAt >= 0 && position >= foldAt ? ROW_HEIGHT + 1 : 0);
			tableScroll.reveal(top, top + ROW_HEIGHT, ROW_HEIGHT);
			return;
		}
	}

	private JournalEntry selectedEntry() {
		if (sessionIndex < 0 || sessionIndex >= sessions.size()) return null;
		List<JournalEntry> shafts = sessions.get(sessionIndex).entries();
		return selected >= 0 && selected < shafts.size() ? shafts.get(selected) : null;
	}

	private void buildSessionTab(FlowLayout content) {
		SessionSummary session = sessions.get(sessionIndex);
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		Worth worth = money.of(session);
		MoneyStats sessionMoney = money.breakdown(session);

		FlowLayout main = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fill(100));
		main.gap(GAP);
		boolean side = width >= SIDE_MIN_WIDTH;
		List<String> sideCoins = side || stripOpen ? sessions.stream().map(s -> coinText(money.of(s).coins())).toList() : null;
		int sideWidth = side ? sideListWidth(sideCoins) : STRIP_WIDTH;
		main.child(side ? sideList(sideWidth, sideCoins) : strip());

		long slowest = slowestSpawn(session.entries());
		int detailWidth = Math.clamp(width * (side ? 25 : 30) / 100, 140, 230);
		if (pickedShafts.size() >= 2) detailWidth = Math.max(detailWidth, Math.min(200, width / 2 - PADDING));
		SessionMoney withSales = Surveyor.MONEY.sessionMoney();
		List<Double> shaftCoins = session.entries().stream().map(withSales::withSales).toList();
		boolean editing = layout.editing();
		List<String> defaults = JournalLayout.SHAFTS;
		List<Column> chosen = TableColumns.picked(TableColumns.SHAFTS, journalLayout().shaftList(), defaults);
		List<JournalEntry> shafts = session.entries();
		List<FlaskUse.Stretch> stretches = editing ? List.of() : FlaskUse.stretches(shafts);
		shaftGutter = stretches.isEmpty() ? 0 : FlaskLine.GUTTER;
		boolean grouped = journalSettings().groupNotMined();
		// played order, the sorted one needs the columns this helps to measure
		NotMined.Split played = NotMined.split(shafts, IntStream.range(0, shafts.size()).toArray(), grouped);
		NotMined.Sums sums = played == null ? null : NotMined.sums(shafts, played.fold(), shaftCoins, Surveyor.MONEY.excluded()::has);
		boolean foldOpen = played != null && openFolds.contains(session.id());
		List<Column> measured = new ArrayList<>();
		// without the fold row's corpses, used below when they would cost a column
		List<Column> bare = new ArrayList<>();
		String chosenLabel = foldLabelKey(chosen);
		for (Column column : chosen) {
			List<String> texts = shaftTexts(column.key(), session, shaftCoins, worth);
			if (!editing && TableColumns.leavesWhenEmpty(column.key(), defaults) && texts.stream().allMatch(TableColumns.NONE::equals)) continue;
			int widest = column.key().equals("spawn") ? tables.barCellWidth(texts) : tables.widest(texts);
			if (column.key().equals("corpses")) bare.add(tables.measure(column, widest));
			if (sums != null) {
				widest = Math.max(widest, column.key().equals(chosenLabel)
						? Math.max(font.width(foldLabel(sums, true)), font.width(foldLabel(sums, false)))
						: font.width(foldText(column.key(), sums)));
				if (column.key().equals("shaft")) {
					for (int i : played.fold()) widest = Math.max(widest, INDENT + font.width(shaftCell(shafts.get(i))));
				}
			}
			measured.add(tables.measure(column, widest));
			if (!column.key().equals("corpses")) bare.add(tables.measure(column, widest));
		}
		int tableRoom = width - 2 * PADDING - 2 * GAP - sideWidth - detailWidth - TABLE_CHROME - shaftGutter;
		TableColumns.Fit fit = JournalTable.fit(measured, defaults, tableRoom, editing);
		if (sums != null) {
			TableColumns.Fit narrow = JournalTable.fit(bare, defaults, tableRoom, editing);
			if (narrow.dropped().size() < fit.dropped().size() || used(fit) > tableRoom && used(narrow) < used(fit)) fit = narrow;
		}
		List<Column> columns = fit.columns();
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		int[] order = JournalTable.shaftOrder(shafts, shaftCoins, columns);
		NotMined.Split split = NotMined.split(shafts, order, grouped);
		int[] top = split == null ? order : split.mined();
		int[] fold = split == null ? new int[0] : split.fold();
		shaftOrder = foldOpen ? IntStream.concat(Arrays.stream(top), Arrays.stream(fold)).toArray() : top;
		foldAt = split == null ? -1 : top.length;
		foldKeys = Arrays.stream(fold).mapToObj(i -> shafts.get(i).enteredAt()).toList();
		foldIndexes = foldOpen ? Arrays.stream(fold).boxed().collect(Collectors.toSet()) : Set.of();
		Excluded excluded = Surveyor.MONEY.excluded();
		shaftRows.startRows();
		List<FlowLayout> topRows = new ArrayList<>();
		List<FlowLayout> foldRows = new ArrayList<>();
		for (int position = 0; position < top.length; position++) {
			topRows.add(shaftRow(columns, session, position, top[position], false, slowest, shaftCoins, excluded));
		}
		topRows.forEach(rows::child);
		if (split != null) {
			rows.child(divider());
			FlowLayout foldRow = foldRow(columns, session, sums, foldOpen, excluded);
			rows.child(foldRow);
			for (int k = 0; k < fold.length; k++) {
				if (foldOpen) foldRows.add(shaftRow(columns, session, top.length + k, fold[k], true, slowest, shaftCoins, excluded));
				else shaftRows.add(shafts.get(fold[k]).enteredAt(), foldRow, top.length, FOLD_INDEX);
			}
			foldRows.forEach(rows::child);
		}
		shaftRows.endRows();
		// a line joins shafts played in a row, and those only sit together in time order
		if (timeOrder(order)) {
			flaskLines(topRows, top, stretches, shafts);
			flaskLines(foldRows, fold, stretches, shafts);
		}
		if (!session.mining().isEmpty()) outsideRow(rows, columns, session, sessionMoney);
		long stashed = Surveyor.JOURNAL.stashed(session.id());
		if (stashed > 0) {
			LabelComponent note = wrapped("§7" + Coins.whole(stashed) + " items went to the stash (a sack is full). Not counted.");
			note.margins(Insets.of(4, 0, 2, 0));
			rows.child(note);
		}
		main.child(table(columns, rows, true, editing ? null : () -> editLayout(LayoutPanel.Which.SHAFTS), shaftGutter));
		if (editing) layout.table(LayoutPanel.Which.SHAFTS, tables.titles(), tables.freeRoom(), tables::sortShafts);
		if (revealSelected) revealSelected();

		if (editing) {
			detail = null;
			main.child(layout.build(detailWidth, "The same for every session", List.of(cardPart(session), shaftPart(session, fit, shaftCoins))));
		} else if (pickedShafts.size() >= 2) {
			detail = null;
			main.child(PickedPanel.build(font, detailWidth, shaftsPanel(session), () -> {
				pickedShafts.clear();
				rebuild(true);
			}, body -> scroll(Sizing.fill(100), Sizing.fill(100), body)));
		} else {
			detail = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
			detail.gap(2);
			detailInner = detailWidth - 2 * COLUMN_PADDING;
			KeptScroll detailScroll = scroll(Sizing.fixed(detailWidth), Sizing.fill(100), detail);
			detailScroll.tag("detail");
			detailScroll.surface(PANEL);
			detailScroll.paddedWithBar(COLUMN_PADDING);
			main.child(detailScroll);
		}
		StackLayout area = UIContainers.stack(Sizing.fill(100), Sizing.expand());
		area.child(main);
		if (!side && stripOpen) {
			BoxComponent dim = UIComponents.box(Sizing.fill(100), Sizing.fill(100));
			dim.color(Color.ofArgb(0x66000000));
			dim.fill(true);
			dim.mouseDown().subscribe((event, doubleClick) -> {
				stripOpen = false;
				rebuild(true);
				return true;
			});
			area.child(dim);
			FlowLayout list = sideList(sideListWidth(sideCoins), sideCoins);
			list.surface(OVERLAY);
			area.child(list);
		}
		content.child(area);
		fillDetail();
	}

	private FlowLayout shaftRow(List<Column> columns, SessionSummary session, int position, int i, boolean inFold, long slowest,
			List<Double> shaftCoins, Excluded excluded) {
		JournalEntry entry = session.entries().get(i);
		FlowLayout row = row(position, i);
		FlaskLine.gutter(row, shaftGutter);
		for (Column column : columns) {
			row.child(switch (column.key()) {
				case "spawn" -> barCell(column, entry.searchMillis(), slowest, allTimeSpawn);
				case "mined" -> minedCell(column, entry);
				case "eff" -> efficiencyCell(column, entry);
				case "shaft" -> inFold ? indented(column, shaftCell(entry)) : cell(column, shaftCell(entry));
				default -> cell(column, shaftText(column.key(), entry, i, shaftCoins.get(i)));
			});
		}
		if (excluded.has(entry)) excludedLook(row);
		long key = entry.enteredAt();
		shaftRows.add(key, row, position, i);
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (layout.editing()) {
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) select(i);
				return true;
			}
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				if (pickedShafts.isEmpty()) {
					select(i);
				} else {
					pickedShafts.clear();
					selected = i;
					rebuild(true);
				}
				return true;
			}
			if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
			dragY = Double.NaN;
			shaftRows.down(key, event.hasControlDown(), event.hasShiftDown());
			return true;
		});
		return row;
	}

	private LabelComponent efficiencyCell(Column column, JournalEntry entry) {
		Double usual = usualEfficiency.get(entry.shaftType());
		LabelComponent cell = cell(column, efficiency(entry, usual));
		if (EfficiencyStats.slow(Efficiency.shown(entry.mining()), usual)) cell.tooltip(usualLine(entry, usual));
		return cell;
	}

	private Component usualLine(JournalEntry entry, double usual) {
		return Component.literal("§7Usual for " + shaftNames.name(entry.shaftType()) + ": §f" + Format.percent(usual));
	}

	private static boolean timeOrder(int[] order) {
		boolean up = true;
		boolean down = true;
		for (int k = 1; k < order.length; k++) {
			if (order[k] < order[k - 1]) up = false;
			else down = false;
		}
		return up || down;
	}

	private void flaskLines(List<FlowLayout> block, int[] indexes, List<FlaskUse.Stretch> stretches, List<JournalEntry> shafts) {
		for (int p = 0; p < block.size(); p++) {
			FlaskUse.Stretch stretch = stretchOf(stretches, indexes[p]);
			if (stretch == null) continue;
			boolean top = p == 0 || !stretch.has(indexes[p - 1]);
			boolean bottom = p == block.size() - 1 || !stretch.has(indexes[p + 1]);
			List<Long> keys = shafts.subList(stretch.first(), stretch.last() + 1).stream().map(JournalEntry::enteredAt).toList();
			FlaskLine.add(block.get(p), top, bottom, stretch.size(), add -> {
				pickedShafts.pickAll(keys, add);
				if (pickedShafts.size() == 1) selected = shaftIndex(pickedShafts.keys().iterator().next());
				rebuild(true);
			});
		}
	}

	private static FlaskUse.Stretch stretchOf(List<FlaskUse.Stretch> stretches, int index) {
		for (FlaskUse.Stretch stretch : stretches) {
			if (stretch.has(index)) return stretch;
		}
		return null;
	}

	private FlowLayout foldRow(List<Column> columns, SessionSummary session, NotMined.Sums sums, boolean open, Excluded excluded) {
		FlowLayout row = row(foldAt, FOLD_INDEX);
		FlaskLine.gutter(row, shaftGutter);
		String labelKey = foldLabelKey(columns);
		for (Column column : columns) {
			String text = column.key().equals(labelKey) ? foldLabel(sums, open) : foldText(column.key(), sums);
			LabelComponent cell = cell(column, column.key().equals("corpses") ? fitCorpses(sums.corpses(), column.total()) : text);
			if (column.key().equals("corpses") && font.width(text) > column.total()) cell.tooltip(Component.literal(text));
			row.child(cell);
		}
		List<JournalEntry> in = session.entries().stream().filter(e -> foldKeys.contains(e.enteredAt())).toList();
		if (!in.isEmpty() && in.stream().allMatch(excluded::has)) excludedLook(row, EXCLUDED_FOLD_TIP);
		long id = session.id();
		row.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				if (!openFolds.remove(id)) openFolds.add(id);
				rebuild(true);
				return true;
			}
			if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
			if (layout.editing()) return true;
			if (!open) {
				dragY = Double.NaN;
				shaftRows.down(foldKeys.getFirst(), event.hasControlDown(), event.hasShiftDown());
			} else if (!pickedShafts.isEmpty()) {
				pickedShafts.clear();
				rebuild(true);
			} else {
				excludeAll(in);
			}
			return true;
		});
		return row;
	}

	private static int used(TableColumns.Fit fit) {
		return TableColumns.needed(fit.columns().stream().filter(c -> !TableColumns.free(c)).toList(), JournalTable.COLUMN_GAP);
	}

	private static String foldLabelKey(List<Column> columns) {
		List<String> keys = TableColumns.keys(columns);
		if (keys.contains("shaft")) return "shaft";
		return keys.stream().filter(k -> !k.equals("number") && !k.equals(LayoutEdit.RIGHT)).findFirst().orElse(keys.isEmpty() ? "" : keys.getFirst());
	}

	private String fitCorpses(Map<String, JournalStats.CorpseCount> counts, int room) {
		String shown = "";
		for (CorpseCounts.Part part : CorpseCounts.parts(counts)) {
			String next = (shown.isEmpty() ? "" : shown + " ") + "§" + part.color() + part.text();
			if (!shown.isEmpty() && font.width(next) > room) break;
			shown = next;
		}
		return shown.isEmpty() ? TableColumns.NONE : shown;
	}

	private static String foldLabel(NotMined.Sums sums, boolean open) {
		return "§7" + (open ? "▼ " : "▶ ") + sums.shafts() + " not mined";
	}

	private static String foldText(String key, NotMined.Sums sums) {
		return switch (key) {
			case "time" -> "§7" + clock(sums.firstEntered());
			case "spawn" -> sums.spawn() == null ? TableColumns.NONE : "§7" + Format.duration(sums.spawn());
			case "inside" -> "§7" + Format.duration(sums.inside());
			case "corpses" -> corpses(sums.corpses());
			case "powder" -> "§7" + Format.number(sums.powder());
			case "coins" -> coinText(sums.coins());
			case "campfire" -> sums.campfires() == 0 ? TableColumns.NONE : "§7" + sums.campfires();
			case "pristine" -> sums.pristine() == 0 ? TableColumns.NONE : "§d" + Format.number(sums.pristine());
			case "scrap" -> sums.scrap() == 0 ? TableColumns.NONE : "§7" + sums.scrap();
			case "blocks" -> sums.blocks() == 0 ? TableColumns.NONE : "§7" + Format.number(sums.blocks());
			case "mined", "eff", "exit", "mayhem", "cold", "boost" -> TableColumns.NONE;
			default -> "";
		};
	}

	private void excludeAll(List<JournalEntry> shafts) {
		List<JournalEntry> can = shafts.stream().filter(Surveyor.MONEY::canExclude).toList();
		if (can.isEmpty()) return;
		Excluded excluded = Surveyor.MONEY.excluded();
		Surveyor.MONEY.setExcluded(can, can.stream().anyMatch(e -> !excluded.has(e)));
		moneyChanges = Surveyor.MONEY.changes();
		rebuild(true);
	}

	private List<String> shaftTexts(String key, SessionSummary session, List<Double> coins, Worth worth) {
		List<String> texts = new ArrayList<>();
		for (int i = 0; i < session.entries().size(); i++) texts.add(shaftText(key, session.entries().get(i), i, coins.get(i)));
		if (!session.mining().isEmpty() && key.equals("mined")) texts.add(outsideMined(session));
		if (!session.mining().isEmpty() && key.equals("coins")) texts.add(coinText(worth.outside()));
		return texts;
	}

	private String shaftText(String key, JournalEntry entry, int index, Double coins) {
		return switch (key) {
			case "number" -> "§8" + (index + 1);
			case "shaft" -> shaftCell(entry);
			case "time" -> "§7" + clock(entry.enteredAt());
			case "spawn" -> spawnCell(entry.searchMillis());
			case "inside" -> "§f" + Format.duration(entry.durationMillis());
			case "corpses" -> corpses(entry);
			case "powder" -> "§f" + Format.number(JournalStats.powder(entry));
			case "mined" -> minedText(entry);
			case "eff" -> efficiency(entry, usualEfficiency.get(entry.shaftType()));
			case "coins" -> coinText(coins);
			case "campfire" -> campfireCell(entry);
			case "exit" -> JournalText.exit(entry);
			case "mayhem" -> TableColumns.mayhem(entry);
			case "cold" -> TableColumns.cold(entry);
			case "pristine" -> TableColumns.pristine(entry);
			case "scrap" -> TableColumns.scrap(entry);
			case "blocks" -> TableColumns.blocks(entry);
			case "boost" -> TableColumns.boost(entry);
			default -> "";
		};
	}

	private LayoutPanel.Part shaftPart(SessionSummary session, TableColumns.Fit fit, List<Double> coins) {
		List<JournalEntry> shafts = session.entries();
		int sample = selected >= 0 && selected < shafts.size() ? selected : shafts.size() - 1;
		Map<String, String> notes = new HashMap<>();
		fit.dropped().forEach(key -> notes.put(key, "§cno room"));
		return LayoutPanel.Part.of(LayoutPanel.Which.SHAFTS, TableColumns.SHAFTS, Column::key, Column::title,
				column -> shaftText(column.key(), shafts.get(sample), sample, coins.get(sample)), notes, fit);
	}

	private LayoutPanel.Part cardPart(SessionSummary session) {
		Card card = card(session);
		return LayoutPanel.Part.of(LayoutPanel.Which.CARD, CardNumber.ALL, CardNumber::id, CardNumber::label,
				number -> Objects.requireNonNullElse(cardValue(number.id(), card), TableColumns.NONE), Map.of(), null);
	}

	private void outsideRow(FlowLayout rows, List<Column> columns, SessionSummary session, MoneyStats money) {
		rows.child(divider());
		FlowLayout row = tableRow();
		FlaskLine.gutter(row, shaftGutter);
		int first = 0;
		while (first < columns.size() && !columns.get(first).key().equals("mined") && !columns.get(first).key().equals("coins")) first++;
		int span = -JournalTable.COLUMN_GAP;
		for (Column column : columns.subList(0, first)) span += column.total() + JournalTable.COLUMN_GAP;
		if (first > 0) {
			LabelComponent name = label("§fOutside shafts");
			name.horizontalSizing(Sizing.fixed(span));
			row.child(name);
		}
		LabelComponent gems = null;
		for (Column column : columns.subList(first, columns.size())) {
			LabelComponent cell = cell(column, switch (column.key()) {
				case "coins" -> coinText(money.outside());
				case "mined" -> "§8-";
				default -> "";
			});
			if (column.key().equals("mined")) gems = cell;
			row.child(cell);
		}
		withTips(row, TooltipLines.of(CoinBreakdown.outside(money, tooltipHeight())));
		Map<String, Double> fine = OutsideMining.fineGems(session.mining(), TextPatterns.defaults());
		if (gems != null && !fine.isEmpty()) {
			gems.text(Component.literal(outsideMined(session)));
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(Component.literal("§fGems mined outside shafts"));
			fine.forEach((gem, count) -> tooltip.add(Component.literal(ItemNames.current().styled(GemYield.fineName(gem), Format.decimal(count)))));
			gems.tooltip(tooltip);
		}
		rows.child(row);
	}

	private int sideListWidth(List<String> coinTexts) {
		int shafts = sideShaftsWidth();
		int coins = coinTexts.stream().mapToInt(font::width).max().orElse(0);
		int days = sessions.stream().mapToInt(s -> font.width(day(s.start()))).max().orElse(0);
		int row = Math.max(days, INDENT + font.width("00:00") + 6 + shafts + 6 + coins) + 4;
		return Math.max(row + 3, font.width(ARCHIVE) + PageBar.BUTTON_PAD) + 2 * SIDE_PADDING;
	}

	private int sideShaftsWidth() {
		return sessions.stream().mapToInt(s -> font.width(String.valueOf(s.shafts()))).max().orElse(0);
	}

	private FlowLayout sideList(int listWidth, List<String> coinTexts) {
		FlowLayout panel = UIContainers.verticalFlow(Sizing.fixed(listWidth), Sizing.fill(100));
		panel.surface(PANEL);
		panel.padding(Insets.of(SIDE_PADDING));
		panel.gap(3);
		int shaftsWidth = sideShaftsWidth();
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		int selectedY = 0;
		LocalDate lastDay = null;
		for (int i = 0; i < sessions.size(); i++) {
			SessionSummary session = sessions.get(i);
			if (!date(session.start()).equals(lastDay)) {
				lastDay = date(session.start());
				LabelComponent dayLabel = label("§7" + day(session.start()));
				dayLabel.margins(Insets.of(rows.children().isEmpty() ? 0 : 3, 1, 2, 0));
				rows.child(dayLabel);
			}
			if (i == sessionIndex) selectedY = rows.children().size();
			FlowLayout row = new HoverFlow(Sizing.fill(100), Sizing.fixed(ROW_HEIGHT), HoverFlow.ROW);
			row.padding(Insets.of(0, 0, 2 + INDENT, 2));
			row.gap(6);
			row.verticalAlignment(VerticalAlignment.CENTER);
			if (i == sessionIndex) row.surface(ROW_SELECTED);
			LabelComponent start = label("§f" + clock(session.start()));
			start.horizontalSizing(Sizing.expand());
			row.child(start);
			LabelComponent shafts = label("§f" + session.shafts());
			shafts.horizontalSizing(Sizing.fixed(shaftsWidth));
			shafts.horizontalTextAlignment(HorizontalAlignment.RIGHT);
			row.child(shafts);
			row.child(label(coinTexts.get(i)));
			int index = i;
			row.mouseDown().subscribe((event, doubleClick) -> {
				// showSession() rebuilds without the old offsets, but this list should stay put
				keptSideOffset = sideScroll == null ? null : sideScroll.offset();
				showSession(index);
				return true;
			});
			rows.child(row);
		}
		KeptScroll scroll = scroll(Sizing.fill(100), Sizing.expand(), rows);
		scroll.tag("side");
		double offset = keptSideOffset != null ? keptSideOffset : Math.max(0, (selectedY - 3) * ROW_HEIGHT);
		keptSideOffset = null;
		scroll.offset(offset);
		sideScroll = scroll;
		panel.child(scroll);
		SessionSummary open = sessions.get(sessionIndex);
		if (!archived(open)) {
			boolean running = Objects.equals(activeId(), open.id());
			ButtonComponent archive = PackButton.button(Component.literal(ARCHIVE), b -> {
				back();
				archive(Surveyor.JOURNAL.archived().with(List.of(open.id())), List.of(open.id()));
			});
			archive.horizontalSizing(Sizing.fill(100));
			archive.active(!running);
			archive.tooltip(Component.literal(running ? "§7End the session first: /sv session end"
					: "§7Leaves the list, Stats, personal bests and the HUD. Nothing is deleted"));
			panel.child(archive);
		}
		return panel;
	}

	private FlowLayout strip() {
		FlowLayout strip = UIContainers.verticalFlow(Sizing.fixed(STRIP_WIDTH), Sizing.fill(100));
		strip.surface(PANEL);
		FlowLayout open = new HoverFlow(Sizing.fill(100), Sizing.expand(), HoverFlow.ROW, FlowLayout.Algorithm.VERTICAL);
		open.horizontalAlignment(HorizontalAlignment.CENTER);
		open.padding(Insets.top(4));
		open.child(label("§7>"));
		open.child(spacer(3));
		for (char c : "Sessions".toCharArray()) open.child(label("§8" + c));
		applyTooltip(open, List.of(Component.literal("§7Show sessions")));
		open.mouseDown().subscribe((event, doubleClick) -> {
			stripOpen = true;
			rebuild(true);
			return true;
		});
		strip.child(open);
		return strip;
	}

	private static final int EXCLUDED_BAR = 0x80555555;
	private static final List<Component> EXCLUDED_TIP = List.of(Component.literal("§fNot in the money totals"),
			Component.literal("§7Coins, Coins / h, Stats, HUD and personal bests leave it out"),
			Component.literal("§8Right-click to count it again"));

	private static final List<Component> EXCLUDED_FOLD_TIP = List.of(Component.literal("§fNot in the money totals"),
			Component.literal("§7Coins, Coins / h, Stats, HUD and personal bests leave them out"),
			Component.literal("§8Right-click to count them again"));

	private static void excludedLook(FlowLayout row) {
		excludedLook(row, EXCLUDED_TIP);
	}

	private static void excludedLook(FlowLayout row, List<Component> tip) {
		grey(row);
		applyTooltip(row, tip);
	}

	private static void grey(ParentUIComponent parent) {
		for (UIComponent child : parent.children()) {
			if (child instanceof LabelComponent label) label.text(Component.literal("§8" + ChatFormatting.stripFormatting(TextUtil.toLegacy(label.text()))));
			else if (child instanceof BoxComponent box) box.color(Color.ofArgb(EXCLUDED_BAR));
			else if (child instanceof ParentUIComponent inner) grey(inner);
		}
	}

	private void toggleExcluded(JournalEntry entry) {
		Surveyor.MONEY.toggleExcluded(entry);
		moneyChanges = Surveyor.MONEY.changes();
		rebuild(true);
	}

	private void select(int index) {
		selected = index == selected ? -1 : index;
		if (layout.editing()) {
			rebuild(true);
			return;
		}
		shaftRows.paint();
		fillDetail();
	}

	private void fillDetail() {
		if (detail == null) return;
		shiftTips.removeIf(tip -> inside(tip.row(), detail));
		detail.clearChildren();
		SessionSummary session = sessions.get(sessionIndex);
		List<JournalEntry> shafts = session.entries();
		if (selected < 0 || selected >= shafts.size()) {
			sessionCard(session);
			return;
		}
		JournalEntry entry = shafts.get(selected);
		ShaftValue value = Surveyor.MONEY.valuer().value(entry);

		detail.child(toSessionButton(Surveyor.MONEY.sessionMoney().of(session).coins()));

		if (entry.shaftId() == null) {
			detail.child(wrapped("§fUnknown shaft"));
		} else {
			detail.child(wrapped(shaftNames.coloredName(entry.shaftId())));
			detail.child(wrapped("§8" + entry.shaftId()));
		}
		detail.child(spacer(4));
		detail.child(keyValue("Entered", "§f" + time(entry.enteredAt())));
		detail.child(keyValue("Exit", "§f" + SummaryText.exitName(entry.exitReason())));
		detail.child(keyValue("Spawned in", entry.searchMillis() == null ? "§8not timed" : spawn(entry.searchMillis())));
		FlowLayout inside = keyValue("Inside", "§f" + Format.duration(entry.durationMillis()));
		Long shaftXp = Surveyor.SKILLS.shaft(entry.enteredAt());
		if (shaftXp != null) applyTooltip(inside, List.of(Component.literal("§7Mining XP §3+" + Format.number(shaftXp))));
		detail.child(inside);
		if (!entry.mayhemBuffs().isEmpty()) detail.child(keyValue("Mayhem", "§e" + String.join(", ", entry.mayhemBuffs())));
		detail.child(keyValue("Powder", "§b" + Format.number(JournalStats.powder(entry))));
		if (entry.corpsePowder() > 0 && entry.exitPowder() > 0) {
			String corpses = "§8" + Format.number(entry.corpsePowder()) + " corpses";
			String exit = "+ " + Format.number(entry.exitPowder()) + " exit";
			if (font.width(corpses + " " + exit) <= detailInner) {
				detail.child(wrapped(corpses + " " + exit));
			} else {
				detail.child(wrapped(corpses));
				detail.child(wrapped("§8" + exit));
			}
		}
		if (TableColumns.campfires(entry) > 0) {
			String colds = colds(entry);
			detail.child(keyValue("Campfires", "§f" + TableColumns.campfires(entry) + (colds == null ? "" : " §7at " + colds)));
		}
		if (entry.coldAtExit() != null) detail.child(keyValue("Cold at exit", "§b" + entry.coldAtExit() + "❄"));

		detail.child(lootSection(entry.loots()));
		LootSummary loot = LootSummary.of(entry.loots(), TextPatterns.defaults());
		if (loot.gems() == null && loot.items().isEmpty()) {
			detail.child(wrapped("§8No corpses looted"));
		} else {
			FlowLayout grid = UIContainers.ltrTextFlow(Sizing.fill(100), Sizing.content());
			grid.gap(2);
			if (loot.gems() != null) {
				List<Component> tooltip = new ArrayList<>();
				tooltip.add(Component.literal("§fGemstones §7" + fine(loot.gems().fine()) + " Fine"));
				for (ItemCount part : loot.gems().parts()) tooltip.add(Component.literal(ItemNames.current().styled(part.item(), Format.number(part.count()))));
				grid.child(slot(loot.gems().parts().getFirst().item(), compact(loot.gems().fine()), tooltip));
			}
			for (ItemCount item : loot.items()) {
				grid.child(slot(item.item(), Format.number(item.count()),
						List.of(Component.literal(ItemNames.current().styled(item.item(), Format.number(item.count()))))));
			}
			detail.child(grid);
		}

		if (entry.gems() != null) {
			detail.child(section("Gems mined"));
			detail.child(wrapped(ItemNames.current().styled(GemYield.fineName(entry.gems().gem()), Format.decimal(entry.gems().fineEquivalent()))));
			if (entry.pristineProcs() > 0) detail.child(wrapped("§8" + entry.pristineProcs() + " pristine procs"));
		} else if (entry.metal() == null) {
			detail.child(section("Gems mined"));
			detail.child(wrapped("§8None"));
		}
		if (entry.metal() != null) {
			detail.child(section("Metal mined"));
			detail.child(wrapped(entry.metal().styledText(Surveyor.MONEY.settings().metalTierUsed().tier(), ItemNames.current())));
		}
		MiningText.Lines mining = MiningText.of(entry.mining());
		if (mining != null) {
			detail.child(section("Mining"));
			String aside = mining.withSetup() == null ? "" : " §8(" + mining.withSetup() + " with setup)";
			boolean fits = font.width("Efficiency") + KEY_GAP + font.width("§f" + mining.value() + aside) <= detailInner;
			List<Component> tooltip = new ArrayList<>();
			for (String line : mining.tooltip()) tooltip.add(Component.literal(line));
			Double usual = usualEfficiency.get(entry.shaftType());
			boolean slow = EfficiencyStats.slow(Efficiency.shown(entry.mining()), usual);
			if (slow) tooltip.add(1, usualLine(entry, usual));
			FlowLayout row = keyValue("Efficiency", (slow ? "§c" : "§f") + mining.value() + (fits ? aside : ""));
			applyTooltip(row, tooltip);
			detail.child(row);
			if (!fits && mining.withSetup() != null) {
				FlowLayout second = keyValue("With setup", "§8" + mining.withSetup());
				applyTooltip(second, tooltip);
				detail.child(second);
			}
		}
		coinsSection(entry, value);
		excludeButton(entry);
	}

	private static boolean inside(UIComponent component, UIComponent parent) {
		for (UIComponent at = component; at != null; at = at.parent()) {
			if (at == parent) return true;
		}
		return false;
	}

	private UIComponent toSessionButton(Double coins) {
		String right = coinText(coins);
		ButtonComponent button = new PackButton(Component.literal("< Session"), b -> select(selected)) {
			@Override
			protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
				renderer.draw((OwoUIGraphics) graphics, this, delta);
				int y = getY() + (getHeight() - 8) / 2;
				graphics.text(font, getMessage(), getX() + 5, y, 0xFFFFFFFF, true);
				graphics.text(font, right, getX() + getWidth() - 5 - font.width(right), y, 0xFFFFFFFF, true);
			}
		};
		button.sizing(Sizing.fill(100), Sizing.fixed(16));
		button.margins(Insets.bottom(4));
		return button;
	}

	private static Card card(SessionSummary session) {
		return Card.of(session, Surveyor.MONEY.sessionMoney().of(session));
	}

	private void sessionCard(SessionSummary session) {
		Card card = card(session);
		detail.child(wrapped("§eSession"));
		detail.child(wrapped("§7" + day(session.start()) + " " + clock(session.start()) + " to " + clock(session.end())));
		detail.child(spacer(4));
		int group = 0;
		boolean coins = false;
		for (CardNumber number : CardNumber.picked(journalLayout().cardList(), JournalLayout.CARD)) {
			String value = cardValue(number.id(), card);
			if (value == null) continue;
			if (group != 0 && group != number.group()) detail.child(gap());
			group = number.group();
			coins |= group == CardNumber.COINS;
			cardNumber(number, value, card);
		}
		if (coins) {
			LabelComponent prices = wrapped("§8" + sessionPrices(session));
			prices.margins(Insets.top(4));
			detail.child(prices);
		}
		if (session.shafts() > 0 && !Objects.equals(activeId(), session.id())) copyCardButton(session);
	}

	private void copyCardButton(SessionSummary session) {
		ButtonComponent button = PackButton.button(Component.literal("Copy card"), b -> CardScreen.open(this, shareCard(session)));
		button.horizontalSizing(Sizing.fill(100));
		button.margins(Insets.top(6));
		detail.child(button);
	}

	ShareCard shareCard(SessionSummary session) {
		Valuer prices = Surveyor.MONEY.freshValuer();
		SessionMoney money = Surveyor.MONEY.sessionMoney(prices);
		List<SessionSummary> all = StatsRange.ALL_TIME.sessions(visible(), System.currentTimeMillis());
		List<JournalEntry> allEntries = showArchived ? StatsRange.flat(all, SessionSummary::entries) : entries;
		Double perHour = money.perHour(all, allEntries, StatsRange.flat(all, SessionSummary::mining));
		return ShareCard.of(session, money.of(session), money::withSales, new ShareCard.Journal(all.size(), perHour, allTimeSpawn, Surveyor.MONEY.settings().metalTierUsed().tier()));
	}

	private void cardNumber(CardNumber number, String value, Card card) {
		SessionSummary session = card.session();
		Worth worth = card.worth();
		FlowLayout row = cardRow(number.label(), value);
		detail.child(row);
		switch (number.id()) {
			case "length" -> lengthTooltip(row, session.breakMillis(), session.rateMillis());
			case "rate" -> breakTooltip(row, session.breakMillis());
			case "eff" -> applyTooltip(row, efficiencyTip("Middle of your mined shafts in this session", card.efficiency()));
			case "perShaft" -> applyTooltip(row, List.of(Component.literal("§7Coins from shafts only")));
			case "coinRate" -> {
				String rare = CoinBreakdown.rare(worth.rare());
				if (rare != null) applyTooltip(row, List.of(Component.literal("§fCoins / h"), Component.literal(rare)));
			}
			case "coins" -> {
				if (worth.coins() == null) return;
				SessionMoney money = Surveyor.MONEY.sessionMoney();
				MoneyStats sessionMoney = money.breakdown(session);
				Double perHour = worth.perHour();
				double tax = money.tax(session.entries(), session.mining(), sessionMoney);
				MoneySettings settings = Surveyor.MONEY.settings();
				long breakMillis = session.breakMillis();
				List<String> full = new ArrayList<>(CoinBreakdown.session(sessionMoney, perHour, breakMillis, tax, settings, tooltipHeight()));
				List<String> brief = new ArrayList<>(CoinBreakdown.sessionShort(sessionMoney, perHour, breakMillis, tax, settings));
				String rare = CoinBreakdown.rare(worth.rare());
				if (rare != null) {
					full.add(rare);
					brief.add(rare);
				}
				int out = worth.excluded();
				if (out > 0) {
					String note = "§8" + out + (out == 1 ? " excluded shaft" : " excluded shafts") + " left out, with " + (out == 1 ? "its" : "their") + " time";
					full.add(note);
					brief.add(note);
				}
				shiftTooltip(row, full, brief);
				FlowLayout shafts = cardRow("Shafts", coinText(worth.shafts()));
				shafts.margins(Insets.left(INDENT));
				detail.child(shafts);
				if (worth.outside() != null && Math.round(worth.outside()) != 0) {
					FlowLayout outside = cardRow("Outside shafts", coinText(worth.outside()));
					outside.margins(Insets.left(INDENT));
					detail.child(outside);
				}
				if (worth.sold() != null && Math.round(worth.sold()) != 0) {
					FlowLayout sold = cardRow(CoinBreakdown.SALES, coinText(worth.sold()));
					sold.margins(Insets.left(INDENT));
					detail.child(sold);
				}
				if (worth.spent() != null && Math.round(worth.spent()) != 0) {
					FlowLayout spent = cardRow("Consumables", coinText(worth.spent()));
					spent.margins(Insets.left(INDENT));
					detail.child(spent);
				}
			}
			default -> {
			}
		}
	}

	private static String sessionPrices(SessionSummary session) {
		List<JournalEntry> saved = session.entries().stream().filter(Surveyor.MONEY::usesSavedPrices).toList();
		if (saved.isEmpty()) return "Today's prices";
		if (saved.size() < session.entries().size()) return "Saved and today's prices";
		long first = saved.getFirst().endedAt();
		long last = saved.getLast().endedAt();
		String from = "Prices from " + day(first) + " " + clock(first);
		if (clock(first).equals(clock(last)) && date(first).equals(date(last))) return from;
		return from + " to " + (date(first).equals(date(last)) ? "" : day(last) + " ") + clock(last);
	}

	private static UIComponent gap() {
		BoxComponent line = divider();
		line.margins(Insets.vertical(4));
		return line;
	}

	private FlowLayout cardRow(String key, String value) {
		boolean fits = font.width(key) + KEY_GAP + font.width(value) <= detailInner;
		FlowLayout row = fits ? UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content())
				: UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		row.gap(fits ? KEY_GAP : 2);
		LabelComponent keyLabel = label("§7" + key);
		if (fits) keyLabel.horizontalSizing(Sizing.expand());
		row.child(keyLabel);
		LabelComponent valueLabel = label(value);
		if (!fits) {
			valueLabel.horizontalSizing(Sizing.fill(100));
			valueLabel.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		}
		row.child(valueLabel);
		return row;
	}

	private void excludeButton(JournalEntry entry) {
		boolean out = Surveyor.MONEY.excluded().has(entry);
		ButtonComponent button = PackButton.button(Component.literal(out ? "Count in money" : "Exclude from money"), b -> toggleExcluded(entry));
		button.horizontalSizing(Sizing.fill(100));
		button.active(Surveyor.MONEY.canExclude(entry));
		button.tooltip(out ? List.of(Component.literal("§7Back in Coins, Coins / h, Stats, HUD and personal bests"))
				: List.of(Component.literal("§7Leave this shaft out of Coins, Coins / h, Stats, HUD and personal bests"),
						Component.literal("§8Also: right-click its row")));
		button.margins(Insets.top(6));
		detail.child(button);
	}

	private void coinsSection(JournalEntry entry, ShaftValue value) {
		boolean worth = value != null && !value.lines().isEmpty();
		Double sold = Surveyor.MONEY.sessionMoney().sold(entry);
		Double shown = MoneyStats.plus(worth ? value.net() : null, sold);
		FlowLayout heading = section("Coins" + (shown != null ? " " + CoinBreakdown.coins(shown) : ""));
		detail.child(heading);
		if (Surveyor.MONEY.excluded().has(entry)) detail.child(wrapped("§8Not in the money totals"));
		if (sold != null) detail.child(cardRow(CoinBreakdown.SALES, coinText(sold)));
		if (value == null) {
			if (sold == null) detail.child(wrapped("§8No prices yet."));
			return;
		}
		if (value.lines().isEmpty()) {
			if (sold == null) detail.child(wrapped("§8Nothing worth coins"));
			return;
		}
		MoneySettings settings = Surveyor.MONEY.settings();
		boolean ironman = settings.isIronman();
		for (Part part : Part.values()) {
			List<Line> lines = value.lines().stream().filter(l -> l.part() == part)
					.sorted(Comparator.comparing((Line l) -> !l.counted()).thenComparing(l -> l.coins() == null)
							.thenComparing(l -> l.coins() == null ? 0 : -Math.abs(l.coins())))
					.toList();
			if (lines.isEmpty()) continue;
			boolean used = PriceRules.free(settings, part);
			boolean priced = lines.stream().anyMatch(l -> l.counted() && l.coins() != null);
			boolean counted = lines.stream().anyMatch(Line::counted);
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(Component.literal("§f" + part.displayName()));
			for (Line line : lines) {
				tooltip.add(Component.literal(ItemNames.current().styled(line.item(), CoinBreakdown.count(line.part(), line.item(), line.count())) + "  "
						+ (used ? "§8used" : !line.counted() ? "§8not counted" : line.coins() == null ? CoinBreakdown.noPrice(ironman)
								: CoinBreakdown.coins(line.coins()))));
			}
			String total = used ? "§7" + Math.round(lines.stream().mapToDouble(Line::count).sum()) + " used"
					: !counted ? "§8not counted" : priced ? CoinBreakdown.coins(value.total(part)) : CoinBreakdown.noPrice(ironman);
			FlowLayout row = tipRow(part.displayName(), total, tooltip);
			row.margins(Insets.left(INDENT));
			detail.child(row);
		}
		List<Component> how = ironman
				? List.of(Component.literal("§fHow coins are counted"),
						Component.literal("§7Ironman: NPC sell prices"),
						Component.literal("§7Gems as Fine, metal as Tungsten or Umber"),
						Component.literal("§7Keys and campfires cost nothing"))
				: List.of(Component.literal("§fHow coins are counted"),
						Component.literal("§7Gems as " + CoinBreakdown.gemTierName(settings)),
						Component.literal("§7Metal as " + SettingsList.label(settings.metalTier())),
						Component.literal("§7Sold by " + CoinBreakdown.sellName(settings)
								+ ", " + Setting.Number.format(settings.bazaarTax()) + "% Bazaar tax"),
						Component.literal("§7Keys " + costText(settings.ownMetal())),
						Component.literal("§7Campfires " + costText(settings.campfiresUsed())));
		withTips(heading, ScreenParts.tips(how));
		entry.savedKeys().forEach((key, count) -> detail.child(wrapped("§7" + count + " " + key + (count == 1 ? "" : "s") + " saved by Resourceful")));
		int unpriced = value.unpriced().size();
		if (unpriced > 0) detail.child(wrapped(CoinBreakdown.unpriced(unpriced, ironman)));
		boolean saved = Surveyor.MONEY.usesSavedPrices(entry);
		long end = entry.endedAt();
		detail.child(wrapped("§8" + (saved ? "Prices from " + day(end) + " " + clock(end) : "Today's prices")));
	}

	private static String costText(MoneySettings.OwnMetal cost) {
		return switch (cost) {
			case CRAFT -> "crafted from your metal";
			case DONT_COUNT -> "not counted";
			default -> "at insta-buy";
		};
	}

	private static String campfireCell(JournalEntry entry) {
		int count = TableColumns.campfires(entry);
		if (count == 0) return "§8-";
		String colds = colds(entry);
		if (colds == null) return "§f" + count;
		return count > entry.campfireColds().size() ? "§f" + count + " §7at " + colds : colds;
	}

	private static String colds(JournalEntry entry) {
		if (entry.campfireColds() == null) return null;
		List<String> colds = entry.campfireColds().stream().map(c -> c == null ? "§8?" : "§b" + c + "❄").toList();
		return colds.isEmpty() ? null : String.join("§7, ", colds);
	}

	private static FlowLayout tipRow(String key, String value, List<Component> tooltip) {
		return withTips(keyValue(key, value), ScreenParts.tips(tooltip));
	}

	private FlowLayout lootSection(List<CorpseLoot> loots) {
		String title = "Corpse loot";
		if (loots.isEmpty()) return section(title);
		Map<String, Integer> byType = new LinkedHashMap<>();
		for (CorpseLoot loot : loots) byType.merge(loot.type(), 1, Integer::sum);
		List<String> full = new ArrayList<>();
		List<String> letters = new ArrayList<>();
		byType.forEach((type, count) -> {
			full.add(count + " " + type);
			letters.add(count + " " + type.charAt(0));
		});
		String counts = String.join(", ", full);
		if (font.width(title) + SECTION_GAP + font.width(counts) > detailInner) counts = String.join(", ", letters);
		FlowLayout section = section(null);
		FlowLayout heading = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		heading.gap(SECTION_GAP);
		heading.child(label("§7" + title));
		LabelComponent right = label("§8" + counts);
		right.horizontalSizing(Sizing.expand());
		right.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		heading.child(right);
		section.child(heading);
		return section;
	}

	private StackLayout slot(String name, String count, List<Component> tooltip) {
		StackLayout slot = UIContainers.stack(Sizing.fixed(18), Sizing.fixed(18));
		slot.surface(SLOT);
		slot.alignment(HorizontalAlignment.RIGHT, VerticalAlignment.BOTTOM);
		ItemComponent item = UIComponents.item(icons.stack(name));
		item.positioning(Positioning.absolute(1, 1));
		item.tooltip(tooltip);
		slot.child(item);
		LabelComponent label = label("§f" + count);
		label.shadow(true);
		label.tooltip(tooltip);
		slot.child(label);
		slot.tooltip(tooltip);
		return slot;
	}

	private record Day(long start, List<Integer> sessions, List<Integer> counted, SessionTotals totals, Worth worth) {
		Double coins() {
			return worth.coins();
		}

		Double perHour() {
			return worth.perHour();
		}
	}

	private List<Day> days(List<Worth> worths) {
		List<Day> days = new ArrayList<>();
		int first = 0;
		for (int i = 1; i <= sessions.size(); i++) {
			if (i < sessions.size() && date(sessions.get(i).start()).equals(date(sessions.get(first).start()))) continue;
			List<Integer> indexes = new ArrayList<>();
			for (int j = first; j < i; j++) indexes.add(j);
			List<Integer> counted = indexes.stream().filter(j -> !archived(sessions.get(j))).toList();
			if (counted.isEmpty()) counted = indexes;
			days.add(new Day(sessions.get(first).start(), indexes, counted, SessionTotals.of(counted.stream().map(sessions::get).toList()),
					sum(counted.stream().map(worths::get).toList())));
			first = i;
		}
		return days;
	}

	private static Worth sum(List<Worth> worths) {
		Worth total = Worth.NONE;
		for (Worth worth : worths) total = total.plus(worth);
		return total;
	}

	private void buildOverviewTab(FlowLayout content) {
		long slowest = sessions.stream().map(SessionSummary::averageSearchMillis).filter(a -> a != null)
				.mapToLong(Long::longValue).max().orElse(1);
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		List<Worth> worths = sessions.stream().map(money::of).toList();
		List<Day> days = days(worths);
		List<FlaskUse> flasks = sessions.stream().map(s -> FlaskUse.of(s.entries())).toList();
		List<FiestaUse> fiestas = sessions.stream().map(s -> FiestaUse.of(s.entries())).toList();
		int flaskRoom = (flasks.stream().anyMatch(FlaskUse::any) ? FlaskMark.WIDTH : 0) + (fiestas.stream().anyMatch(FiestaUse::any) ? FlaskMark.WIDTH : 0);
		boolean editing = layout.editing();
		SessionBook book = Surveyor.JOURNAL.sessionBook();
		List<String> names = sessions.stream().map(s -> nameText(book, s)).toList();
		List<String> clocks = sessionTexts("start", worths);
		List<String> rowNames = new ArrayList<>();
		for (int i = 0; i < sessions.size(); i++) rowNames.add(names.get(i) == null ? clocks.get(i) : names.get(i));
		List<String> dates = new ArrayList<>();
		for (int i = 0; i < sessions.size(); i++) dates.add(names.get(i) == null ? "§f" + day(sessions.get(i).start()) : names.get(i));
		List<Column> chosen = TableColumns.picked(TableColumns.SESSIONS, journalLayout().sessionList(), JournalLayout.SESSIONS);
		List<Column> drawn = chosen.stream().filter(c -> !byDay || !c.key().equals("start")).toList();
		List<Column> measured = new ArrayList<>();
		for (Column column : drawn.isEmpty() ? chosen : drawn) {
			String key = column.key();
			List<String> rowTexts = sessionTexts(key, worths);
			List<String> dayTexts = byDay ? days.stream().map(d -> dayText(key, d)).toList() : List.of();
			int widest = switch (key) {
				case "date" -> byDay ? Math.max(tables.widest(dayTexts), INDENT + tables.widest(rowNames) + flaskRoom)
						: tables.widest(dates);
				case "start" -> Math.max(tables.widest(rowTexts) + flaskRoom, tables.widest(dayTexts));
				case "spawn" -> Math.max(tables.widest(dayTexts),
						tables.barCellWidth(sessions.stream().map(s -> spawnCell(s.averageSearchMillis())).toList()));
				default -> Math.max(tables.widest(rowTexts), tables.widest(dayTexts));
			};
			measured.add(tables.measure(column, widest));
		}
		int room = width - 2 * PADDING - TABLE_CHROME;
		int layoutWidth = Math.clamp(width * (width >= SIDE_MIN_WIDTH ? 25 : 30) / 100, 140, 230);
		int panelWidth = editing ? layoutWidth : picked.isEmpty() ? 0 : pickedPanelWidth();
		TableColumns.Fit full = JournalTable.fit(measured, JournalLayout.SESSIONS, room, editing);
		TableColumns.Fit fit = panelWidth == 0 ? full : JournalTable.fit(measured, JournalLayout.SESSIONS, room - GAP - panelWidth, editing);
		List<Column> columns = fit.columns();
		FlowLayout rows = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		sessionRows.startRows();
		for (Day day : days) {
			if (byDay) {
				FlowLayout dayRow = dayRow(columns, day);
				if (!rows.children().isEmpty()) dayRow.margins(Insets.top(DAY_GAP));
				List<Long> ids = day.sessions().stream().map(i -> sessions.get(i).id()).toList();
				if (day.sessions().stream().allMatch(i -> archived(sessions.get(i)))) grey(dayRow);
				dayRow.mouseDown().subscribe((event, doubleClick) -> {
					if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT || layout.editing()) return false;
					if (!picked.isEmpty() && !event.hasControlDown() && !event.hasShiftDown()) picked.clear();
					else picked.pickAll(ids, event.hasControlDown() || event.hasShiftDown());
					rebuild(true);
					return true;
				});
				rows.child(dayRow);
			}
			for (int i : day.sessions()) {
				SessionSummary session = sessions.get(i);
				FlowLayout row = row(i, i);
				for (Column column : columns) {
					row.child(switch (column.key()) {
						case "date" -> byDay ? startCell(column, INDENT, fiestas.get(i), flasks.get(i), rowNames.get(i)) : cell(column, dates.get(i));
						case "start" -> startCell(column, 0, fiestas.get(i), flasks.get(i), clocks.get(i));
						case "length" -> lengthTooltip(cell(column, "§f" + Format.duration(session.lengthMillis())), session.breakMillis(),
								session.rateMillis());
						case "spawn" -> barCell(column, session.averageSearchMillis(), slowest, allTimeSpawn);
						default -> cell(column, sessionText(column.key(), session, worths.get(i)));
					});
				}
				long id = session.id();
				List<Component> tip = new ArrayList<>();
				if (names.get(i) != null) tip.add(Component.literal("§f" + day(session.start()) + " " + clock(session.start())));
				if (archived(session)) {
					grey(row);
					tip.add(Component.literal("§7Archived. Pick it and Restore on the panel"));
				}
				if (!tip.isEmpty()) row.tooltip(tip);
				SessionBook.Group group = book.group(id);
				if (group != null && !editing) row.child(groupBar(row, group, id));
				sessionRows.add(id, row, i, i);
				row.mouseDown().subscribe((event, doubleClick) -> {
					if (layout.editing()) {
						if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
							sampleSession = i;
							rebuild(true);
						}
						return true;
					}
					if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
						showSession(i);
						return true;
					}
					if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
					dragY = Double.NaN;
					sessionRows.down(id, event.hasControlDown(), event.hasShiftDown());
					return true;
				});
				rows.child(row);
			}
		}
		sessionRows.endRows();
		FlowLayout table = table(columns, rows, false, editing ? null : () -> editLayout(LayoutPanel.Which.SESSIONS), 0);
		if (panelWidth == 0) {
			content.child(table);
			return;
		}
		FlowLayout side = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
		side.gap(GAP);
		side.child(table);
		if (editing) {
			layout.table(LayoutPanel.Which.SESSIONS, tables.titles(), tables.freeRoom(), null);
			side.child(layout.build(panelWidth, "The Overview's table", List.of(sessionPart(worths, full, fit))));
		} else {
			side.child(PickedPanel.build(font, panelWidth, sessionsPanel(worths), () -> {
				picked.clear();
				rebuild(true);
			}, body -> scroll(Sizing.fill(100), Sizing.fill(100), body)));
		}
		content.child(side);
	}

	private String nameText(SessionBook book, SessionSummary session) {
		String name = book.name(session.id());
		return name == null ? null : "§f" + ScreenParts.clip(font, name, NAME_ROOM);
	}

	private UIComponent groupBar(FlowLayout row, SessionBook.Group group, long id) {
		FlowLayout bar = UIContainers.horizontalFlow(Sizing.fixed(GROUP_BAR), Sizing.fixed(ROW_HEIGHT));
		bar.positioning(Positioning.absolute(-row.padding().get().left(), 0));
		// the bar sits in the row's left padding, where owo clips children
		row.allowOverflow(true);
		bar.surface(Surface.flat(HudLayout.argb(group.color())));
		bar.cursorStyle(CursorStyle.HAND);
		List<Component> tip = new ArrayList<>();
		tip.add(Component.literal("§" + group.color() + (group.name() == null ? (group.sessions().size() == 1 ? "1 session" : group.sessions().size() + " sessions") : group.name())));
		if (group.note() != null) {
			for (String line : group.note().split("\n")) ScreenParts.wrap(font, TIP_WIDTH, "§7", line).forEach(l -> tip.add(Component.literal(l)));
		}
		bar.tooltip(tip);
		bar.mouseDown().subscribe((event, doubleClick) -> {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
				picked.pickAll(shownMembers(group), event.hasControlDown() || event.hasShiftDown());
				rebuild(true);
				return true;
			}
			if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return false;
			dropdown.close();
			groupPopup.startEdit(id, bar);
			openGroupPopup(bar);
			return true;
		});
		return bar;
	}

	private void openGroupPopup(UIComponent anchor) {
		dropdown.toggle(GroupPopup.KEY, anchor, () -> groupPopup.build(width, height, PADDING, () -> {
			if (groupPopup.editing()) rebuild(true);
			else dropdown.refresh();
		}), groupPopup::closed);
		if (!groupPopup.editing()) groupPopup.focusName(root.focusHandler());
	}

	private int indexOf(Long id) {
		for (int i = 0; i < sessions.size(); i++) {
			if (id != null && sessions.get(i).id() == id) return i;
		}
		return -1;
	}

	private void dragPick() {
		if (Double.isNaN(dragY)) return;
		PickTable<Long> table = pickedShafts.dragging() ? shaftRows : picked.dragging() ? sessionRows : null;
		if (table != null) table.dragTo(tableScroll == null ? dragY : tableScroll.clampY(dragY));
	}

	private boolean shaftPicked(int index) {
		if (pickedShafts.isEmpty() || sessionIndex < 0 || sessionIndex >= sessions.size()) return false;
		List<JournalEntry> shafts = sessions.get(sessionIndex).entries();
		return index >= 0 && index < shafts.size() && pickedShafts.contains(shafts.get(index).enteredAt());
	}

	private int shaftIndex(Long enteredAt) {
		if (enteredAt == null || sessionIndex < 0 || sessionIndex >= sessions.size()) return -1;
		List<JournalEntry> shafts = sessions.get(sessionIndex).entries();
		for (int i = 0; i < shafts.size(); i++) {
			if (shafts.get(i).enteredAt() == enteredAt) return i;
		}
		return -1;
	}

	private record Loops(int shafts, double mined, String minedColor, Long spawn, long powder, int lapis, Worth worth) {
	}

	private static Loops loops(SessionSummary session, List<Loop> list, SessionMoney money) {
		List<JournalEntry> shafts = list.stream().map(Loop::shaft).filter(Objects::nonNull).toList();
		Worth worth = Worth.NONE;
		for (Worth w : money.between(session, list)) worth = worth.plus(w);
		double mined = shafts.stream().filter(e -> e.gems() != null).mapToDouble(e -> e.gems().fineEquivalent()).sum();
		List<String> gems = shafts.stream().filter(e -> e.gems() != null && e.gems().fineEquivalent() > 0).map(e -> e.gems().gem()).distinct().toList();
		String color = gems.size() == 1 ? minedColor(gems.getFirst()) : "§f";
		return new Loops(shafts.size(), mined, color, JournalStats.averageSearch(shafts),
				shafts.stream().mapToLong(JournalStats::powder).sum(), shafts.stream().mapToInt(e -> CorpseCounts.looted(e, CorpseType.LAPIS.label())).sum(),
				worth);
	}

	private PickedPanel.Data shaftsPanel(SessionSummary session) {
		SessionMoney money = Surveyor.MONEY.sessionMoney();
		List<Loop> pick = ShaftLoops.of(session).stream().filter(loop -> pickedShafts.contains(loop.shaft().enteredAt())).toList();
		List<Loop> rest = ShaftLoops.rest(session, pickedShafts::contains);
		Loops p = loops(session, pick, money);
		Loops r = loops(session, rest, money);
		List<PickedPanel.Row> rows = List.of(
				pickedRow("Shafts", p.shafts(), r.shafts(), n -> Format.number(n)),
				new PickedPanel.Row("Mined", p.minedColor() + Format.decimal(p.mined()), r.minedColor() + Format.decimal(r.mined()), false, "§7Gems mined in Fine, every gem added up"),
				new PickedPanel.Row("Time", Format.duration(p.worth().rateMillis()), Format.duration(r.worth().rateMillis()), false,
						"§7From the exit of the shaft before to its own exit, breaks and pauses left out"),
				pickedRow("Coins", p.worth().coins(), r.worth().coins(), JournalText::coinText),
				pickedRow("Coins / h", p.worth().perHour(), r.worth().perHour(), JournalText::coinText, true),
				pickedRow("Coins / shaft", p.worth().perShaft(), r.worth().perShaft(), JournalText::coinText, true),
				pickedRow("Avg spawn", p.spawn(), r.spawn(), JournalText::spawnCell, false),
				pickedRow("Powder", p.powder(), r.powder(), n -> "§b" + Format.number(n)),
				pickedRow("Lapis looted", p.lapis(), r.lapis(), n -> "§9" + Format.number(n)));
		List<JournalEntry> entries = session.entries();
		int first = entries.indexOf(pick.getFirst().shaft()) + 1;
		int last = entries.indexOf(pick.getLast().shaft()) + 1;
		String subtitle = "#" + first + " to #" + last + ", " + clock(pick.getFirst().shaft().enteredAt()) + " to " + clock(pick.getLast().shaft().endedAt());
		return new PickedPanel.Data(pick.size() + " shafts", subtitle, "The rest", rows, null, List.of(), List.of(excludeButtons(pick)));
	}

	private List<PickedPanel.Button> excludeButtons(List<Loop> pick) {
		List<JournalEntry> shafts = pick.stream().map(Loop::shaft).filter(Surveyor.MONEY::canExclude).toList();
		if (shafts.isEmpty()) return List.of();
		Excluded excluded = Surveyor.MONEY.excluded();
		long in = shafts.stream().filter(e -> !excluded.has(e)).count();
		boolean out = in > 0;
		String text = out ? "Exclude " + in + " from money" : "Count " + shafts.size();
		String tip = out ? "Leaves their coins and time inside out of Coins, Coins / h, Stats, HUD and personal bests" : "Back in the money totals";
		return List.of(new PickedPanel.Button(text, tip, b -> {
			Surveyor.MONEY.setExcluded(shafts, out);
			moneyChanges = Surveyor.MONEY.changes();
			rebuild(true);
		}));
	}

	private PickedPanel.Data sessionsPanel(List<Worth> worths) {
		Map<Long, Integer> index = new HashMap<>();
		for (int i = 0; i < sessions.size(); i++) index.put(sessions.get(i).id(), i);
		List<SessionSummary> pick = pickedSessions();
		List<SessionSummary> all = visible();
		SessionTotals p = SessionTotals.of(pick);
		SessionTotals a = SessionTotals.of(all);
		Worth pw = sum(pick.stream().map(s -> worths.get(index.get(s.id()))).toList());
		Worth aw = sum(all.stream().map(s -> worths.get(index.get(s.id()))).toList());
		List<PickedPanel.Row> rows = List.of(
				pickedRow("Time", p.millis(), a.millis(), n -> Format.duration(n)),
				pickedRow("Shafts", p.shafts(), a.shafts(), n -> Format.number(n)),
				pickedRow("Shafts / h", p.shaftsPerHour(), a.shaftsPerHour(), JournalText::shaftRate, true),
				pickedRow("Avg spawn", p.spawn(), a.spawn(), JournalText::spawnCell, false),
				pickedRow("Coins", pw.coins(), aw.coins(), JournalText::coinText),
				pickedRow("Coins / h", pw.perHour(), aw.perHour(), JournalText::coinText, true),
				pickedRow("Coins / shaft", pw.perShaft(), aw.perShaft(), JournalText::coinText, true),
				pickedRow("Powder", p.powder(), a.powder(), n -> "§b" + Format.number(n)),
				pickedRow("Lapis looted", p.lapis(), a.lapis(), n -> "§9" + Format.number(n)));
		double top = pick.stream().map(s -> worths.get(index.get(s.id())).perHour()).filter(Objects::nonNull).mapToDouble(Double::doubleValue).max()
				.orElse(0);
		SessionBook book = Surveyor.JOURNAL.sessionBook();
		List<PickedPanel.Bar> bars = new ArrayList<>();
		for (SessionSummary s : pick.reversed()) {
			int at = index.get(s.id());
			Double perHour = worths.get(at).perHour();
			String name = book.name(s.id());
			bars.add(new PickedPanel.Bar(name == null ? day(s.start()) + " " + clock(s.start()) : ScreenParts.clip(font, name, NAME_ROOM), coinText(perHour),
					perHour == null || top <= 0 ? 0 : perHour / top, () -> showSession(at)));
		}
		String first = day(pick.getLast().start());
		String last = day(pick.getFirst().start());
		String dates = first.equals(last) ? first : first + " to " + last;
		String title = pick.size() == 1 ? "1 session" : pick.size() + " sessions";
		SessionBook.Group group = pickedGroup(book, pick);
		if (pick.size() == 1) {
			long id = pick.getFirst().id();
			return new PickedPanel.Data(title, dates, "All time", rows, "Coins / h per session", bars, buttons(pick, group == null), fields.nameBox(id),
					fields.noteBox(id));
		}
		if (group == null) return new PickedPanel.Data(title, dates, "All time", rows, "Coins / h per session", bars, buttons(pick, true));
		if (group.name() != null) title = group.name();
		UIComponent note = group.note() == null ? null : ScreenParts.wrapped("§7" + group.note());
		return new PickedPanel.Data("§" + group.color() + title, dates, "All time", rows, "Coins / h per session", bars, buttons(pick, false), note, null);
	}

	private static <T> PickedPanel.Row pickedRow(String name, T picked, T other, Function<T, String> text) {
		return new PickedPanel.Row(name, text.apply(picked), text.apply(other), false, null);
	}

	private static <T extends Number> PickedPanel.Row pickedRow(String name, T picked, T other, Function<T, String> text, boolean higherIsBetter) {
		boolean better = picked != null && other != null
				&& (higherIsBetter ? picked.doubleValue() > other.doubleValue() : picked.doubleValue() < other.doubleValue());
		return new PickedPanel.Row(name, text.apply(picked), text.apply(other), better, null);
	}

	private SessionBook.Group pickedGroup(SessionBook book, List<SessionSummary> pick) {
		SessionBook.Group group = book.group(pick.getFirst().id());
		if (group == null) return null;
		return Set.copyOf(shownMembers(group)).equals(picked.keys()) ? group : null;
	}

	private List<Long> shownMembers(SessionBook.Group group) {
		Set<Long> shown = sessions.stream().map(SessionSummary::id).collect(Collectors.toSet());
		return group.sessions().stream().filter(shown::contains).toList();
	}

	private List<List<PickedPanel.Button>> buttons(List<SessionSummary> pick, boolean canGroup) {
		PickedPanel.Button stats = new PickedPanel.Button("Stats for these", "Open the Stats tab on just these sessions", b -> {
			pickedStats = true;
			tab = Tab.STATS;
			rebuild(true);
		});
		List<PickedPanel.Button> line = new ArrayList<>();
		if (canGroup) {
			List<Long> ids = pick.stream().map(SessionSummary::id).toList();
			line.add(new PickedPanel.Button("Group", null, b -> {
				dropdown.close();
				groupPopup.startNew(ids, b);
				openGroupPopup(b);
			}));
		}
		PickedPanel.Button archive = archiveButton(pick);
		if (archive != null) line.add(archive);
		return List.of(List.of(stats), line);
	}

	private static boolean archived(SessionSummary session) {
		return Surveyor.JOURNAL.archived().has(session.id());
	}

	private List<SessionSummary> visible() {
		return showArchived ? sessions.stream().filter(s -> !archived(s)).toList() : sessions;
	}

	private PickedPanel.Button archiveButton(List<SessionSummary> pick) {
		Long active = activeId();
		List<Long> visibleIds = pick.stream().filter(s -> !archived(s) && !Objects.equals(active, s.id())).map(SessionSummary::id).toList();
		List<Long> archivedIds = pick.stream().filter(JournalScreen::archived).map(SessionSummary::id).toList();
		if (!visibleIds.isEmpty()) {
			return new PickedPanel.Button("Archive " + visibleIds.size(), "Leaves the list, Stats, personal bests and the HUD. Undo right after", b -> {
				archive(Surveyor.JOURNAL.archived().with(visibleIds), visibleIds);
			});
		}
		if (!archivedIds.isEmpty()) {
			return new PickedPanel.Button("Restore " + archivedIds.size(), "Back in the list, Stats, personal bests and the HUD", b -> {
				archive(Surveyor.JOURNAL.archived().without(archivedIds), null);
			});
		}
		return null;
	}

	private void archive(Archived now, List<Long> archivedIds) {
		Surveyor.archive(now);
		undo = archivedIds;
		picked.clear();
		pickedStats = false;
		if (Surveyor.JOURNAL.archived().isEmpty()) showArchived = false;
		takeChanges();
		rebuild(true);
	}

	private int pickedPanelWidth() {
		return width < 640 ? (width - 2 * PADDING) / 2 : 200;
	}

	private static String sessionText(String key, SessionSummary session, Worth worth) {
		String shared = sessionNumber(key, session, worth);
		if (shared != null) return shared;
		return switch (key) {
			case "date" -> "§f" + day(session.start());
			case "start" -> "§7" + clock(session.start());
			case "coinRate" -> rateText(worth.perHour());
			case "perShaft" -> rateText(worth.perShaft());
			default -> "";
		};
	}

	private List<String> sessionTexts(String key, List<Worth> worths) {
		List<String> texts = new ArrayList<>();
		for (int i = 0; i < sessions.size(); i++) texts.add(sessionText(key, sessions.get(i), worths.get(i)));
		return texts;
	}

	private LayoutPanel.Part sessionPart(List<Worth> worths, TableColumns.Fit full, TableColumns.Fit drawn) {
		int sample = sampleSession >= 0 && sampleSession < sessions.size() ? sampleSession : 0;
		Map<String, String> notes = new HashMap<>();
		drawn.dropped().forEach(key -> notes.put(key, "§8back after Done"));
		full.dropped().forEach(key -> notes.put(key, "§cno room"));
		if (byDay) notes.put("start", "§8not with By day");
		return LayoutPanel.Part.of(LayoutPanel.Which.SESSIONS, TableColumns.SESSIONS, Column::key, Column::title,
				column -> sessionText(column.key(), sessions.get(sample), worths.get(sample)), notes, full);
	}

	private FlowLayout dayRow(List<Column> columns, Day day) {
		FlowLayout row = tableRow();
		row.surface(ROW_DAY);
		for (Column column : columns) {
			LabelComponent cell = cell(column, dayText(column.key(), day));
			row.child(column.key().equals("length") ? lengthTooltip(cell, day.totals().breakMillis(), day.totals().rateMillis()) : cell);
		}
		return row;
	}

	private static String dayText(String key, Day day) {
		SessionTotals totals = day.totals();
		return switch (key) {
			case "date" -> "§f" + day(day.start());
			case "length" -> "§f" + Format.duration(totals.millis());
			case "shafts" -> "§f" + totals.shafts();
			case "spawn" -> daySessions(day);
			case "powder" -> "§b" + Format.number(totals.powder());
			case "coins" -> coinText(day.coins());
			case "coinRate" -> dayRate(day);
			case "mined" -> "§f" + totals.mined();
			case "perShaft" -> rateText(day.worth().perShaft());
			default -> "";
		};
	}

	private static String daySessions(Day day) {
		int count = day.counted().size();
		return "§7" + count + (count == 1 ? " session" : " sessions");
	}

	private static LabelComponent indented(Column column, String text) {
		LabelComponent label = label(text);
		label.horizontalSizing(Sizing.fixed(Math.max(0, column.total() - INDENT)));
		label.margins(Insets.left(INDENT));
		return label;
	}

	private static UIComponent startCell(Column column, int indent, FiestaUse fiesta, FlaskUse flask, String text) {
		if (!fiesta.any() && !flask.any()) return indent > 0 ? indented(column, text) : cell(column, text);
		FlowLayout cell = UIContainers.horizontalFlow(Sizing.fixed(Math.max(0, column.total() - indent)), Sizing.content());
		cell.verticalAlignment(VerticalAlignment.CENTER);
		cell.margins(Insets.left(indent));
		cell.child(label(text));
		if (fiesta.any()) cell.child(FiestaMark.of(fiesta));
		if (flask.any()) cell.child(FlaskMark.of(flask));
		return cell;
	}

	private static String dayRate(Day day) {
		Double perHour = day.perHour();
		return rateText(perHour) + (perHour == null ? "" : " §8(avg)");
	}

	private StatsData statsData() {
		Object key = statsKey();
		List<SessionSummary> rangeSessions = pickedOn() ? pickedSessions().stream().filter(s -> !archived(s)).toList()
				: statsRange().sessions(visible(), System.currentTimeMillis());
		StatsData cached = statsCache.get(key);
		// ranges like the last 7 days move with the clock, so the same key can mean other sessions
		if (cached != null && sameItems(cached.sessions(), rangeSessions)) return cached;
		boolean all = !pickedOn() && statsRange() == StatsRange.ALL_TIME;
		List<JournalEntry> rangeEntries = all && !showArchived ? entries : StatsRange.flat(rangeSessions, SessionSummary::entries);
		List<MiningEntry> rangeMining = StatsRange.flat(rangeSessions, SessionSummary::mining);
		StatsData data = rangeEntries.isEmpty() ? new StatsData(rangeSessions, rangeEntries, rangeMining, null, null, null, null)
				: new StatsData(rangeSessions, rangeEntries, rangeMining,
						JournalStats.allTime(rangeEntries, rangeMining, StatsRange.flat(rangeSessions, SessionSummary::breaks), seenBreakAfter,
								Surveyor.JOURNAL.sessionBook()),
						JournalStats.campfires(rangeEntries), JournalStats.recentAverage(sessions, RECENT_SESSIONS),
						JournalStats.averageSearch(entries));
		statsCache.put(key, data);
		return data;
	}

	private MoneyData moneyData(StatsData data) {
		int changes = Surveyor.MONEY.changes();
		Object key = statsKey();
		MoneyData cached = moneyCache.get(key);
		if (cached != null && cached.of() == data && cached.changes() == changes) return cached;
		SessionMoney sessionMoney = Surveyor.MONEY.sessionMoney();
		MoneyStats money = sessionMoney.breakdown(data.sessions(), data.entries(), data.mining());
		List<Worth> worths = data.stats().oldestFirst().stream().map(sessionMoney::of).toList();
		List<JournalEntry> minedEntries = data.entries().stream().filter(Learner::mined).toList();
		MoneyStats mined = sessionMoney.breakdown(minedEntries, List.of());
		Worth range = sessionMoney.of(data.sessions());
		MoneyData fresh = new MoneyData(data, changes, money, sessionMoney.tax(data.entries(), data.mining(), money), worths, mined,
				range.moneyMillis(), sessionMoney.pristine(minedEntries, entry -> GameData.defaults().sharePerCorpse(entry.perfection())), range.rare());
		moneyCache.put(key, fresh);
		return fresh;
	}

	private static <T> boolean sameItems(List<T> a, List<T> b) {
		if (a.size() != b.size()) return false;
		for (int i = 0; i < a.size(); i++) {
			if (a.get(i) != b.get(i)) return false;
		}
		return true;
	}

	private void buildStatsTab(FlowLayout content) {
		statsColumns = Columns.of(width);
		statsColumnsWidth = width;
		boolean all = !pickedOn() && statsRange() == StatsRange.ALL_TIME;
		StatsData data = statsData();
		List<SessionSummary> rangeSessions = data.sessions();
		List<JournalEntry> rangeEntries = data.entries();
		FlowLayout totals = column();
		if (rangeEntries.isEmpty()) {
			totals.child(wrapped("§8No shafts in this range"));
			content.child(statsColumns(totals, column(), column()));
			return;
		}
		AllTime stats = data.stats();
		MoneyData moneyData = moneyData(data);
		MoneyStats money = moneyData.money();

		totals.child(coinsTotal(money, moneyData, beforeOutside(rangeSessions)));
		if (money.total() != null) totals.child(perHourRow(moneyData));
		totals.child(keyValue("Powder", "§b" + Format.number(stats.powder())));
		miningXpRows(rangeSessions).forEach(totals::child);
		List<JournalEntry> mined = rangeEntries.stream().filter(Learner::mined).toList();
		FlowLayout shafts = keyValue("Shafts", "§f" + stats.shafts() + "§7, " + mined.size() + " mined");
		applyTooltip(shafts, List.of(Component.literal("§fShafts §7" + stats.shafts()),
				Component.literal("§7Mined: your gem mined " + Efficiency.RECORD_MILLIS / 60_000 + " minutes or more, like the Calculator"),
				Component.literal("§8Not mined: left soon after entering, metal shafts and shafts from before mining was tracked")));
		shafts.margins(Insets.top(LINE_GAP));
		totals.child(shafts);
		totals.child(keyValue("Sessions", "§f" + stats.sessions()));
		long breakMillis = rangeSessions.stream().mapToLong(SessionSummary::breakMillis).sum();
		totals.child(breakTooltip(keyValue("Time shafting", "§f" + Format.duration(stats.timeMillis())), breakMillis));
		long spawning = rangeEntries.stream().filter(e -> e.searchMillis() != null).mapToLong(JournalEntry::searchMillis).sum();
		long inMined = mined.stream().mapToLong(JournalEntry::durationMillis).sum();
		FlowLayout split = keyValue("", "§8" + Format.duration(spawning) + " spawning, " + Format.duration(inMined) + " in mined shafts");
		applyTooltip(split, List.of(Component.literal("§fWhere the time went"), Component.literal("§7Spawning §f" + Format.duration(spawning)),
				Component.literal("§7Inside mined shafts §f" + Format.duration(inMined)),
				Component.literal("§8The rest: skipped shafts and the way back")));
		totals.child(split);
		JournalStats.Campfires campfires = data.campfires();
		if (campfires.placed() > 0) {
			Double cold = campfires.averageCold();
			totals.child(keyValue("Campfires", "§f" + campfires.placed()
					+ (cold == null ? "" : " §7avg at §b" + Math.round(cold) + "❄")));
		}
		EfficiencyStats.Summary efficiency = EfficiencyStats.of(rangeEntries);
		if (efficiency.all() != null) totals.child(efficiencyRow(efficiency.all()));
		FlowLayout corpsesHeading = section("Corpses looted");
		applyTooltip(corpsesHeading, corpseShareTip(stats));
		totals.child(corpsesHeading);
		for (String type : stats.corpsesSeen().keySet()) {
			totals.child(corpseRow(type, stats.looted().getOrDefault(type, 0), money, stats.drops().get(type)));
		}
		if (moneyData.pristine().coins() > 0) totals.child(pristineRow(moneyData.pristine()));
		pbs.addTo(totals, rangeEntries, rangeSessions);

		FlowLayout spawn = column();
		spawn.child(header("Spawn time"));
		if (all) {
			spawn.child(keyValue("All-time avg", stats.averageSearchMillis() == null ? "§8-"
					: "§f" + Format.duration(stats.averageSearchMillis())));
			Long recent = data.recentSpawn();
			if (recent != null && stats.averageSearchMillis() != null && sessions.size() > RECENT_SESSIONS) {
				spawn.child(keyValue("Last " + RECENT_SESSIONS + " sessions",
						"§f" + Format.duration(recent) + change(recent, stats.averageSearchMillis())));
			}
		} else {
			Long average = stats.averageSearchMillis();
			Long allTime = data.allTimeSpawn();
			spawn.child(keyValue("Avg", average == null ? "§8-"
					: "§f" + Format.duration(average) + (allTime == null ? "" : change(average, allTime))));
			spawn.child(keyValue("All-time avg", allTime == null ? "§8-" : "§f" + Format.duration(allTime)));
		}
		String legend = all ? "all-time avg" : "avg";
		spawn.child(chartSection("Avg spawn per session", journalSettings().spawnChart(), legend,
				type -> changeJournal(j -> j.withSpawnChart(type))));
		spawn.child(spawnChart(stats.oldestFirst(), stats.averageSearchMillis(), legend));
		spawn.child(chartSection("Coins / h per session", journalSettings().coinChart(), legend,
				type -> changeJournal(j -> j.withCoinChart(type))));
		Double averageRate = moneyData.perHour();
		spawn.child(coinChart(stats.oldestFirst(), moneyData.sessionWorths(), averageRate, money.total() != null, legend, moneyData.moneyMillis()));

		FlowLayout odds = column();
		coinSources(odds, money);
		int typed = stats.typedShafts();
		List<String> rightNames = new ArrayList<>();
		stats.types().keySet().forEach(code -> rightNames.add(shaftNames.name(code)));
		moneyData.mined().types().keySet().forEach(code -> rightNames.add(shaftNames.name(code)));
		efficiency.types().forEach(t -> rightNames.add(shaftNames.name(t.type())));
		List<String> typeShares = stats.types().values().stream()
				.map(variants -> "§f" + Math.round(100.0 * variants.values().stream().mapToInt(Integer::intValue).sum() / typed) + "%").toList();
		BarSizes typeSizes = barSizes(rightNames, typeShares, statsRightRoom());
		typeEfficiency(odds, efficiency, typeSizes.name());
		typeCoins(odds, moneyData.mined(), typeSizes.name());
		heading(odds, "Shaft types seen");
		for (Map.Entry<String, Map<String, Integer>> type : stats.types().entrySet()) {
			String name = shaftNames.name(type.getKey());
			int total = type.getValue().values().stream().mapToInt(Integer::intValue).sum();
			FlowLayout row = barRow("§f" + name, total / (double) typed,
					"§f" + Math.round(100.0 * total / typed) + "%", 0xFF000000 | shaftNames.rgb(type.getKey()), typeSizes);
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(Component.literal("§f" + name + " shafts §7" + total));
			type.getValue().forEach((variant, count) -> {
				if (!variant.equals(ShaftNames.LITTLEFOOT)) tooltip.add(Component.literal(shaftNames.coloredName(type.getKey(), variant) + " §f" + count));
			});
			row.tooltip(tooltip);
			odds.child(row);
		}
		content.child(statsColumns(totals, spawn, odds));
	}

	private UIComponent statsColumns(FlowLayout left, FlowLayout middle, FlowLayout right) {
		Columns widths = columns();
		if (!widths.narrow()) {
			FlowLayout columns = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.expand());
			columns.gap(GAP);
			columns.child(scrollColumn(Sizing.fixed(widths.left()), left));
			columns.child(scrollColumn(Sizing.fixed(widths.middle()), middle));
			columns.child(scrollColumn(Sizing.fixed(widths.right()), right));
			return columns;
		}
		FlowLayout page = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		page.gap(GAP);
		page.padding(Insets.right(NARROW_BAR));
		FlowLayout top = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		top.gap(GAP);
		top.child(statsPanel(Sizing.fixed(widths.left()), left));
		top.child(statsPanel(Sizing.fixed(widths.right()), right));
		page.child(top);
		page.child(statsPanel(Sizing.fixed(widths.middle()), middle));
		return scroll(Sizing.fill(100), Sizing.expand(), page);
	}

	private static FlowLayout statsPanel(Sizing width, FlowLayout column) {
		FlowLayout panel = UIContainers.verticalFlow(width, Sizing.content());
		panel.surface(PANEL);
		panel.padding(Insets.of(COLUMN_PADDING));
		panel.child(column);
		return panel;
	}

	record Columns(int left, int middle, int right, boolean narrow) {
		static Columns of(int width) {
			if (width < STATS_NARROW) {
				int inner = width - 2 * PADDING - NARROW_BAR;
				int left = (inner - GAP) / 2;
				return new Columns(left, inner, inner - GAP - left, true);
			}
			int inner = width - 2 * PADDING;
			int left = Math.round(STATS_LEFT / 100f * inner);
			int right = Math.round(STATS_RIGHT / 100f * inner);
			return new Columns(left, inner - left - right - 2 * GAP, right, false);
		}
	}

	private Columns columns() {
		if (statsColumns == null || statsColumnsWidth != width) {
			statsColumns = Columns.of(width);
			statsColumnsWidth = width;
		}
		return statsColumns;
	}

	private static void heading(FlowLayout column, String title) {
		column.child(column.children().isEmpty() ? header(title) : section(title));
	}

	private static List<Component> corpseShareTip(AllTime stats) {
		List<Component> tip = new ArrayList<>();
		tip.add(Component.literal("§fShafts with a corpse"));
		for (String type : stats.corpsesSeen().keySet()) {
			int with = stats.shaftsWithCorpse().getOrDefault(type, 0);
			tip.add(Component.literal(CorpseType.color(type) + type + " §f" + Format.percent(with, stats.shafts()) + " §8" + with + " of "
					+ stats.shafts() + ", " + String.format(Locale.ROOT, "%.2f", stats.corpsesSeen().get(type) / (double) stats.shafts())
					+ " a shaft"));
		}
		return tip;
	}

	private FlowLayout efficiencyRow(EfficiencyStats.Group all) {
		FlowLayout row = keyValue("Efficiency", "§f" + Format.percent(all.median()) + " §8" + all.shafts() + (all.shafts() == 1 ? " shaft" : " shafts"));
		applyTooltip(row, efficiencyTip("Middle of your mined shafts in this range", null));
		return row;
	}

	private static List<Component> efficiencyTip(String which, EfficiencyStats.Group shafts) {
		List<Component> tooltip = new ArrayList<>();
		tooltip.add(Component.literal("§fEfficiency"));
		tooltip.add(Component.literal("§7Blocks you broke against nonstop mining"));
		tooltip.add(Component.literal("§7" + which + (shafts == null ? "" : ", " + shafts.shafts() + (shafts.shafts() == 1 ? " shaft" : " shafts"))));
		tooltip.add(Component.literal("§8From your first gem block, no Gemstone Spread"));
		return tooltip;
	}

	private void typeEfficiency(FlowLayout column, EfficiencyStats.Summary efficiency, int nameWidth) {
		if (efficiency.types().isEmpty()) return;
		heading(column, "Efficiency per shaft type");
		int valueWidth = efficiency.types().stream().mapToInt(t -> font.width(Format.percent(t.all().median()))).max().orElse(0);
		BarSizes sizes = new BarSizes(nameWidth, valueWidth, statsRightRoom());
		for (EfficiencyStats.Type type : efficiency.types()) {
			String name = shaftNames.name(type.type());
			EfficiencyStats.Group all = type.all();
			FlowLayout row = barRow(name, Math.min(1, all.median()), "§f" + Format.percent(all.median()),
					0xFF000000 | shaftNames.rgb(type.type()), sizes);
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(Component.literal("§f" + name + " §7" + Format.percent(all.median()) + " over " + all.shafts()
					+ (all.shafts() == 1 ? " shaft" : " shafts")));
			if (all.ticks() != null) tooltip.add(Component.literal("§7" + MiningText.ticks(all.ticks()) + " ticks a block"));
			if (type.variants().size() > 1) {
				type.variants().forEach((variant, group) -> tooltip.add(Component.literal(shaftNames.coloredName(type.type(), variant)
						+ " §f" + Format.percent(group.median()) + " §8" + group.shafts())));
			}
			row.tooltip(tooltip);
			column.child(row);
		}
	}

	private FlowLayout perHourRow(MoneyData moneyData) {
		Double perHour = moneyData.perHour();
		long moneyMillis = moneyData.moneyMillis();
		FlowLayout row = keyValue("Coins / h", perHour == null ? "§8-" : coinText(perHour));
		List<Component> tooltip = new ArrayList<>(List.of(Component.literal("§fCoins / h"), Component.literal("§7Coins over " + Format.duration(moneyMillis)
				+ " shafting"), Component.literal("§8Breaks past their first " + minutes(seenBreakAfter) + " left out")));
		String rare = CoinBreakdown.rare(moneyData.rare());
		if (rare != null) tooltip.add(Component.literal(rare));
		if (!Surveyor.MONEY.excluded().isEmpty()) tooltip.add(Component.literal("§8Excluded shafts and their time left out"));
		applyTooltip(row, tooltip);
		return row;
	}

	private void coinSources(FlowLayout column, MoneyStats money) {
		if (money.total() == null) return;
		List<CoinBreakdown.Source> sources = CoinBreakdown.sources(money, tooltipHeight());
		if (sources.isEmpty()) return;
		LabelComponent heading = wrapped("§7Where your coins came from");
		heading.margins(Insets.bottom(3));
		column.child(heading);
		List<String> values = sources.stream().map(s -> s.coins() == null ? CoinBreakdown.noPrice(money.ironman()) : CoinBreakdown.coins(s.coins()))
				.toList();
		BarSizes sizes = barSizes(sources.stream().map(CoinBreakdown.Source::name).toList(), values, statsRightRoom());
		double income = money.income();
		for (int i = 0; i < sources.size(); i++) {
			CoinBreakdown.Source source = sources.get(i);
			boolean cost = source.coins() != null && source.coins() < 0;
			double fraction = source.share() != null ? source.share() : cost && income > 0 ? Math.min(1, -source.coins() / income) : 0;
			String name = ScreenParts.clip(font, source.name(), Math.max(10, sizes.room() - sizes.value() - 2 * BAR_ROW_GAP));
			FlowLayout row = barRow(name, fraction, values.get(i), cost ? 0xFFFF5555 : 0xFFFFAA00, sizes);
			column.child(withTips(row, TooltipLines.of(source.tooltip())));
		}
	}

	private FlowLayout coinsTotal(MoneyStats money, MoneyData moneyData, boolean beforeOutside) {
		FlowLayout row = keyValue("Coins", coinText(money.total()));
		if (money.total() == null) return row;
		Double perHour = moneyData.perHour();
		long moneyMillis = moneyData.moneyMillis();
		double tax = moneyData.tax();
		shiftTooltip(row, CoinBreakdown.detailed(money, perHour, moneyMillis, beforeOutside, tax, tooltipHeight()),
				CoinBreakdown.basic(money, perHour, moneyMillis));
		return row;
	}

	private FlowLayout corpseRow(String type, int looted, MoneyStats money, JournalStats.Drops drops) {
		MoneyStats.CorpseCoins corpse = money.corpses().get(type);
		String value = CorpseType.color(type) + looted;
		FlowLayout row = keyValue(type, corpse == null ? value : value + " §7(" + CoinBreakdown.coins(corpse.each()) + " §7avg)");
		if (corpse == null && drops == null) return row;
		return withTips(row, TooltipLines.of(CoinBreakdown.corpse(type, looted, corpse, drops, tooltipHeight(),
				Surveyor.MONEY.settings().isIronman())));
	}

	private FlowLayout pristineRow(PristineCoins pristine) {
		FlowLayout row = keyValue("Pristine", "§6" + Coins.format(pristine.coins()));
		List<Component> tip = new ArrayList<>();
		tip.add(Component.literal("§fPristine from corpses §6" + Coins.format(pristine.coins())));
		tip.add(Component.literal("§7From your Glacite Golem, in " + pristine.shafts() + " mined " + (pristine.shafts() == 1 ? "shaft" : "shafts")));
		boolean first = true;
		for (Map.Entry<String, PristineCoins.Type> type : pristine.byCoins()) {
			String each = first ? " §8" + Coins.format(type.getValue().each()) + " a corpse" : "";
			tip.add(Component.literal(CorpseType.color(type.getKey()) + type.getKey() + " §f" + Coins.format(type.getValue().coins()) + each));
			first = false;
		}
		tip.add(Component.literal("§8Part of Mined gems, not on top"));
		applyTooltip(row, tip);
		return row;
	}

	private void typeCoins(FlowLayout column, MoneyStats money, int nameWidth) {
		List<Map.Entry<String, MoneyStats.TypeCoins>> types = money.types().entrySet().stream()
				.sorted(Comparator.comparingDouble((Map.Entry<String, MoneyStats.TypeCoins> e) -> -e.getValue().each())).toList();
		if (types.isEmpty()) return;
		heading(column, "Avg coins per mined shaft");
		double made = types.stream().mapToDouble(e -> Math.max(0, e.getValue().coins())).sum();
		int valueWidth = types.stream().mapToInt(e -> font.width(typeCoinsText(e.getValue()))).max().orElse(0);
		BarSizes sizes = new BarSizes(nameWidth, valueWidth, statsRightRoom());
		for (Map.Entry<String, MoneyStats.TypeCoins> type : types) {
			String name = shaftNames.name(type.getKey());
			Double share = made > 0 ? Math.max(0, type.getValue().coins()) / made : null;
			FlowLayout row = barRow(name, share == null ? 0 : share, typeCoinsText(type.getValue()),
					0xFF000000 | shaftNames.rgb(type.getKey()), sizes);
			column.child(withTips(row, TooltipLines.of(CoinBreakdown.shaftType(name, type.getValue(), share,
					v -> shaftNames.coloredName(type.getKey(), v)))));
		}
	}

	private static String typeCoinsText(MoneyStats.TypeCoins type) {
		return CoinBreakdown.coins(type.each()) + " §8(" + type.shafts() + ")";
	}

	private void rangeButtons(PageBar bar) {
		bar.word(PageBar.RANGE, List.of("§f" + PageBar.RANGE, "§7Which sessions the whole Stats tab counts"));
		bar.ranges(pickedOn() ? null : statsRange(), range -> {
			pickedStats = false;
			changeJournal(j -> j.withStatsRange(range));
			rebuild(true);
		});
		if (picked.isEmpty()) return;
		String text = "Picked (" + picked.size() + ")";
		bar.left(PageBar.choice(text, pickedOn(), List.of("§f" + text, "§7The sessions you picked on the Overview"), () -> {
			pickedStats = true;
			rebuild(true);
		}));
	}

	private boolean pickedOn() {
		return pickedStats && !picked.isEmpty();
	}

	private Object statsKey() {
		return pickedOn() ? picked.keys() : statsRange();
	}

	private List<SessionSummary> pickedSessions() {
		return sessions.stream().filter(s -> picked.contains(s.id())).toList();
	}

	private static StatsRange statsRange() {
		return journalSettings().statsRange();
	}

	private FlowLayout chartSection(String title, ChartType type, String legend, java.util.function.Consumer<ChartType> pick) {
		FlowLayout section = section(title);
		LabelComponent label = (LabelComponent) section.children().getLast();
		section.removeChild(label);
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.verticalAlignment(VerticalAlignment.CENTER);
		label.horizontalSizing(Sizing.expand());
		label.tooltip(List.of(Component.literal("§f" + title), Component.literal("§fWhite line§7: " + legend)));
		row.child(label);
		FlowLayout chips = UIContainers.horizontalFlow(Sizing.content(), Sizing.content());
		chips.gap(2);
		for (ChartType option : ChartType.values()) {
			chips.child(ChipButton.of(option.displayName(), option == type, List.of("§fShow sessions as " + option.displayName().toLowerCase(Locale.ROOT)),
					() -> {
						if (option == type) return;
						pick.accept(option);
						rebuild(true);
					}));
		}
		row.child(chips);
		section.child(row);
		return section;
	}

	private static String change(long now, long before) {
		long difference = now - before;
		return Math.abs(difference) < 1000 ? " §7(same)"
				: difference < 0 ? " §7(§a" + Format.duration(-difference) + " faster§7)"
				: " §7(§c" + Format.duration(difference) + " slower§7)";
	}

	private int tooltipHeight() {
		return height - 10;
	}

	private void shiftTooltip(FlowLayout row, List<String> normal, List<String> shifted) {
		ShiftTip tip = new ShiftTip(row, TooltipLines.of(normal), TooltipLines.of(shifted));
		shiftTips.add(tip);
		withTips(row, shiftShown ? tip.shifted() : tip.normal());
	}

	@Override
	protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		boolean shift = minecraft.hasShiftDown();
		if (shift != shiftShown) {
			shiftShown = shift;
			for (ShiftTip tip : shiftTips) withTips(tip.row(), shift ? tip.shifted() : tip.normal());
		}
		pbs.rehome();
		boolean drag = layout.dragging();
		super.onDraw(graphics, drag ? -1 : mouseX, drag ? -1 : mouseY, delta);
		if (tab == Tab.GUIDE && !viewing) guide.rehome();
		pbs.drawDrag(graphics);
		layout.draw(graphics);
	}

	private boolean beforeOutside(List<SessionSummary> range) {
		if (mining.isEmpty()) return false;
		long first = mining.getFirst().sessionId();
		return range.stream().anyMatch(s -> s.id() < first);
	}

	private static String rateText(Double coins) {
		return coinText(coins, "§7");
	}

	@Override
	protected boolean onClick(MouseButtonEvent click, boolean doubled) {
		List<Long> hadUndo = undo;
		boolean handled = mouseClickedInner(click, doubled);
		// any click ends the undo offer, unless that click archived something itself
		if (hadUndo != null && undo == hadUndo) {
			undo = null;
			rebuild(true);
		}
		return handled;
	}

	private boolean mouseClickedInner(MouseButtonEvent click, boolean doubled) {
		if (dropdown.click(click.x(), click.y())) return true;
		if (layout.grab(click)) return true;
		if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT && viewing && detail != null && selected < 0 && detail.isInBoundingBox(click.x(), click.y())) {
			editLayout(LayoutPanel.Which.CARD);
			return true;
		}
		if (pbs.grab(click)) return true;
		return super.onClick(click, doubled);
	}

	@Override
	protected boolean onScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
		dropdown.scroll(mouseX, mouseY);
		return super.onScroll(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	protected boolean onDrag(MouseButtonEvent drag, double dx, double dy) {
		if (layout.busy()) {
			layout.dragTo(drag.x(), drag.y());
			return true;
		}
		if (pickedShafts.dragging() || picked.dragging()) {
			dragY = drag.y();
			dragPick();
			return true;
		}
		if (!pbs.dragging()) return super.onDrag(drag, dx, dy);
		pbs.dragTo(drag.y());
		return true;
	}

	@Override
	protected boolean onRelease(MouseButtonEvent release) {
		if (layout.busy()) {
			layout.release();
			return true;
		}
		if (pickedShafts.dragging() && release.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			Picked.Click click = pickedShafts.up();
			int index = shaftIndex(shaftRows.pressed());
			if (click == Picked.Click.EMPTY) {
				List<Long> row = shaftRows.pressedRow();
				if (row.size() > 1) excludeAll(row.stream().map(this::shaftIndex).filter(i -> i >= 0).map(i -> sessions.get(sessionIndex).entries().get(i)).toList());
				else if (index >= 0) toggleExcluded(sessions.get(sessionIndex).entries().get(index));
				return true;
			}
			if (pickedShafts.size() == 1) selected = shaftIndex(pickedShafts.keys().iterator().next());
			rebuild(true);
			return true;
		}
		if (picked.dragging() && release.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			Long pressed = sessionRows.pressed();
			if (picked.up() == Picked.Click.EMPTY && indexOf(pressed) >= 0) picked.pickOne(pressed);
			rebuild(true);
			return true;
		}
		if (!pbs.dragging()) return super.onRelease(release);
		pbs.drop();
		return true;
	}

	private FlowLayout spawnChart(List<SessionSummary> oldestFirst, Long average, String legend) {
		List<BarChart.Bar> bars = new ArrayList<>();
		for (SessionSummary session : oldestFirst) {
			if (session.averageSearchMillis() == null) continue;
			bars.add(new BarChart.Bar(session, session.averageSearchMillis() / 1000.0, BAR_GREEN, List.of(
					Component.literal("§f" + day(session.start()) + " " + clock(session.start())),
					Component.literal("§7Avg spawn " + spawn(session.averageSearchMillis()) + " §7over " + session.timedSpawns() + " shafts"))));
		}
		return barChart(bars, new BarChart.Look(journalSettings().spawnChart(), 0xFF55FF55, ChartAxis.SPAWN_STEPS,
				seconds -> ChartAxis.seconds(Math.round(seconds)), average == null ? null : average / 1000.0, 0xB0FFFFFF,
				"§fWhite line§7: " + legend, ChartTips.spawn(oldestFirst), "§8No timed spawns yet"));
	}

	private FlowLayout coinChart(List<SessionSummary> oldestFirst, List<Worth> worths, Double average, boolean priced, String legend,
			long totalMillis) {
		List<BarChart.Bar> bars = new ArrayList<>();
		List<ChartTips.SessionCoins> sessionCoins = new ArrayList<>();
		for (int i = 0; i < oldestFirst.size(); i++) {
			SessionSummary session = oldestFirst.get(i);
			Worth worth = worths.get(i);
			Double coins = worth.coins();
			Double rate = worth.perHour();
			sessionCoins.add(new ChartTips.SessionCoins(coins, rate, worth.rateCoins()));
			if (rate == null) continue;
			List<Component> tip = new ArrayList<>();
			tip.add(Component.literal("§f" + day(session.start()) + " " + clock(session.start())));
			tip.add(Component.literal("§7Coins / h " + CoinBreakdown.coins(rate)));
			tip.add(Component.literal("§7Coins " + coinText(coins) + " §7in " + Format.duration(worth.moneyMillis())));
			String rare = CoinBreakdown.rare(worth.rare());
			if (rare != null) tip.add(Component.literal(rare));
			if (session.breakMillis() > 0) tip.add(Component.literal("§8Breaks left out: " + Format.duration(session.breakMillis())));
			tip.add(Component.literal("§7Shafts §f" + session.shafts()));
			bars.add(new BarChart.Bar(session, rate, Math.round(rate) < 0 ? BAR_RED : BAR_GOLD, tip));
		}
		String empty = priced ? "§8Needs a session of " + JournalStats.MIN_RATE_MILLIS / 60_000 + "+ minutes" : "§8No prices yet";
		return barChart(bars, new BarChart.Look(journalSettings().coinChart(), 0xFFFFAA00, ChartAxis.COIN_STEPS, JournalScreen::axisCoins,
				average, 0xB0FFFFFF, "§fWhite line§7: " + legend, ChartTips.coins(sessionCoins, totalMillis), empty));
	}

	private static String axisCoins(double coins) {
		return Coins.whole(coins);
	}

	private FlowLayout barChart(List<BarChart.Bar> bars, BarChart.Look look) {
		return BarChart.of(font, bars, look, statsMiddleRoom(), height, this::openSession);
	}

	private record BarSizes(int name, int value, int room) {
	}

	private BarSizes barSizes(List<String> names, List<String> values, int room) {
		return new BarSizes(TableColumns.atLeast(BAR_NAME, tables.widest(names)), TableColumns.atLeast(BAR_VALUE, tables.widest(values)), room);
	}

	private FlowLayout barRow(String name, double fraction, String value, int argb, BarSizes sizes) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fixed(ROW_HEIGHT));
		row.verticalAlignment(VerticalAlignment.CENTER);
		row.gap(BAR_ROW_GAP);
		LabelComponent nameLabel = label("§f" + name);
		boolean withTrack = sizes.room() - sizes.name() - sizes.value() - 2 * BAR_ROW_GAP >= BAR_MIN;
		nameLabel.horizontalSizing(withTrack ? Sizing.fixed(sizes.name()) : Sizing.expand());
		row.child(nameLabel);
		if (withTrack) row.child(barTrack(fraction, argb));
		LabelComponent valueLabel = label(value);
		valueLabel.horizontalSizing(Sizing.fixed(sizes.value()));
		valueLabel.horizontalTextAlignment(HorizontalAlignment.RIGHT);
		row.child(valueLabel);
		return row;
	}

	private static FlowLayout barTrack(double fraction, int argb) {
		FlowLayout track = UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(5));
		track.surface(Surface.flat(0x14FFFFFF));
		BoxComponent fill = UIComponents.box(Sizing.fill((int) Math.round(Math.min(1, fraction) * 100)), Sizing.fill(100));
		fill.fill(true);
		fill.color(Color.ofArgb(argb));
		track.child(fill);
		return track;
	}

	private FlowLayout table(List<Column> columns, FlowLayout rows, boolean sortable, Runnable edit, int gutter) {
		KeptScroll scroll = scroll(Sizing.fill(100), Sizing.expand(), rows);
		tableScroll = scroll;
		return tables.panel(columns, scroll, sortable, edit, gutter);
	}

	private FlowLayout row(int position, int index) {
		FlowLayout row = tableRow();
		row.surface(rowSurface(position, index, false));
		row.cursorStyle(CursorStyle.HAND);
		row.mouseEnter().subscribe(() -> row.surface(rowSurface(position, index, true)));
		row.mouseLeave().subscribe(() -> row.surface(rowSurface(position, index, false)));
		return row;
	}

	private Surface plainSurface(int position, int index) {
		return rowSurface(position, index, false);
	}

	private Surface rowSurface(int position, int index, boolean hovered) {
		if (index == FOLD_INDEX) {
			boolean all = !foldKeys.isEmpty() && !layout.editing() && foldKeys.stream().allMatch(pickedShafts::contains);
			return all ? ROW_SELECTED : hovered ? ROW_HOVER : Surface.BLANK;
		}
		if (layout.editing()) {
			if (viewing ? index == selected : index == sampleSession) return ROW_SELECTED;
		} else {
			if (viewing && shaftPicked(index)) return ROW_SELECTED;
			if (viewing && pickedShafts.isEmpty() && index == selected) return ROW_SELECTED;
			if (!viewing && tab == Tab.OVERVIEW && index < sessions.size() && picked.contains(sessions.get(index).id())) return ROW_SELECTED;
		}
		if (hovered) return ROW_HOVER;
		if (viewing && foldIndexes.contains(index)) return ROW_FOLDED;
		return position % 2 == 1 ? ROW_EVEN : Surface.BLANK;
	}

	private static LabelComponent minedCell(Column column, JournalEntry entry) {
		LabelComponent cell = cell(column, minedText(entry));
		int tier = Surveyor.MONEY.settings().metalTierUsed().tier();
		if (NotMined.of(entry)) return cell;
		if (entry.gems() != null) cell.tooltip(List.of(Component.literal(minedColor(entry.gems().gem()) + minedGems(entry))));
		else if (entry.metal() != null) cell.tooltip(List.of(Component.literal(minedColor(entry.metal().metal()) + entry.metal().text(tier))));
		return cell;
	}

	private static String minedText(JournalEntry entry) {
		return JournalText.mined(entry, Surveyor.MONEY.settings().metalTierUsed().tier());
	}

	private static String outsideMined(SessionSummary session) {
		Map<String, Double> fine = OutsideMining.fineGems(session.mining(), TextPatterns.defaults());
		return fine.isEmpty() ? "§8-" : "§f" + Format.decimal(fine.values().stream().mapToDouble(Double::doubleValue).sum());
	}

	private static String minedGems(JournalEntry entry) {
		return Format.decimal(entry.gems().fineEquivalent()) + " Fine " + entry.gems().gem();
	}

	private static FlowLayout column() {
		FlowLayout column = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		column.gap(2);
		return column;
	}

	private KeptScroll scrollColumn(Sizing width, FlowLayout column) {
		KeptScroll scroll = scroll(width, Sizing.fill(100), column);
		scroll.surface(PANEL);
		scroll.paddedWithBar(COLUMN_PADDING);
		return scroll;
	}

	static String minutes(long millis) {
		long seconds = millis / 1000;
		return seconds % 60 != 0 ? Format.duration(millis) : seconds / 60 + " min";
	}

	private <T extends UIComponent> T breakTooltip(T component, long breakMillis) {
		if (breakMillis <= 0) return component;
		component.tooltip(List.of(Component.literal("§7Breaks left out: §f" + Format.duration(breakMillis)),
				Component.literal("§8After " + minutes(seenBreakAfter) + " without mining, or while paused, time stops counting per hour")));
		return component;
	}

	private <T extends UIComponent> T lengthTooltip(T component, long breakMillis, long rateMillis) {
		if (breakMillis <= 0) return component;
		component.tooltip(List.of(Component.literal("§7Breaks: §f" + Format.duration(breakMillis)),
				Component.literal("§7Without breaks: §f" + Format.duration(rateMillis)),
				Component.literal("§8After " + minutes(seenBreakAfter) + " without mining, or while paused, time stops counting per hour")));
		return component;
	}

	private static List<FlowLayout> miningXpRows(List<SessionSummary> range) {
		long xp = 0;
		long millis = 0;
		for (SessionSummary session : range) {
			Long gained = Surveyor.SKILLS.session(session.id());
			if (gained == null) continue;
			xp += gained;
			millis += session.rateMillis();
		}
		SkillLevels.Level level = Surveyor.SKILLS.level();
		List<FlowLayout> rows = new ArrayList<>();
		if (xp == 0 && level == null) return rows;
		Double perHour = xp == 0 ? null : JournalStats.perHour(xp, millis);
		FlowLayout total = keyValue("Mining XP", xp == 0 ? "§8-" : "§3" + shortNumber(xp) + (perHour == null ? "" : " §7" + shortNumber(perHour) + " / h"));
		List<Component> tip = new ArrayList<>();
		tip.add(Component.literal("§fMining XP §7" + Format.number(xp)));
		tip.add(Component.literal("§7From your action bar, only what Surveyor saw"));
		if (level != null) tip.add(Component.literal("§7Level §f" + level.level() + " §8" + shortNumber(level.done()) + " of " + shortNumber(level.need())));
		applyTooltip(total, tip);
		rows.add(total);
		for (XpRoad.Step step : XpRoad.of(level, perHour, 2)) {
			rows.add(keyValue("", "§8Lvl " + step.level() + " in " + shortNumber(step.xp()) + (step.millis() == null ? "" : ", " + hours(step.millis()))));
		}
		return rows;
	}

	private static String shortNumber(double value) {
		return HudFormat.format(HudValue.Kind.INTEGER, 1, Math.round(value));
	}

	private static String hours(long millis) {
		return millis < 3_600_000 ? Format.duration(millis) : Math.round(millis / 3_600_000.0) + "h";
	}

	private static FlowLayout keyValue(String key, String value) {
		FlowLayout row = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.content());
		row.gap(KEY_GAP);
		row.child(label("§7" + key));
		LabelComponent valueLabel = label(value);
		valueLabel.horizontalSizing(Sizing.expand());
		row.child(valueLabel);
		return row;
	}

	private static LabelComponent header(String text) {
		LabelComponent label = label("§7" + text);
		label.margins(Insets.bottom(3));
		return label;
	}

	private static FlowLayout section(String title) {
		FlowLayout section = UIContainers.verticalFlow(Sizing.fill(100), Sizing.content());
		section.margins(Insets.vertical(4));
		section.gap(3);
		section.child(divider());
		if (title != null) section.child(wrapped("§7" + title));
		return section;
	}

	private static UIComponent spacer(int height) {
		return UIComponents.box(Sizing.fixed(1), Sizing.fixed(height)).color(Color.ofArgb(0));
	}

	private static String time(long millis) {
		return TIME.format(Instant.ofEpochMilli(millis).atZone(ZONE));
	}

	private static LocalDate date(long millis) {
		return DayText.date(millis, ZONE);
	}

	private String sessionRange(SessionSummary session, int room) {
		String start = day(session.start()) + " " + clock(session.start());
		String full = start + " to " + clock(session.end());
		if (font.width(full) <= room) return full;
		return font.width(start) <= room ? start : day(session.start());
	}

	private int barRoom(List<UIComponent> items) {
		int used = 2 * PADDING + 2 * BAR_PADDING + BAR_GAP * items.size();
		for (UIComponent item : items) used += fixedWidth(item);
		return width - used;
	}

	int statsLeftRoom() {
		return columns().left() - 2 * COLUMN_PADDING;
	}

	private int statsMiddleRoom() {
		return columns().middle() - 2 * COLUMN_PADDING;
	}

	private int statsRightRoom() {
		return columns().right() - 2 * COLUMN_PADDING;
	}

	private static int fixedWidth(UIComponent component) {
		Insets margins = component.margins().get();
		return component.horizontalSizing().get().value + margins.left() + margins.right();
	}

	private static String fine(double value) {
		return value > 0 && value < 0.05 ? "<0.1" : Format.decimal(value);
	}

	private static String compact(double value) {
		if (value >= 9.95 || value == Math.rint(value)) return Format.number(Math.round(value));
		return fine(value);
	}
}
