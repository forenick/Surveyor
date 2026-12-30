package dev.skysurveyor.screen;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextAreaComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.Positioning;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.changelog.Changelog;
import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.settings.WearSettings;

// Surveyor's own screen: the sidebar, the open page's list and its answer. every page is a Page
public final class SurveyorScreen extends OwoScreen implements PageHost {

	private final JournalData data = new JournalData();
	private final Map<NavPage, Page> pages = new EnumMap<>(NavPage.class);
	private final Dropdown.Open dropdown = new Dropdown.Open();
	private final KeptScrolls scrolls = new KeptScrolls();
	private final SessionsPage sessions = new SessionsPage(this, data);
	private final StatsPage stats = new StatsPage(this, data, sessions);
	private final SettingsPage settings = new SettingsPage(this);
	private final Screen parent;
	private NavPage open = NavPage.SESSIONS;
	private SessionPage opened; // the open session, in place of the list
	private Metrics look;
	private FlowLayout root;
	private FlowLayout answer;
	private int mainWidth;
	private boolean folded = Surveyor.SETTINGS.get().screen().folded();
	private boolean details;
	private boolean help;
	private boolean answerChanged;
	private boolean fresh;
	private int moneyChanges = Surveyor.MONEY.changes();
	private Changelog changelog;

	public SurveyorScreen() {
		this(null);
	}

	private SurveyorScreen(Screen parent) {
		super(Component.literal("Surveyor"));
		this.parent = parent;
		Surveyor.MONEY.refresh();
		pages.put(NavPage.SESSIONS, sessions);
		pages.put(NavPage.STATS, stats);
		pages.put(NavPage.CALCULATOR, new CalculatorPage(this));
		pages.put(NavPage.UPGRADES, new UpgradesPage(this));
		pages.put(NavPage.HOTM, new HotmPage(this));
		if (WearSettings.ON) pages.put(NavPage.LOCKER, new LockerPage(this));
		pages.put(NavPage.PLAYERS, new PlayersPage(this));
		pages.put(NavPage.CHANGELOG, new ChangelogPage(this));
		pages.put(NavPage.SETTINGS, settings);
	}

	// at is a category's id or a setting's name, null for the settings as they open
	public static SurveyorScreen settings(Screen parent, String at) {
		SurveyorScreen screen = new SurveyorScreen(parent);
		screen.open = NavPage.SETTINGS;
		if (at != null) screen.settings.open(at);
		return screen;
	}

	static SurveyorScreen openOn(NavPage page) {
		SurveyorScreen screen = new SurveyorScreen();
		screen.open = page;
		return screen;
	}

	boolean on(NavPage page) {
		return open == page;
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	private Page page() {
		return opened != null ? opened : pages.get(open);
	}

	void go(NavPage target) {
		Page next = pages.get(target);
		if (next == null) {
			page().leave();
			minecraft.gui.setScreen(new EditHudScreen(this, Surveyor.HUD));
			return;
		}
		page().leave();
		dropdown.close();
		open = target;
		opened = null;
		details = false;
		help = false;
		rebuild(false);
	}

	@Override
	protected void build(FlowLayout root) {
		this.root = root;
		root.surface(Parts.DIM);
		rebuild(false);
	}

	@Override
	protected void refill(boolean resized) {
		if (data.changed() && !busy()) data.take();
		rebuild(true);
	}

	@Override
	public void rebuild(boolean keepScroll) {
		scrolls.rebuild(keepScroll, this::buildScreen);
	}

	private void buildScreen() {
		changelog = Surveyor.CHANGELOG.current();
		look = Metrics.of(width, height);
		if (opened != null && opened.session() == null) opened = null;
		page().beforeBuild();
		// without its button nobody could close it
		if (!page().stripButtons().isEmpty()) details = false;
		// owo keeps a removed box focused, so let go of it first
		if (root.focusHandler() != null) root.focusHandler().focus(null, null);
		root.clearChildren();
		root.padding(Insets.of(look.margin()));
		Page page = page();
		boolean plain = page.answer() == null;
		int side = look.wide() && !plain ? look.card() + look.gap() : 0;
		int nav = folded() ? 0 : Sidebar.width(font, look) + look.gap();
		UIComponent beside = page.beside(look, height - 2 * look.margin());
		if (beside != null) side = beside.horizontalSizing().get().value + look.gap();
		int main = width - 2 * look.margin() - nav - side;
		mainWidth = main;
		FlowLayout body = UIContainers.horizontalFlow(Sizing.fill(100), Sizing.fill(100));
		body.gap(look.gap());
		if (!folded()) body.child(Sidebar.build(font, look, height - 2 * look.margin(), open, this::go, this::fold));
		answer = null;
		body.child(middle(page, main, plain));
		if (beside != null) {
			body.child(beside);
		} else if (side > 0) {
			answer = AnswerView.cardFrame(look);
			body.child(answer);
		}
		fillAnswer();
		root.child(body);
		if (folded() && page.bare()) root.child(new FoldButton(open.label, this::fold).positioning(Positioning.absolute(0, 0)));
		page.refocus(root.focusHandler());
		dropdown.attach(root, width, height);
		answerChanged = false;
		fresh = true;
	}

	private FlowLayout middle(Page page, int width, boolean plain) {
		FlowLayout middle = UIContainers.verticalFlow(Sizing.fixed(width), Sizing.fill(100));
		middle.gap(look.gap());
		int room = height - 2 * look.margin();
		ViewBar bar = new ViewBar(font, this);
		page.bar(bar);
		// a page without an answer has its own row on top, the button that unfolds the sidebar goes there
		boolean inBar = plain && folded() && !bar.empty();
		if (inBar) bar.first(new FoldButton(open.label, this::fold));
		if (!look.wide() && !page.bare() && (!plain || folded() && !inBar)) {
			answer = AnswerView.stripFrame(look);
			middle.child(answer);
			room -= look.strip() + look.gap();
		}
		middle.child(page.bare() ? page.list(look, width, room) : content(page, bar, width, room));
		return middle;
	}

	private FlowLayout content(Page page, ViewBar bar, int width, int height) {
		int inner = width - 2 * look.pad();
		FlowLayout list = UIContainers.verticalFlow(Sizing.fill(100), Sizing.expand());
		list.surface(Parts.PANEL);
		list.padding(Insets.of(0, look.pad(), look.pad(), look.pad()));
		Page.Panel panel = panel(page);
		if (!look.wide() && (panel != null || details)) list.padding(Insets.of(look.pad()));
		if (!look.wide() && panel != null) {
			AnswerView.panel(list, panel, this, inner);
			return list;
		}
		if (!look.wide() && details) {
			AnswerView.columns(list, page, this, look, inner);
			return list;
		}
		if (look.wide() && page.answer() != null && !page.help().isEmpty()) bar.right(helpButton());
		int room = height;
		if (!bar.empty()) {
			list.child(bar.build(look, inner));
			room -= Parts.SQUARE + look.pad() + look.pad() / 2;
		}
		list.child(page.list(look, inner, room - look.pad()));
		return list;
	}

	private Page.Panel panel(Page page) {
		return help ? AnswerView.help(opened != null ? NavPage.SESSIONS.label : open.label, page.help(), page.helpButtons(), this::toggleHelp) : page.panel();
	}

	private void fillAnswer() {
		Page page = page();
		if (answer == null) return;
		fresh = true;
		answer.clearChildren();
		scrolls.drop(AnswerView.SCROLL);
		if (look.wide()) {
			Page.Panel panel = panel(page);
			if (panel != null) AnswerView.panel(answer, panel, this, look.card() - 2 * AnswerView.PAD);
			else AnswerView.card(answer, page, this, look, height - 2 * look.margin());
			return;
		}
		List<ButtonComponent> buttons = new ArrayList<>(page.stripButtons());
		Answer said = page.answer();
		if (said != null) {
			if (buttons.isEmpty()) buttons.add(Parts.button("Details", details, this::clickDetails));
			buttons.add(helpButton());
		}
		AnswerView.strip(answer, said, folded() ? new FoldButton(open.label, this::fold) : null, buttons, font, mainWidth, page::stripPart);
	}

	private ButtonComponent helpButton() {
		return Parts.button("?", help, this::toggleHelp);
	}

	private void toggleHelp() {
		help = !help;
		rebuild(true);
	}

	@Override
	public void showDetails() {
		if (!look.wide() && !details) toggleDetails();
	}

	// only an open session keeps it, on the other pages the list is what you come for
	private void clickDetails() {
		toggleDetails();
		if (opened != null) Surveyor.SETTINGS.change(s -> s.withScreen(s.screen().withDetails(details)));
	}

	private void toggleDetails() {
		details = !details;
		help = false;
		rebuild(true);
	}

	// only a small screen has the button that unfolds it
	private boolean folded() {
		return folded && look.folds();
	}

	private void fold() {
		folded = !folded;
		Surveyor.SETTINGS.change(s -> s.withScreen(s.screen().withFolded(folded)));
		rebuild(true);
	}

	// filled again before the next draw: a row can't swap parts of the screen while the screen draws that row
	@Override
	public void answerChanged() {
		answerChanged = true;
	}

	@Override
	public KeptScroll scroll(Sizing horizontal, Sizing vertical, FlowLayout child) {
		return scrolls.add(horizontal, vertical, child);
	}

	@Override
	public Dropdown.Open dropdown() {
		return dropdown;
	}

	@Override
	public Screen screen() {
		return this;
	}

	@Override
	public FocusHandler focus() {
		return root == null ? null : root.focusHandler();
	}

	@Override
	public Metrics look() {
		return look;
	}

	@Override
	public boolean wide() {
		return look.wide();
	}

	@Override
	public int margin() {
		return look.margin();
	}

	@Override
	public void openSession(SessionSummary session) {
		open(session.id(), null);
	}

	@Override
	public void openPickedStats() {
		stats.showPicked();
		go(NavPage.STATS);
	}

	@Override
	public void openSetting(String name) {
		settings.open(name);
		go(NavPage.SETTINGS);
	}

	private void open(long session, JournalEntry shaft) {
		page().leave();
		dropdown.close();
		opened = new SessionPage(this, data, sessions, session, open.label, this::closeSession);
		if (shaft != null) opened.show(shaft);
		details = Surveyor.SETTINGS.get().screen().details();
		help = false;
		rebuild(false);
	}

	// back to the page it was opened from
	private void closeSession() {
		if (open == NavPage.SESSIONS) sessions.show(opened.id());
		opened = null;
		details = false;
		help = false;
		rebuild(false);
	}

	@Override
	public void openShaft(JournalEntry entry) {
		data.sessions().stream().filter(s -> s.entries().contains(entry)).findFirst().ifPresent(s -> open(s.id(), entry));
	}

	private boolean busy() {
		return dropdown.isOpen() || page().busy() || typing();
	}

	private boolean typing() {
		FocusHandler focus = root == null ? null : root.focusHandler();
		UIComponent focused = focus == null ? null : focus.focused();
		return (focused instanceof TextBoxComponent || focused instanceof TextAreaComponent) && focused.root() == root;
	}

	@Override
	protected void onTick() {
		page().tick();
		if (busy()) return;
		int changes = Surveyor.MONEY.changes();
		boolean journal = data.changed();
		if (journal) data.take();
		if (!journal && changes == moneyChanges && changelog == Surveyor.CHANGELOG.current() && !page().stale()) return;
		moneyChanges = changes;
		rebuild(true);
	}

	@Override
	protected boolean onKey(KeyEvent key) {
		if (key.isEscape() && stepBack()) return true;
		return page().key(key) || super.onKey(key);
	}

	private boolean stepBack() {
		if (dropdown.close()) return true;
		if (help) {
			toggleHelp();
			return true;
		}
		if (page().stepBack()) return true;
		if (details) toggleDetails();
		else if (opened != null) closeSession();
		else return false;
		return true;
	}

	@Override
	protected void onDraw(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		if (answerChanged) {
			answerChanged = false;
			fillAnswer();
		}
		super.onDraw(graphics, mouseX, mouseY, delta);
		if (fresh) {
			fresh = false;
			rehome(root);
		}
	}

	private static void rehome(ParentUIComponent parent) {
		for (UIComponent child : parent.children()) {
			if (child instanceof TextBoxComponent box && !box.isFocused()) ScreenParts.rehome(box);
			else if (child instanceof ParentUIComponent inner) rehome(inner);
		}
	}

	@Override
	protected boolean onClick(MouseButtonEvent click, boolean doubled) {
		return dropdown.click(click.x(), click.y()) || page().click(click) || super.onClick(click, doubled);
	}

	@Override
	protected boolean onDrag(MouseButtonEvent drag, double dx, double dy) {
		return page().drag(drag) || super.onDrag(drag, dx, dy);
	}

	@Override
	protected boolean onRelease(MouseButtonEvent release) {
		return page().release(release) || super.onRelease(release);
	}

	@Override
	protected boolean onScroll(double mouseX, double mouseY, double scrollX, double scrollY) {
		dropdown.scroll(mouseX, mouseY);
		return super.onScroll(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	protected void onRemoved() {
		page().leave();
	}
}
