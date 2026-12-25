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

import java.util.List;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.core.sim.Shift;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.sim.Tether;
import kr.asmbl.quadaparticles.core.sim.WipeWatch;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class FollowTest {
	private final TestWorld world = new TestWorld();
	/** 매인 것의 자리 · 아직 안 그려졌으면 null */
	private double @Nullable [] hand;

	private Tether tie(double x, double y, double z) {
		return new Tether(out -> {
			if (this.hand == null) {
				return false;
			}
			System.arraycopy(this.hand, 0, out, 0, 3);
			return true;
		}, new double[] {x, y, z}, Shift.NONE);
	}

	private static double[] list(Shift shift) {
		return new double[] {shift.x(), shift.y(), shift.z()};
	}

	private void tick(Tether tether, SimParticle p) {
		tether.tick();
		p.carry(tether.now(), tether.jumped());
		this.world.ticks(p, 1);
	}

	@Test
	void staysUntilThePartIsDrawnAndAfterItHides() {
		Tether tether = tie(1, 5, 0);
		tether.tick();
		assertEquals(Shift.NONE, tether.now());
		assertFalse(tether.jumped());

		this.hand = new double[] {3, 6, 0};
		tether.tick();
		assertArrayEquals(new double[] {2, 1, 0}, list(tether.now()));
		assertTrue(tether.jumped());

		this.hand = new double[] {3.5, 6, 0};
		tether.tick();
		assertArrayEquals(new double[] {2.5, 1, 0}, list(tether.now()));
		assertFalse(tether.jumped());

		// 숨으면 파츠의 자리가 멈춘다
		tether.tick();
		tether.tick();
		assertArrayEquals(new double[] {2.5, 1, 0}, list(tether.now()));
		assertArrayEquals(new double[3], list(tether.ahead(0.5)));
	}

	@Test
	void ignoresPositionsThatAreNotNumbers() {
		this.hand = new double[] {3, 6, 0};
		Tether tether = tie(1, 5, 0);
		tether.tick();
		this.hand = new double[] {Double.NaN, 6, 0};
		tether.tick();
		assertArrayEquals(new double[] {2, 1, 0}, list(tether.now()));
		assertEquals(Shift.NONE, tether.ahead(0.5));
	}

	@Test
	void doesNotSlideWhenThePartTeleports() {
		this.hand = new double[] {0, 5, 0};
		Tether tether = tie(0, 5, 0);
		tether.tick();
		this.hand = new double[] {7, 5, 0};
		tether.tick();
		assertFalse(tether.jumped());
		this.hand = new double[] {100, 5, 0};
		tether.tick();
		assertTrue(tether.jumped());
	}

	@Test
	void doesNotSlideWhenThePartIsDrawnAgain() {
		this.hand = new double[] {0, 5, 0};
		Tether tether = tie(0, 5, 0);
		for (int i = 0; i < 6; i++) {
			tether.tick();
		}
		this.hand = new double[] {4, 5, 0};
		tether.tick();
		assertTrue(tether.jumped());
		assertArrayEquals(new double[] {4, 0, 0}, list(tether.now()));

		// 서 있다가 걷기 시작한 것은 잇는다
		for (int i = 0; i < 6; i++) {
			tether.tick();
		}
		this.hand = new double[] {4.3, 5, 0};
		tether.tick();
		assertFalse(tether.jumped());

		// 프레임이 잠깐 끊긴 것도 잇는다
		tether.tick();
		tether.tick();
		this.hand = new double[] {6.3, 5, 0};
		tether.tick();
		assertFalse(tether.jumped());
	}

	@Test
	void drawsRightOnThePartBetweenTicks() {
		this.hand = new double[] {0, 5, 0};
		Tether tether = tie(0, 5, 0);
		tether.tick();
		this.hand = new double[] {1, 5, 0};
		tether.tick();
		this.hand = new double[] {1.7, 5, 0};
		for (double part : new double[] {0, 0.3, 1}) {
			assertEquals(1.7, part + tether.ahead(part).x(), 1.0E-9);
		}
	}

	@Test
	void letGoKeepsThePlace() {
		this.hand = new double[] {4, 5, 0};
		Tether tether = tie(0, 5, 0);
		tether.tick();
		tether.letGo();
		this.hand = new double[] {9, 9, 9};
		tether.tick();
		assertArrayEquals(new double[] {4, 0, 0}, list(tether.now()));
		assertEquals(Shift.NONE, tether.ahead(1));
	}

	@Test
	void formulasDoNotNoticeThePart() {
		String circle = "\"keep\":{\"cx\":\"x\",\"cz\":\"z\"},\"tick\":{\"x\":\"cx + cos(age)\",\"z\":\"cz + sin(age)\"}";
		SimParticle still = this.world.born(circle);
		SimParticle carried = this.world.born(circle);
		Tether tether = tie(0, 5, 0);
		for (int i = 0; i < 30; i++) {
			this.hand = new double[] {10 + i * 0.3, 7, -2};
			tick(tether, carried);
			this.world.ticks(still, 1);
			assertArrayEquals(TestWorld.at(still), TestWorld.at(carried));
		}
	}

	@Test
	void feelsTheWorldWhereItReallyIs() {
		// 제자리는 땅 위 5칸인데 파츠는 땅에서 0.5칸 위에 있다
		SimParticle p = this.world.born("\"tick\":{\"gravity\":1},\"touch\":{\"block\":\"stick\"}," 
				+ "\"rules\":[{\"when\":\"touched\",\"do\":[{\"sound\":{\"id\":\"a\"}},{\"emit\":{\"particle\":\"flame\"}}]}]");
		this.hand = new double[] {50, 0.5, 0};
		Tether tether = tie(0, 5, 0);
		for (int i = 0; i < 20; i++) {
			tick(tether, p);
		}
		assertEquals(0.1, p.get(Var.Y) + tether.now().y(), 1.0E-6);
		assertEquals(1, this.world.sounds.size());
		assertEquals(50, this.world.children.getFirst().x(), 1.0E-9);
		assertEquals(0.1, this.world.children.getFirst().y(), 1.0E-6);
	}

	@Test
	void forcePointsPullTowardTheRealPlace() {
		this.world.air = new Air(0, 0, 0, List.of(new Air.Pull(50, 5, 0, 0.1, 4)));
		SimParticle p = this.world.born("\"tick\":{}");
		this.hand = new double[] {48, 5, 0};
		Tether tether = tie(0, 5, 0);
		tick(tether, p);
		assertTrue(p.get(Var.XD) > 0);
	}

	@Test
	void ribbonsRememberTheRealPath() {
		SimParticle p = this.world.born("\"look\":{\"shape\":\"ribbon\",\"tail\":4}");
		Tether tether = tie(0, 5, 0);
		for (int i = 0; i < 6; i++) {
			this.hand = new double[] {20 + i, 5, 0};
			tick(tether, p);
		}
		double[] out = new double[3];
		p.trace().at(0, out);
		assertArrayEquals(new double[] {25, 5, 0}, out, 1.0E-9);
		p.trace().at(3, out);
		assertArrayEquals(new double[] {22, 5, 0}, out, 1.0E-9);
		assertEquals(4, p.spread(), 1.1);

		// 순간이동하면 지나온 길을 잇지 않는다
		this.hand = new double[] {500, 5, 0};
		tick(tether, p);
		assertEquals(0, p.trace().past());
		assertEquals(0, p.spread(), 1.0E-9);
	}

	@Test
	void wipesOnlyWhenTheNumberChangesWhileHere() {
		WipeWatch late = new WipeWatch();
		assertFalse(late.hears(null));
		assertFalse(late.hears(7L));
		assertFalse(late.hears(7L));
		assertTrue(late.hears(8L));
		assertFalse(late.hears(8L));
		late.leave();
		assertFalse(late.hears(9L));

		// 아직 아무도 안 지운 서버에 오래 있다가 처음 지운다
		WipeWatch first = new WipeWatch();
		for (int i = 0; i < 200; i++) {
			assertFalse(first.hears(null));
		}
		assertTrue(first.hears(1L));
	}
}
