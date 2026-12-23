package dev.skysurveyor.screen;

import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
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

	// what the mouse points at changed, so the answer is about something else now
	default void answerChanged() {
	}

	default boolean wide() {
		return true;
	}

	default int margin() {
		return ScreenParts.PADDING;
	}
}
