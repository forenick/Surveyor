package dev.skysurveyor.sell;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PanelLayoutTest {
	private static final int CHEST_W = 176;
	private static final int CHEST_H = 222;

	private static PanelLayout at(int screenW, int screenH, boolean folded) {
		return PanelLayout.of((screenW - CHEST_W) / 2, (screenH - CHEST_H) / 2, CHEST_W, CHEST_H, screenW, folded, 26, 34);
	}

	@Test
	void wideBesideTheChestAtScaleTwo() {
		PanelLayout layout = at(960, 540, false);
		assertEquals(new PanelLayout.Box(392 + 176 + 3, 159, 216, 222), layout.panel());
		assertFalse(layout.narrow());
		assertEquals(8, layout.rows());
	}

	@Test
	void narrowAtScaleFour() {
		PanelLayout layout = at(480, 270, false);
		assertEquals(new PanelLayout.Box(152 + 176 + 3, 24, 144, 222), layout.panel());
		assertTrue(layout.narrow());
	}

	@Test
	void leftWhenTheRightIsTooNarrow() {
		PanelLayout layout = PanelLayout.of(600, 10, CHEST_W, CHEST_H, 800, false, 26, 34);
		assertEquals(new PanelLayout.Box(600 - 3 - 216, 10, 216, 222), layout.panel());
		assertNull(PanelLayout.of(40, 10, CHEST_W, CHEST_H, 300, false, 26, 34));
	}

	@Test
	void hitIsExactlyThePanel() {
		PanelLayout layout = at(960, 540, false);
		PanelLayout.Box box = layout.panel();
		assertTrue(layout.contains(box.x(), box.y()));
		assertTrue(layout.contains(box.x() + box.w() - 0.01, box.y() + box.h() - 0.01));
		assertFalse(layout.contains(box.x() - 0.01, box.y()));
		assertFalse(layout.contains(box.x(), box.y() - 0.01));
		assertFalse(layout.contains(box.x() + box.w(), box.y()));
		assertFalse(layout.contains(box.x(), box.y() + box.h()));
		assertFalse(layout.contains(box.x() - 3, box.y() + 50));
		assertNull(layout.hit(box.x() + box.w(), box.y()));
		assertEquals("fold", layout.hit(box.x() + 1, box.y() + 1));
		assertEquals("npc", layout.hit(layout.npc().x(), layout.npc().y()));
		assertEquals("offer", layout.hit(layout.offer().x() + 33, layout.offer().y() + 13));
		assertEquals("", layout.hit(box.x() + 100, box.y() + 100));
	}

	@Test
	void openIsAFullWidthButtonUnderTheRows() {
		PanelLayout plain = at(960, 540, false);
		PanelLayout layout = PanelLayout.of(392, 159, CHEST_W, CHEST_H, 960, false, 26, 34, true);
		PanelLayout.Box go = layout.go();
		assertNull(plain.go());
		assertEquals(new PanelLayout.Box(571 + 5, 159 + 222 - 4 - 20, 216 - 10, 20), go);
		assertTrue(layout.footY() + PanelLayout.FOOT <= go.y());
		assertEquals("go", layout.hit(go.x() + 1, go.y() + 1));
		assertEquals(7, layout.rows());
		assertEquals(0, layout.row(go.x(), layout.rowsY()));
		assertEquals(6, layout.row(go.x(), layout.rowsY() + 7 * PanelLayout.ROW - 1));
		assertEquals(-1, layout.row(go.x(), layout.rowsY() + 7 * PanelLayout.ROW));
		assertEquals(-1, layout.row(go.x(), layout.rowsY() - 1));
	}

	@Test
	void foldedIsOneLine() {
		PanelLayout layout = at(960, 540, true);
		assertEquals(24, layout.panel().h());
		assertEquals(0, layout.rows());
		assertFalse(layout.contains(layout.panel().x() + 5, layout.panel().y() + 30));
		assertEquals("", layout.hit(layout.npc().x(), layout.panel().y() + 23));
	}
}
