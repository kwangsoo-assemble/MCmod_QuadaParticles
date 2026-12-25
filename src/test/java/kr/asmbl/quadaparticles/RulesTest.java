/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.ToDoubleFunction;
import kr.asmbl.quadaparticles.core.sim.Child;
import kr.asmbl.quadaparticles.core.sim.Limits;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.junit.jupiter.api.Test;

class RulesTest {
	private final TestWorld world = new TestWorld();

	private static String rule(String when, String actions) {
		return "\"rules\":[{" + when + "\"do\":[" + actions + "]}]";
	}

	private static String sound(String id) {
		return "{\"sound\":{\"id\":\"" + id + "\"}}";
	}

	@Test
	void onceAndEvery() {
		SimParticle p = this.world.born(rule("\"when\":\"age >= 3\",\"once\":true,", sound("a")));
		this.world.ticks(p, 20);
		assertEquals(1, this.world.sounds.size());

		this.world.sounds.clear();
		this.world.ticks(this.world.born(rule("\"every\":5,", sound("a"))), 20);
		assertEquals(4, this.world.sounds.size());

		this.world.sounds.clear();
		this.world.ticks(this.world.born(rule("", sound("a"))), 20);
		assertEquals(20, this.world.sounds.size());

		this.world.sounds.clear();
		this.world.ticks(this.world.born(rule("\"when\":\"0 / 0\",", sound("a"))), 20);
		assertEquals(0, this.world.sounds.size());
	}

	@Test
	void runsTopToBottomAndStopsAfterRemove() {
		SimParticle p = this.world.born("\"vars\":{\"n\":1},\"rules\":["
				+ "{\"do\":[{\"set\":{\"n\":\"n + 1\"}}]},"
				+ "{\"when\":\"n == 3\",\"do\":[\"remove\"," + sound("last") + "]},"
				+ "{\"do\":[" + sound("after") + "]}]");
		this.world.ticks(p, 10);
		assertTrue(p.isDead());
		assertEquals(3, p.getVar("n"));
		assertEquals(List.of("after 1.0 1.0", "last 1.0 1.0"), this.world.sounds);
	}

	@Test
	void phasesTakeOverFromTheNextTick() {
		SimParticle p = this.world.born("\"tick\":{\"size\":1,\"roll\":2},\"look\":{\"light\":15},\"start\":\"fly\",\"phases\":{"
				+ "\"fly\":{\"rules\":[{\"when\":\"age == 3\",\"do\":[{\"phase\":\"rest\"},{\"phase\":\"fly\"}]}]},"
				+ "\"rest\":{\"tick\":{\"size\":\"phase_age * 10\"},\"look\":{\"layer\":\"add\"}}}");
		assertEquals(1, p.phase());
		this.world.ticks(p, 3);
		assertEquals(1, p.phase());
		assertEquals(1, p.get(Var.SIZE));
		assertEquals(3, p.get(Var.PHASE_AGE));
		this.world.ticks(p, 1);
		assertEquals(2, p.phase());
		assertEquals(10, p.get(Var.SIZE));
		assertEquals(2, p.get(Var.ROLL));
		assertEquals(Look.Layer.ADD, p.look().layer());
		assertEquals(15, p.look().light());
		this.world.ticks(p, 1);
		assertEquals(20, p.get(Var.SIZE));
	}

	@Test
	void tellsWhatHappenedInOrder() {
		SimParticle p = this.world.born("\"birth\":{\"gravity\":1},\"start\":\"fall\",\"phases\":{"
				+ "\"fall\":{\"rules\":[{\"when\":\"touched\",\"do\":[{\"notify\":\"landed\"},{\"phase\":\"lie\"}]}]},"
				+ "\"lie\":{\"rules\":[{\"when\":\"phase_age == 2\",\"do\":[{\"notify\":\"faded\"}]}]}}");
		this.world.ticks(p, 60);
		assertEquals(List.of("touch", "notify landed", "phase lie", "notify faded"), this.world.happened);
	}

	@Test
	void phaseRulesReplaceTheBaseRules() {
		SimParticle p = this.world.born(rule("", sound("base")) + ",\"start\":\"b\",\"phases\":{\"a\":{},\"b\":{\"rules\":[{\"when\":\"age == 2\",\"do\":[{\"phase\":\"a\"}]}]}}");
		this.world.ticks(p, 5);
		assertEquals(3, this.world.sounds.size());
	}

	@Test
	void switchesFromStickToFalling() {
		SimParticle p = this.world.born("\"start\":\"cling\",\"phases\":{"
				+ "\"cling\":{\"touch\":{\"block\":\"stick\"},\"rules\":[{\"when\":\"phase_age >= 30\",\"do\":[{\"phase\":\"drop\"}]}]},"
				+ "\"drop\":{\"tick\":{\"gravity\":1},\"touch\":{\"block\":\"none\"}}}", 0, 0.5, 0, -0.5);
		this.world.ticks(p, 20);
		assertEquals(0.1, p.get(Var.Y), 1.0E-6);
		this.world.ticks(p, 20);
		assertTrue(p.get(Var.Y) < -1);
	}

	/** @return 자식마다 잰 것의 {가장 작은 값, 가장 큰 값} */
	private double[] spray(String from, ToDoubleFunction<Child> measure) {
		this.world.children.clear();
		this.world.ticks(this.world.born(rule("\"once\":true,", "{\"emit\":{\"particle\":\"flame\",\"count\":200,\"speed\":0.5," + from + "}}")), 1);
		assertEquals(200, this.world.children.size());
		for (Child child : this.world.children) {
			assertEquals(0.5, TestWorld.speed(child), 1.0E-9);
		}
		return new double[] {this.world.children.stream().mapToDouble(measure).min().orElseThrow(), this.world.children.stream().mapToDouble(measure).max().orElseThrow()};
	}

	private static void between(double low, double high, double[] found) {
		assertTrue(found[0] >= low - 1.0E-9 && found[1] <= high + 1.0E-9, found[0] + " ~ " + found[1]);
		assertTrue(found[1] - found[0] >= (high - low) * 0.8, found[0] + " ~ " + found[1]);
	}

	private static double far(Child c) {
		return Math.sqrt(c.x() * c.x() + (c.y() - 5) * (c.y() - 5) + c.z() * c.z());
	}

	@Test
	void spraysInShapes() {
		between(0, 0, spray("\"from\":\"point\"", RulesTest::far));
		between(-1, 1, spray("\"from\":{\"box\":[2,0,4]}", Child::x));
		between(-2, 2, spray("\"from\":{\"box\":[2,0,4]}", Child::z));
		between(0, 3, spray("\"from\":{\"ball\":3}", RulesTest::far));
		between(3, 3, spray("\"from\":{\"sphere\":3}", RulesTest::far));
		between(3, 3, spray("\"from\":{\"ring\":3}", RulesTest::far));
		between(5, 5, spray("\"from\":{\"ring\":3}", Child::y));
		between(0, 0, spray("\"from\":{\"ring\":3},\"toward\":[1,0,0]", Child::x));
		between(0, 3, spray("\"from\":{\"disc\":3}", RulesTest::far));
		between(5, 5, spray("\"from\":{\"disc\":3}", Child::y));
		between(0, 4, spray("\"from\":{\"line\":[4,0,0]}", Child::x));
		between(Math.cos(0.5) * 0.5, 0.5, spray("\"from\":{\"cone\":0.5}", Child::yd));
		between(-0.5, -0.5, spray("\"from\":{\"cone\":0},\"toward\":[0,-3,0]", Child::yd));
	}

	@Test
	void spraysAwayFromTheTouchedFace() {
		this.world.boxes.add(new double[] {2, 0, -5, 3, 10, 5});
		SimParticle p = this.world.born("\"touch\":{\"block\":\"stick\"}," + rule("\"when\":\"touched\",",
				"{\"emit\":{\"particle\":\"flame\",\"count\":20,\"from\":{\"cone\":0.3},\"toward\":\"surface\",\"speed\":1}}"), 0, 5, 0.5, 0);
		this.world.ticks(p, 20);
		assertEquals(20, this.world.children.size());
		assertTrue(this.world.children.stream().allMatch(child -> child.xd() < -0.9));
	}

	@Test
	void childrenInheritOnlyWhatIsAsked() {
		String emit = "{\"emit\":{\"particle\":\"test:b\",\"vars\":{\"heat\":\"r * 2\"}%s}}";
		String quada = "\"tick\":{\"r\":0.5,\"friction\":1}," + rule("\"once\":true,", emit);
		this.world.ticks(this.world.born(quada.formatted(""), 0, 5, 0.3, 0), 1);
		Child plain = this.world.children.getFirst();
		assertNull(plain.color());
		assertEquals(0, plain.xd());
		assertEquals(1, plain.vars().get("heat"));

		this.world.children.clear();
		this.world.ticks(this.world.born(quada.formatted(",\"inherit\":[\"color\",\"velocity\"]"), 0, 5, 0.3, 0), 1);
		Child both = this.world.children.getFirst();
		assertEquals(0.5, both.color()[0]);
		assertEquals(0.3, both.xd(), 1.0E-9);
	}

	@Test
	void sameSeedSpraysTheSame() {
		String quada = rule("\"every\":4,", "{\"emit\":{\"particle\":\"flame\",\"count\":3,\"from\":{\"ball\":1},\"speed\":\"rand(0, 1)\"}}");
		TestWorld other = new TestWorld();
		this.world.ticks(this.world.born(quada), 20);
		other.ticks(other.born(quada), 20);
		assertEquals(15, this.world.children.size());
		for (int i = 0; i < 15; i++) {
			assertEquals(this.world.children.get(i).seed(), other.children.get(i).seed());
			assertEquals(this.world.children.get(i).x(), other.children.get(i).x());
		}
		assertNotEquals(this.world.children.get(0).seed(), this.world.children.get(1).seed());
	}

	@Test
	void rollingChildrenDoesNotDisturbTheParent() {
		String quada = "\"tick\":{\"xd\":\"rand(-1, 1)\"}";
		SimParticle alone = this.world.born(quada);
		SimParticle parent = this.world.born(quada + "," + rule("", "{\"emit\":{\"particle\":\"flame\",\"count\":7,\"from\":{\"ball\":1}}}"));
		this.world.ticks(alone, 10);
		this.world.ticks(parent, 10);
		assertEquals(alone.get(Var.X), parent.get(Var.X));
	}

	@Test
	void stopsWhenThereIsNoRoom() {
		this.world.room = 10;
		this.world.ticks(this.world.born(rule("", "{\"emit\":{\"particle\":\"flame\",\"count\":1000000}}")), 3);
		assertEquals(10, this.world.children.size());
	}

	@Test
	void crowdTurnsAwayTheLessImportantFirst() {
		assertTrue(Limits.hasRoom(5999, 0));
		assertFalse(Limits.hasRoom(6000, 0));
		assertTrue(Limits.hasRoom(6999, 1));
		assertFalse(Limits.hasRoom(8000, 2));
		assertTrue(Limits.hasRoom(16000, 3));
	}
}
