/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import kr.asmbl.quadaparticles.core.sim.Passer;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.junit.jupiter.api.Test;

class TouchTest {
	private static final String FALLS = "\"tick\":{\"gravity\":1},";
	private static final double[] WALL = {2, 0, -5, 3, 10, 5};

	private final TestWorld world = new TestWorld();

	@Test
	void bouncesLowerEachTimeAndThenRests() {
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"block\":\"bounce\",\"strength\":0.6}", 0, 3, 0.05, 0);
		List<Double> tops = new ArrayList<>();
		boolean rising = false;
		int touches = 0;
		for (int i = 0; i < 300; i++) {
			this.world.ticks(p, 1);
			touches += (int) p.get(Var.TOUCHED);
			if (rising && p.get(Var.YD) <= 0) {
				tops.add(p.get(Var.Y));
			}
			rising = p.get(Var.YD) > 0;
		}
		assertTrue(tops.size() >= 3 && tops.size() < 12, tops.toString());
		for (int i = 1; i < tops.size(); i++) {
			assertTrue(tops.get(i) < tops.get(i - 1), tops.toString());
		}
		assertTrue(touches >= tops.size() && touches <= tops.size() + 2, touches + " " + tops);
		assertEquals(0.1, p.get(Var.Y), 1.0E-6);
		assertEquals(1, p.get(Var.ON_GROUND));
		assertEquals(0, p.get(Var.XD));
	}

	@Test
	void restingParticlesAlmostNeverAskTheWorld() {
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"block\":\"slide\"}", 0, 1, 0, 0);
		this.world.ticks(p, 50);
		this.world.asked = 0;
		this.world.ticks(p, 100);
		assertEquals(10, this.world.asked);

		// 발밑이 없어지면 다시 떨어진다
		this.world.boxes.clear();
		this.world.ticks(p, 20);
		assertTrue(p.get(Var.Y) < -0.5);
	}

	@Test
	void wakesWhenPushed() {
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"block\":\"slide\"},\"rules\":[{\"when\":\"age == 50\",\"do\":[{\"set\":{\"yd\":0.5}}]}]", 0, 1, 0, 0);
		this.world.ticks(p, 49);
		assertEquals(0.1, p.get(Var.Y), 1.0E-6);
		this.world.ticks(p, 4);
		assertTrue(p.get(Var.Y) > 1);
	}

	@Test
	void sticksToTheWallAndFallsWhenItIsGone() {
		this.world.boxes.add(WALL);
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"block\":\"stick\"}", 0, 5, 0.5, 0);
		this.world.ticks(p, 10);
		double[] stuck = TestWorld.at(p);
		assertEquals(1.9, stuck[0], 1.0E-6);
		this.world.ticks(p, 60);
		assertArrayEquals(stuck, TestWorld.at(p));
		assertEquals(0, p.get(Var.TOUCHED));

		this.world.boxes.remove(WALL);
		this.world.ticks(p, 30);
		assertTrue(p.get(Var.Y) < stuck[1] - 1);
	}

	@Test
	void bouncesOffWallsSideways() {
		this.world.boxes.add(WALL);
		SimParticle p = this.world.born("\"tick\":{\"friction\":1},\"touch\":{\"block\":\"bounce\",\"strength\":1}", 0, 5, 0.3, 0.1);
		this.world.ticks(p, 8);
		assertEquals(-0.3, p.get(Var.XD), 1.0E-9);
		assertEquals(0.1, p.get(Var.YD), 1.0E-9);
	}

	@Test
	void removeStillRunsTheRules() {
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"block\":\"remove\"},\"rules\":[{\"when\":\"touched\",\"do\":[{\"sound\":{\"id\":\"a\"}}]}]", 0, 1, 0, 0);
		this.world.ticks(p, 40);
		assertTrue(p.isDead());
		assertEquals(List.of("a 1.0 1.0"), this.world.sounds);
	}

	@Test
	void ignoresBlocksWhenTold() {
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"block\":\"none\"}", 0, 1, 0, 0);
		this.world.ticks(p, 40);
		assertTrue(p.get(Var.Y) < -5);
		assertEquals(0, this.world.asked);
	}

	@Test
	void ignoresBlocksFarFromTheCamera() {
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"block\":\"slide\"}", 90, 1, 0, 0);
		this.world.ticks(p, 40);
		assertTrue(p.get(Var.Y) < -5);
	}

	@Test
	void bodyDecidesWhereItStops() {
		SimParticle tall = this.world.born(FALLS + "\"body\":{\"width\":0.5,\"height\":2}", 0, 5, 0, 0);
		this.world.ticks(tall, 60);
		assertEquals(1, tall.get(Var.Y), 1.0E-6);

		SimParticle feet = this.world.born(FALLS + "\"body\":{\"width\":0.5,\"height\":2,\"center\":false}", 0, 5, 0, 0);
		this.world.ticks(feet, 60);
		assertEquals(0, feet.get(Var.Y), 1.0E-6);
	}

	@Test
	void isBornOutsideTheFloor() {
		SimParticle p = this.world.born(FALLS + "\"body\":{\"width\":1,\"height\":1}", 0, 0.05, 0, 0);
		assertEquals(0.5, p.get(Var.Y), 1.0E-6);
		this.world.ticks(p, 30);
		assertEquals(0.5, p.get(Var.Y), 1.0E-6);
	}

	@Test
	void growingBodyIsPushedOut() {
		SimParticle p = this.world.born("\"tick\":{\"gravity\":1},\"body\":{\"width\":0.2,\"height\":\"0.2 + age / 100\"}", 0, 1, 0, 0);
		this.world.ticks(p, 100);
		assertEquals(0.6, p.get(Var.Y), 0.02);
	}

	@Test
	void floatsOnWaterWithoutShaking() {
		this.world.waterTop = 4;
		this.world.flow = new double[] {1, 0};
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"water\":\"float\"}", 0, 5, 0, 0);
		this.world.ticks(p, 150);
		double low = Double.MAX_VALUE;
		double high = -Double.MAX_VALUE;
		double x = p.get(Var.X);
		for (int i = 0; i < 60; i++) {
			this.world.ticks(p, 1);
			low = Math.min(low, p.get(Var.Y));
			high = Math.max(high, p.get(Var.Y));
		}
		assertEquals(4, low, 0.05);
		assertTrue(high - low < 0.005, low + " ~ " + high);
		assertTrue(p.get(Var.X) - x > 1);
	}

	@Test
	void waterRemoves() {
		this.world.waterTop = 4;
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"water\":\"remove\"}", 0, 5, 0, 0);
		this.world.ticks(p, 40);
		assertTrue(p.isDead());
		assertTrue(p.get(Var.Y) > 3);
	}

	@Test
	void bouncesOffAnEntity() {
		this.world.passers.add(new Passer(new double[] {1, 4, -0.5, 1.6, 6, 0.5}, 0, 0, 0));
		String bounce = "\"tick\":{\"friction\":1},\"touch\":{\"entity\":\"bounce\",\"strength\":0.5}";
		SimParticle p = this.world.born(bounce, 0, 5, 0.3, 0);
		this.world.ticks(p, 5);
		assertEquals(-0.15, p.get(Var.XD), 1.0E-9);

		SimParticle through = this.world.born("\"tick\":{\"friction\":1}", 0, 5, 0.3, 0);
		this.world.ticks(through, 10);
		assertEquals(3, through.get(Var.X), 1.0E-9);
	}

	@Test
	void restingParticlesAreTakenByAnEntity() {
		SimParticle p = this.world.born(FALLS + "\"touch\":{\"entity\":\"remove\"},\"rules\":[{\"when\":\"touched\",\"do\":[{\"sound\":{\"id\":\"pop\"}}]}]", 0, 1, 0, 0);
		this.world.ticks(p, 50);
		assertFalse(p.isDead());
		this.world.sounds.clear();
		this.world.passers.add(new Passer(new double[] {-0.3, 0, -0.3, 0.3, 1.8, 0.3}, 0, 0, 0));
		this.world.ticks(p, 1);
		assertTrue(p.isDead());
		assertEquals(1, this.world.sounds.size());
	}
}
