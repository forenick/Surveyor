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
		assertEquals("toggle", layout.hit(box.x() + 1, box.y() + 1));
		assertEquals("npc", layout.hit(layout.npc().x(), layout.npc().y()));
		assertEquals("offer", layout.hit(layout.offer().x() + 33, layout.offer().y() + 15));
		assertTrue(layout.npc().x() + layout.npc().w() < layout.offer().x());
		assertEquals("", layout.hit(box.x() + 100, box.y() + 100));
	}

	@Test
	void openIsAFullWidthButtonUnderTheRows() {
		PanelLayout plain = at(960, 540, false);
		PanelLayout layout = PanelLayout.of(392, 159, CHEST_W, CHEST_H, 960, false, 26, 34, true, false);
		PanelLayout.Box go = layout.go();
		assertNull(plain.go());
		assertEquals(new PanelLayout.Box(571 + 6, 159 + 222 - 5 - 20, 216 - 12, 20), go);
		assertTrue(layout.nextY() + PanelLayout.FOOT <= go.y());
		assertEquals("go", layout.hit(go.x() + 1, go.y() + 1));
		assertEquals(7, layout.rows());
		assertEquals(0, layout.row(go.x(), layout.rowsY()));
		assertEquals(6, layout.row(go.x(), layout.rowsY() + 7 * PanelLayout.ROW - 1));
		assertEquals(-1, layout.row(go.x(), layout.rowsY() + 7 * PanelLayout.ROW));
		assertEquals(-1, layout.row(go.x(), layout.rowsY() - 1));
	}

	@Test
	void aloneOpenIsWhereTheMouseIs() {
		for (int[] screen : new int[][] {{960, 540}, {640, 360}, {480, 270}, {320, 240}}) {
			for (int rows = 1; rows < 12; rows++) {
				PanelLayout layout = PanelLayout.alone(screen[0], screen[1], 26, 34, rows);
				PanelLayout.Box box = layout.panel();
				assertTrue(box.y() >= 0 && box.y() + box.h() <= screen[1], screen[1] + " " + rows);
				assertTrue(layout.rows() >= Math.min(rows, 5), screen[1] + " " + rows + ": " + layout.rows());
				assertEquals("go", layout.hit(screen[0] / 2.0, screen[1] / 2.0), screen[1] + " " + rows);
				assertEquals(0, layout.row(screen[0] / 2.0, layout.rowsY()));
			}
		}
	}

	@Test
	void smallHoldsOneLine() {
		PanelLayout layout = PanelLayout.of(392, 159, CHEST_W, CHEST_H, 960, false, 26, 34, false, true);
		assertEquals(layout.rowsY() + PanelLayout.ROW + PanelLayout.PAD_Y, layout.panel().y() + layout.panel().h());
	}

	@Test
	void closedIsOnlyTheButton() {
		PanelLayout layout = at(960, 540, true);
		assertEquals(new PanelLayout.Box(392 + 176 + 3, 159, 20, 20), layout.panel());
		assertEquals(at(960, 540, false).toggle(), layout.panel());
		assertEquals("toggle", layout.hit(layout.panel().x() + 19, layout.panel().y() + 19));
		assertNull(layout.hit(layout.panel().x() + 20, layout.panel().y()));
		assertNull(layout.hit(layout.npc().x(), layout.npc().y()));
		PanelLayout left = PanelLayout.of(600, 10, CHEST_W, CHEST_H, 800, true, 26, 34);
		assertEquals(new PanelLayout.Box(600 - 3 - 20, 10, 20, 20), left.panel());
	}
}
