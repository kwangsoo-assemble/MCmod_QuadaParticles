/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import kr.asmbl.quadaparticles.core.sim.Crowd;
import kr.asmbl.quadaparticles.core.sim.Shift;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.junit.jupiter.api.Test;

class CrowdTest {
	private static final String APART = "\"react\":{\"apart\":0.4}";

	private final TestWorld world = new TestWorld();
	private final Crowd crowd = new Crowd();

	private SimParticle born(String quada, long seed, double x, double y, double xd) {
		SimParticle p = TestWorld.particle(quada, x, y, xd, 0);
		p.birth(seed, this.world, true);
		return p;
	}

	private void ticks(List<SimParticle> all, int count) {
		for (int i = 0; i < count; i++) {
			all.forEach(this.crowd::join);
			this.crowd.meet();
			all.forEach(each -> each.tick(this.world, this.world, true));
		}
	}

	private static double far(SimParticle a, SimParticle b) {
		double[] x = TestWorld.at(a);
		double[] y = TestWorld.at(b);
		return Math.sqrt((x[0] - y[0]) * (x[0] - y[0]) + (x[1] - y[1]) * (x[1] - y[1]) + (x[2] - y[2]) * (x[2] - y[2]));
	}

	@Test
	void twoSettleAtTheirDistanceAndStay() {
		SimParticle a = born(APART, 1, 0, 5, 0);
		SimParticle b = born(APART, 2, 0.1, 5, 0);
		ticks(List.of(a, b), 40);
		assertEquals(0.38, far(a, b), 0.01);
		ticks(List.of(a, b), 40);
		assertEquals(0.38, far(a, b), 0.01);
		assertEquals(0, a.get(Var.XD));
		// 반씩 비켜났다
		assertEquals(0.05, (a.get(Var.X) + b.get(Var.X)) / 2, 1.0E-9);
	}

	@Test
	void farOrUnwillingOnesAreLeftAlone() {
		SimParticle a = born(APART, 1, 0, 5, 0);
		SimParticle far = born(APART, 2, 0.5, 5, 0);
		SimParticle calm = born("\"react\":{\"apart\":0}", 3, 0.1, 5, 0);
		ticks(List.of(a, far, calm), 10);
		assertEquals(0, a.get(Var.X));
		assertEquals(0.5, far.get(Var.X));
		assertEquals(0.1, calm.get(Var.X));
	}

	@Test
	void oneRunningIntoAnotherHandsOverItsSpeed() {
		SimParticle runner = born(APART, 1, -1, 5, 0.1);
		SimParticle sitter = born(APART, 2, 0, 5, 0);
		ticks(List.of(runner, sitter), 30);
		assertTrue(sitter.get(Var.XD) > 0.01 && runner.get(Var.X) < sitter.get(Var.X) - 0.3);
	}

	@Test
	void aHeapAtOnePointSpreadsWithoutFlyingOff() {
		List<SimParticle> heap = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			heap.add(born(APART, i, 0, 50, 0));
		}
		ticks(heap, 100);
		double widest = heap.stream().mapToDouble(p -> Math.hypot(Math.hypot(p.get(Var.X), p.get(Var.Y) - 50), p.get(Var.Z))).max().orElseThrow();
		assertTrue(widest > 0.8 && widest < 3, "너비 " + widest);
		double nearest = 9;
		for (int i = 1; i < heap.size(); i++) {
			for (int j = 0; j < i; j++) {
				nearest = Math.min(nearest, far(heap.get(i), heap.get(j)));
			}
		}
		assertTrue(nearest > 0.15, "가장 가까운 둘 " + nearest);
	}

	@Test
	void theOrderDoesNotMatter() {
		List<SimParticle> one = new ArrayList<>();
		List<SimParticle> other = new ArrayList<>();
		Random random = new Random(3);
		for (int i = 0; i < 40; i++) {
			double x = random.nextDouble();
			double y = 5 + random.nextDouble();
			one.add(born(APART, i, x, y, 0));
			other.add(born(APART, i, x, y, 0));
		}
		List<SimParticle> shuffled = new ArrayList<>(other);
		Collections.shuffle(shuffled, random);
		ticks(one, 20);
		ticks(shuffled, 20);
		for (int i = 0; i < one.size(); i++) {
			assertArrayEquals(TestWorld.at(one.get(i)), TestWorld.at(other.get(i)), 1.0E-9);
		}
	}

	@Test
	void wallsStillHold() {
		this.world.boxes.add(new double[] {0.2, 0, -5, 3, 9, 5});
		SimParticle a = born(APART, 1, 0, 5, 0);
		SimParticle b = born(APART, 2, 0.08, 5, 0);
		ticks(List.of(a, b), 40);
		assertTrue(b.get(Var.X) <= 0.1 + 1.0E-6, "벽을 뚫었다 " + b.get(Var.X));
		assertEquals(0.38, far(a, b), 0.02);
	}

	@Test
	void sittingOnesWakeWhenPushed() {
		SimParticle a = born("\"tick\":{\"gravity\":1}," + APART, 1, 0, 0.3, 0);
		ticks(List.of(a), 40);
		double before = a.get(Var.X);
		SimParticle b = born("\"tick\":{\"gravity\":1}," + APART, 2, 0.1, 0.1, 0);
		ticks(List.of(a, b), 40);
		assertTrue(a.get(Var.X) < before - 0.05);
	}

	@Test
	void whatIsCarriedMeetsWhereItReallyIs() {
		SimParticle a = born(APART, 1, 100, 5, 0);
		a.carry(new Shift(-100, 0, 0), true);
		SimParticle b = born(APART, 2, 0.1, 5, 0);
		ticks(List.of(a, b), 20);
		assertTrue(a.get(Var.X) < 100 && b.get(Var.X) > 0.1);
	}

	@Test
	void thoseWhoComeAfterTheHouseIsFullStayOut() {
		List<SimParticle> many = new ArrayList<>();
		Random random = new Random(5);
		for (int i = 0; i < Crowd.ROOM + 100; i++) {
			many.add(born("\"react\":{\"apart\":0.25}", i, random.nextDouble(), 50 + random.nextDouble(), 0));
		}
		double[] first = TestWorld.at(many.getFirst());
		double[] last = TestWorld.at(many.getLast());
		ticks(many, 3);
		assertTrue(TestWorld.at(many.getFirst())[0] != first[0]);
		assertArrayEquals(last, TestWorld.at(many.getLast()));
	}
}
