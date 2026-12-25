package dev.skysurveyor.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NavPageTest {
	@Test
	void everyPageButTheHotmPlannerIsInTheSidebar() {
		for (NavPage page : NavPage.values()) {
			assertEquals(page != NavPage.HOTM, NavPage.GROUPS.stream().anyMatch(g -> g.pages().contains(page)), page.label);
		}
	}
}
