package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.gui.screens.Screen;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;

// what a page needs from the screen it's on
interface PageHost {
	void rebuild(boolean keepScroll);

	KeptScroll scroll(Sizing horizontal, Sizing vertical, FlowLayout child);

	Dropdown.Open dropdown();

	Screen screen();

	void openSession(SessionSummary session);

	void openShaft(JournalEntry entry);

	// Stats on just the picked sessions
	default void openPickedStats() {
	}

	// what the mouse points at changed, so the answer is about something else now
	default void answerChanged() {
	}

	// on a narrow screen: what's under the answer takes the list's place
	default void showDetails() {
	}

	default FocusHandler focus() {
		return null;
	}

	default Metrics look() {
		return null;
	}

	default boolean wide() {
		return true;
	}

	default int margin() {
		return ScreenParts.PADDING;
	}
}
