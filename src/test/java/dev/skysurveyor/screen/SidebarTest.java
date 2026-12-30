package dev.skysurveyor.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SidebarTest {
	@Test
	void everyButtonFitsInTheLowestWindow() {
		for (int width : new int[] { 320, 640, 960 }) {
			for (int height = 240; height <= 540; height++) {
				Metrics look = Metrics.of(width, height);
				int room = height - 2 * look.margin();
				int title = Sidebar.titles(look, room) ? Sidebar.TITLE : 0;
				assertTrue(Sidebar.tall(look, title) <= room, width + " x " + height);
			}
		}
	}

	@Test
	void groupTitlesOnlyGoWhereTheyDoNotFit() {
		assertTrue(titles(960, 540));
		assertTrue(titles(640, 360));
		assertTrue(titles(480, 270));
		assertFalse(titles(426, 240));
	}

	private static boolean titles(int width, int height) {
		Metrics look = Metrics.of(width, height);
		return Sidebar.titles(look, height - 2 * look.margin());
	}
}
