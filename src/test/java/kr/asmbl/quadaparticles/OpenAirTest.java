/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import kr.asmbl.quadaparticles.core.sim.OpenAir;
import org.junit.jupiter.api.Test;

class OpenAirTest {
	private final Set<List<Integer>> blocks = new HashSet<>();
	/** 제 칸을 넘는 것 — blocks 에도 있다 */
	private final Set<List<Integer>> fences = new HashSet<>();
	private int asked;
	private final OpenAir air = new OpenAir(new OpenAir.Cells() {
		@Override
		public boolean isEmpty(int x, int y, int z) {
			OpenAirTest.this.asked++;
			return !OpenAirTest.this.blocks.contains(List.of(x, y, z));
		}

		@Override
		public boolean reachesOut(int x, int y, int z) {
			return OpenAirTest.this.fences.contains(List.of(x, y, z));
		}
	});

	/** 바닐라 BlockCollisions 가 훑는 대로 — 걸친 칸은 무엇이든, 한 칸 더 바깥은 제 칸을 넘는 것만 */
	private boolean isClear(double x, double y, double z, double half, double height, double[] move) {
		return isClear(this.blocks, 0, x, y, z, half, height, move) && isClear(this.fences, 1, x, y, z, half, height, move);
	}

	private static boolean isClear(Set<List<Integer>> blocks, int more, double x, double y, double z, double half, double height, double[] move) {
		int[] from = new int[3];
		int[] to = new int[3];
		double[] low = {x - half, y, z - half};
		double[] high = {x + half, y + height, z + half};
		for (int i = 0; i < 3; i++) {
			from[i] = (int) Math.floor(low[i] + Math.min(move[i], 0) - 1.0E-7) - more;
			to[i] = (int) Math.floor(high[i] + Math.max(move[i], 0) + 1.0E-7) + more;
		}
		return blocks.stream().noneMatch(b -> {
			for (int i = 0; i < 3; i++) {
				if (b.get(i) < from[i] || b.get(i) > to[i]) {
					return false;
				}
			}
			return true;
		});
	}

	@Test
	void saysOpenExactlyWhenTheGameWouldFindNothing() {
		Random random = new Random(7);
		int open = 0;
		int rounds = 200_000;
		for (int i = 0; i < rounds; i++) {
			if (i % 500 == 0) {
				this.blocks.clear();
				this.fences.clear();
				for (int n = 0; n < 1500; n++) {
					List<Integer> cell = List.of(random.nextInt(-12, 12), random.nextInt(-12, 12), random.nextInt(-12, 12));
					this.blocks.add(cell);
					if (n < 60) {
						this.fences.add(cell);
					}
				}
				this.air.forget();
			}
			// 칸 경계에 딱 걸치는 자리도 섞는다
			double x = random.nextInt(4) == 0 ? random.nextInt(-12, 12) : random.nextDouble(-12, 12);
			double y = random.nextInt(4) == 0 ? random.nextInt(-12, 12) : random.nextDouble(-12, 12);
			double z = random.nextDouble(-12, 12);
			double half = random.nextDouble(0, 0.4);
			double height = random.nextDouble(0, 0.8);
			double[] move = {random.nextDouble(-0.2, 0.2), random.nextDouble(-0.2, 0.2), random.nextDouble(-0.2, 0.2)};
			boolean said = this.air.isAlong(x, y, z, half, height, move);
			assertEquals(isClear(x, y, z, half, height, move), said, () -> x + " " + y + " " + z);
			open += said ? 1 : 0;
		}
		assertTrue(open > rounds / 10 && open < rounds * 9 / 10, "한쪽으로만 쏠린 시험 " + open);
	}

	@Test
	void looksOnceUntilForgotten() {
		double[] still = {0, 0, 0};
		assertTrue(this.air.isAlong(0.5, 0.5, 0.5, 0.1, 0.1, still));
		int once = this.asked;
		assertTrue(this.air.isAlong(0.6, 0.4, 0.5, 0.1, 0.1, still));
		assertEquals(once, this.asked);

		this.blocks.add(List.of(0, 0, 0));
		this.air.forget();
		assertFalse(this.air.isAlong(0.5, 0.5, 0.5, 0.1, 0.1, still));
	}

	@Test
	void mindsTheGroundBelowOnlyWhenItReachesUp() {
		double[] still = {0, 0, 0};
		this.blocks.add(List.of(0, -1, 0));
		assertTrue(this.air.isAlong(0.5, 0.3, 0.5, 0.1, 0.1, still));
		assertFalse(this.air.isAlong(0.5, 0, 0.5, 0.1, 0.1, still), "딱 얹힌 것");

		this.fences.add(List.of(0, -1, 0));
		this.air.forget();
		assertFalse(this.air.isAlong(0.5, 0.3, 0.5, 0.1, 0.1, still));
	}

	@Test
	void doesNotWeighBigBoxes() {
		assertFalse(this.air.isAlong(0, 0, 0, 5, 5, new double[3]));
		assertEquals(0, this.asked);
	}
}
