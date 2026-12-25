/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.core.sim.Passer;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.junit.jupiter.api.Test;

class ForcesTest {
	private final TestWorld world = new TestWorld();

	@Test
	void windCarriesAtItsOwnSpeed() {
		this.world.air = new Air(0.2, 0, 0, List.of());
		SimParticle p = this.world.born("\"tick\":{\"friction\":0.9}");
		this.world.ticks(p, 200);
		double before = p.get(Var.X);
		this.world.ticks(p, 1);
		assertEquals(0.2, p.get(Var.X) - before, 0.001);

		SimParticle half = this.world.born("\"tick\":{\"friction\":0.9},\"react\":{\"wind\":0.5}");
		this.world.ticks(half, 200);
		before = half.get(Var.X);
		this.world.ticks(half, 1);
		assertEquals(0.1, half.get(Var.X) - before, 0.001);

		SimParticle none = this.world.born("\"react\":{\"wind\":0}");
		this.world.ticks(none, 20);
		assertEquals(0, none.get(Var.X));
	}

	@Test
	void pullsInsideTheRadiusOnly() {
		this.world.air = new Air(0, 0, 0, List.of(new Air.Pull(4, 5, 0, 0.02, 6)));
		SimParticle near = this.world.born("\"react\":{\"force\":1}", 0, 5, 0, 0);
		SimParticle far = this.world.born("\"react\":{\"force\":1}", -3, 5, 0, 0);
		this.world.ticks(near, 10);
		this.world.ticks(far, 10);
		assertTrue(near.get(Var.X) > 0.2);
		assertEquals(5, near.get(Var.Y), 1.0E-9);
		assertEquals(-3, far.get(Var.X));

		this.world.air = new Air(0, 0, 0, List.of(new Air.Pull(4, 5, 0, -0.02, 6)));
		SimParticle pushed = this.world.born("\"react\":{\"force\":1}", 0, 5, 0, 0);
		this.world.ticks(pushed, 10);
		assertTrue(pushed.get(Var.X) < -0.2);
	}

	@Test
	void sittingOnThePullPointIsFine() {
		this.world.air = new Air(0, 0, 0, List.of(new Air.Pull(0, 5, 0, 0.02, 6)));
		SimParticle p = this.world.born("\"react\":{\"force\":1}", 0, 5, 0, 0);
		this.world.ticks(p, 10);
		assertEquals(0, p.get(Var.X));
	}

	@Test
	void passersScatterWhatTheyPass() {
		Passer running = new Passer(new double[] {-0.8, 0, -0.3, -0.2, 1.8, 0.3}, 0.28, 0, 0);
		this.world.passers.add(running);
		SimParticle p = this.world.born("\"react\":{\"scatter\":1}", 0, 0.5, 0, 0);
		this.world.ticks(p, 5);
		assertTrue(p.get(Var.X) > 0.2 && p.get(Var.Y) > 0.55, p.get(Var.X) + " " + p.get(Var.Y));

		SimParticle calm = this.world.born("\"tick\":{}", 0, 0.5, 0, 0);
		this.world.ticks(calm, 5);
		assertEquals(0, calm.get(Var.X));

		this.world.passers.set(0, new Passer(running.box(), 0, 0, 0));
		SimParticle still = this.world.born("\"react\":{\"scatter\":1}", 0, 0.5, 0, 0);
		this.world.ticks(still, 5);
		assertEquals(0, still.get(Var.X));
	}

	@Test
	void restingLeavesFlyUpWhenSomeoneRunsBy() {
		SimParticle p = this.world.born("\"tick\":{\"gravity\":0.2},\"react\":{\"scatter\":1}", 0, 0.5, 0, 0);
		this.world.ticks(p, 60);
		assertEquals(0.1, p.get(Var.Y), 1.0E-6);
		this.world.passers.add(new Passer(new double[] {-0.8, 0, -0.3, -0.2, 1.8, 0.3}, 0.28, 0, 0));
		this.world.ticks(p, 3);
		assertTrue(p.get(Var.Y) > 0.12);
	}
}
