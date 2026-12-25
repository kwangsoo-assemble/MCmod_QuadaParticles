/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.sim.Spot;
import kr.asmbl.quadaparticles.core.spec.AutoBook;
import kr.asmbl.quadaparticles.core.spec.AutoRule;
import kr.asmbl.quadaparticles.core.spec.AutoRule.At;
import kr.asmbl.quadaparticles.core.spec.AutoRule.From;
import org.junit.jupiter.api.Test;

class AutoTest {
	private static final double[] BOX = {0, 0, 0, 1, 2, 1};

	private static AutoRule read(String json) {
		AutoBook book = AutoBook.read(Map.of("test:a", json));
		assertEquals(Map.of(), book.problems());
		return book.rules().get("test:a");
	}

	private static List<String> problems(String json) {
		AutoBook book = AutoBook.read(Map.of("test:a", json));
		assertEquals(Map.of(), book.rules());
		return book.problems().get("test:a");
	}

	@Test
	void readsEachSource() {
		AutoRule block = read("{\"block\":\"#minecraft:campfires[lit=true]\",\"particle\":\"flame\",\"chance\":0.3}");
		assertEquals(From.BLOCK, block.from());
		assertEquals("#minecraft:campfires[lit=true]", block.what());
		assertEquals("minecraft:flame", block.particle());
		assertEquals(At.SURFACE, block.at());
		assertEquals(1, block.count());
		assertTrue(block.covers(1000, 0, 1000));

		assertEquals(At.TOP, read("{\"entity\":\"minecraft:pig\",\"particle\":\"a:b\",\"chance\":1,\"at\":\"top\"}").at());
		assertEquals(5, read("{\"entity\":\"a\",\"particle\":\"a:b\",\"chance\":1,\"count\":5}").count());
		assertEquals(From.ITEM, read("{\"item\":\"content:wand\",\"particle\":\"a:b\",\"chance\":1}").from());
		assertEquals(From.BIOME, read("{\"biome\":\"minecraft:plains\",\"particle\":\"a:b\",\"chance\":0.01}").from());
	}

	@Test
	void areaAloneMeansTheAirInside() {
		AutoRule rule = read("{\"area\":[10,0,-5,0,5,5],\"particle\":\"a:b\",\"chance\":0.01}");
		assertEquals(From.BIOME, rule.from());
		assertEquals("", rule.what());
		assertTrue(rule.covers(0, 0, 5.5) && rule.covers(10.9, 5, -5) && !rule.covers(11, 1, 0) && !rule.covers(5, 6, 0) && !rule.covers(-0.1, 1, 0));
	}

	@Test
	void tellsEverythingWrongAtOnce() {
		List<String> found = problems("{\"block\":\"a\",\"entity\":\"b\",\"particle\":\"\",\"chance\":0,\"at\":\"left\",\"area\":[1,2],\"count\":0,\"speed\":3}");
		assertEquals(7, found.size(), found.toString());
		assertEquals(1, problems("{\"particle\":\"a:b\",\"chance\":1}").size());
		assertEquals(1, problems("{\"biome\":\"plains\",\"particle\":\"a:b\",\"chance\":1,\"at\":\"top\"}").size());
		assertEquals(1, problems("{\"block\":\"a\",\"particle\":\"a:b\"}").size());
		assertEquals(1, problems("[1]").stream().filter(line -> line.contains("묶음")).count());
		assertEquals(1, problems("{").size());
	}

	@Test
	void surfacePicksOpenFacesByTheirSize() {
		Rng rng = new Rng(1);
		int[] hits = new int[6];
		for (int i = 0; i < 6000; i++) {
			hits[faceOf(Spot.pick(BOX, At.SURFACE, face -> face != 3, rng))]++;
		}
		// 옆면은 2, 바닥은 1 — 위는 막혔다
		assertEquals(0, hits[3]);
		assertEquals(6000 / 9.0, hits[2], 120);
		for (int side : new int[] {0, 1, 4, 5}) {
			assertEquals(6000 * 2 / 9.0, hits[side], 150);
		}
	}

	private static int faceOf(double[] spot) {
		assertNotNull(spot);
		for (int axis = 0; axis < 3; axis++) {
			if (spot[axis] < BOX[axis]) {
				return axis * 2;
			}
			if (spot[axis] > BOX[axis + 3]) {
				return axis * 2 + 1;
			}
		}
		throw new AssertionError("면 밖이 아니다");
	}

	@Test
	void hiddenFacesGiveNothing() {
		Rng rng = new Rng(1);
		assertNull(Spot.pick(BOX, At.SURFACE, face -> false, rng));
		assertNull(Spot.pick(BOX, At.TOP, face -> face != 3, rng));
		assertEquals(2.0625, Spot.pick(BOX, At.TOP, face -> true, rng)[1]);
		assertEquals(-0.0625, Spot.pick(BOX, At.BOTTOM, face -> true, rng)[1]);
		double[] inside = Spot.pick(BOX, At.INSIDE, face -> false, rng);
		assertTrue(inside[1] >= 0 && inside[1] < 2);
	}

	@Test
	void pointsHaveASurfaceToo() {
		double[] point = {3, 4, 5, 3, 4, 5};
		double[] spot = Spot.pick(point, At.SURFACE, face -> true, new Rng(7));
		assertArrayEquals(new double[] {3, 4, 5}, spot, 0.0626);
	}
}
