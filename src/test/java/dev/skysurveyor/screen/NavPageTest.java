package dev.skysurveyor.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NavPageTest {
	@Test
	void everyPageIsInTheSidebar() {
		for (NavPage page : NavPage.values()) {
			assertEquals(page != NavPage.LOCKER, NavPage.GROUPS.stream().anyMatch(g -> g.pages().contains(page)), page.label);
		}
	}
}
