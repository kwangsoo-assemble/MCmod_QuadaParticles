/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.SpecBook;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.junit.jupiter.api.Test;

class SimParticleTest {
	private static final TestWorld GROUND = new TestWorld();

	private static SimParticle particle(String quada, double y, double xd, double yd) {
		SpecBook book = SpecBook.read(Map.of("test:a", "{\"textures\":[\"a\",\"b\",\"c\"],\"quada\":{\"format\":1" + quada + "}}"));
		assertEquals(Map.of(), book.problems());
		return new SimParticle(book.specs().get("test:a").program(), 0, y, 0, xd, yd, 0);
	}

	private static SimParticle born(String quada) {
		SimParticle p = particle(quada, 5, 0, 0);
		p.birth(1, GROUND, true);
		return p;
	}

	private static void ticks(SimParticle p, int count) {
		for (int i = 0; i < count; i++) {
			p.tick(GROUND, GROUND, true);
		}
	}

	/** 바닐라 Particle.tick 의 차례와 견준다 */
	@Test
	void fallsLikeVanilla() {
		SimParticle p = particle(",\"birth\":{\"lifetime\":30,\"gravity\":0.5,\"friction\":0.9}", 100, 0.3, 0.2);
		p.birth(1, GROUND, true);
		double x = 0;
		double y = 100;
		double xd = 0.3;
		double yd = 0.2;
		for (int age = 0; age < 30; age++) {
			p.tick(GROUND, GROUND, true);
			yd -= 0.04 * 0.5;
			x += xd;
			y += yd;
			xd *= 0.9;
			yd *= 0.9;
			assertEquals(x, p.get(Var.X), 1.0E-9);
			assertEquals(y, p.get(Var.Y), 1.0E-9);
			assertFalse(p.isDead());
		}
		p.tick(GROUND, GROUND, true);
		assertTrue(p.isDead());
	}

	@Test
	void givenSpeedBeatsBirth() {
		String own = ",\"keep\":{\"vx\":\"rand(1, 2)\"},\"birth\":{\"xd\":\"vx\",\"yd\":0.5}";
		SimParticle alone = particle(own, 5, 0.1, 0.2);
		alone.birth(1, GROUND, true);
		assertTrue(alone.get(Var.XD) >= 1);
		assertEquals(0.5, alone.get(Var.YD));

		SimParticle given = particle(own, 5, 0.1, 0.2);
		given.giveSpeed();
		given.birth(1, GROUND, true);
		assertEquals(0.1, given.get(Var.XD));
		assertEquals(0.2, given.get(Var.YD));
	}

	/** 부른 쪽 속도를 받아 쓰는 식은 그대로 돈다 — 방향만 읽고 멈추는 것도 */
	@Test
	void formulaThatReadsTheSpeedStays() {
		for (String own : new String[] {",\"birth\":{\"xd\":\"xd * 3\"}", ",\"keep\":{\"way\":\"xd * 3\"},\"birth\":{\"xd\":\"way\"}"}) {
			SimParticle p = particle(own, 5, 0.1, 0);
			p.giveSpeed();
			p.birth(1, GROUND, true);
			assertEquals(0.3, p.get(Var.XD), 1.0E-9);
		}
	}

	@Test
	void restsOnTheGroundAndSlides() {
		SimParticle p = particle(",\"birth\":{\"lifetime\":60,\"gravity\":1}", 1, 0.2, 0);
		p.birth(1, GROUND, true);
		ticks(p, 30);
		assertEquals(0.1, p.get(Var.Y), 1.0E-9);
		assertEquals(1, p.get(Var.ON_GROUND));
		assertTrue(p.get(Var.X) > 0.5 && p.get(Var.XD) < 0.01);

		SimParticle through = particle(",\"birth\":{\"gravity\":1}", 1, 0, 0);
		through.birth(1, GROUND, false);
		for (int i = 0; i < 30; i++) {
			through.tick(GROUND, GROUND, false);
		}
		assertTrue(through.get(Var.Y) < -1);
	}

	@Test
	void sameSeedMovesTheSame() {
		String quada = ",\"keep\":{\"spin\":\"rand(-1, 1)\"},\"birth\":{\"xd\":\"rand(-1, 1)\"},"
				+ "\"tick\":{\"roll\":\"roll + spin\",\"yd\":\"yd + rand(-0.1, 0.1)\"},\"look\":{\"frame\":\"random\"}";
		SimParticle a = particle(quada, 5, 0, 0);
		SimParticle b = particle(quada, 5, 0, 0);
		SimParticle c = particle(quada, 5, 0, 0);
		a.birth(7, GROUND, true);
		b.birth(7, GROUND, true);
		c.birth(8, GROUND, true);
		ticks(a, 20);
		ticks(b, 20);
		ticks(c, 20);
		for (Var var : Var.values()) {
			assertEquals(a.get(var), b.get(var), var.word());
		}
		assertNotEquals(a.get(Var.X), c.get(Var.X));
	}

	@Test
	void callerWinsOverBirth() {
		SimParticle p = particle(",\"vars\":{\"heat\":1},\"birth\":{\"lifetime\":\"rand(5, 9)\",\"gravity\":2,\"size\":\"heat * lifetime\"}", 5, 0, 0);
		p.giveLifetime(12);
		p.giveGravity(0);
		assertTrue(p.setVar("heat", 3));
		assertFalse(p.setVar("cold", 3));
		p.birth(1, GROUND, true);
		assertEquals(12, p.get(Var.LIFETIME));
		assertEquals(0, p.get(Var.GRAVITY));
		assertEquals(36, p.get(Var.SIZE));
		assertEquals(3, p.getVar("heat"));
		assertTrue(Double.isNaN(p.getVar("cold")));
	}

	@Test
	void firstPictureUsesTheTickLook() {
		SimParticle p = born(",\"tick\":{\"g\":\"mix(0.9, 0.2, life)\",\"yd\":\"yd + 1\"}");
		assertEquals(0.9, p.get(Var.G), 1.0E-9);
		assertEquals(0.9, p.between(Var.G, 0.5), 1.0E-9);
		assertEquals(0, p.get(Var.YD));
	}

	@Test
	void drawsBetweenTwoTicks() {
		SimParticle p = born(",\"birth\":{\"lifetime\":10},\"tick\":{\"alpha\":\"1 - life\"}");
		ticks(p, 1);
		assertEquals(0.95, p.between(Var.ALPHA, 0.5), 1.0E-9);
		ticks(p, 9);
		assertEquals(0, p.get(Var.ALPHA), 1.0E-9);
		assertEquals(1, p.get(Var.ENDING));
		assertFalse(p.isDead());
	}

	@Test
	void keepsTheOldValueWhenTheAnswerIsNotANumber() {
		SimParticle p = born(",\"birth\":{\"size\":0.3},\"tick\":{\"size\":\"1 / (age - age)\"}");
		ticks(p, 3);
		assertEquals(0.3, p.get(Var.SIZE));
	}

	@Test
	void looksAround() {
		SimParticle p = born(",\"tick\":{\"r\":\"distance\",\"g\":\"time\",\"b\":\"light\"}");
		ticks(p, 1);
		assertEquals(5, p.get(Var.R));
		assertEquals(100, p.get(Var.G));
		assertEquals(9, p.get(Var.B));
	}

	@Test
	void picksFrames() {
		SimParticle byAge = born(",\"birth\":{\"lifetime\":10}");
		assertEquals(0, byAge.frame(3));
		ticks(byAge, 5);
		assertEquals(1, byAge.frame(3));
		ticks(byAge, 5);
		assertEquals(2, byAge.frame(3));

		SimParticle loop = born(",\"look\":{\"frame\":\"age\"}");
		ticks(loop, 4);
		assertEquals(1, loop.frame(3));
	}
}
