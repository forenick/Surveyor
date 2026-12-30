package dev.skysurveyor.screen;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.UIComponent;
import io.wispforest.owo.ui.util.FocusHandler;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// one page of SurveyorScreen: a bar, a list and an answer
interface Page {
	record Help(String title, String text) {
	}

	// what opens takes the answer's place, or the list's on a narrow screen
	record Panel(String title, String side, Consumer<FlowLayout> body, List<ButtonComponent> buttons, IntFunction<List<FlowLayout>> parts) {
		Panel(String title, String side, Consumer<FlowLayout> body, List<ButtonComponent> buttons) {
			this(title, side, body, buttons, null);
		}

		// parts are asked for with their width, and go next to each other when there's room
		static Panel of(String title, String side, IntFunction<List<FlowLayout>> parts, List<ButtonComponent> buttons) {
			return new Panel(title, side, null, buttons, parts);
		}
	}

	// the screen is about to be built again: save what was typed, take new numbers and let go of what is gone
	default void beforeBuild() {
	}

	Answer answer();

	// in front of the answer's title on a wide screen, null = none
	default Component titleBadge() {
		return null;
	}

	default void bar(ViewBar bar) {
	}

	UIComponent list(Metrics look, int width, int height);

	// the parts under the answer. on a narrow screen they're behind Details
	List<FlowLayout> details(Metrics look, int width);

	// fills the room left over the buttons of a wide screen's answer. null leaves it empty
	default UIComponent foot(int width, int room) {
		return null;
	}

	// stands right of the list without a panel around it, for a page without an answer
	default UIComponent beside(Metrics look, int height) {
		return null;
	}

	// behind Details, at most this many next to each other
	default int detailColumns() {
		return 3;
	}

	default List<ButtonComponent> buttons() {
		return List.of();
	}

	// on a narrow screen, in place of Details
	default List<ButtonComponent> stripButtons() {
		return List.of();
	}

	// beside the answer on a narrow screen, when there's room for it
	default UIComponent stripPart(int room) {
		return null;
	}

	default Panel panel() {
		return null;
	}

	List<Help> help();

	// beside Done
	default List<ButtonComponent> helpButtons() {
		return List.of();
	}

	// no panel around the list: the page draws its own, wherever it wants them
	default boolean bare() {
		return false;
	}

	default boolean stepBack() {
		return false;
	}

	default boolean key(KeyEvent key) {
		return false;
	}

	// comes before the click reaches a part of the page
	default boolean click(MouseButtonEvent click) {
		return false;
	}

	default boolean drag(MouseButtonEvent drag) {
		return false;
	}

	default boolean release(MouseButtonEvent release) {
		return false;
	}

	default void tick() {
	}

	// true when what it shows has changed since it was built
	default boolean stale() {
		return false;
	}

	default boolean busy() {
		return false;
	}

	default void refocus(FocusHandler focus) {
	}

	// another page opens or the screen closes: save what was typed
	default void leave() {
	}
}
