/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import kr.asmbl.quadaparticles.core.sim.Scatter;
import org.junit.jupiter.api.Test;

class ScatterTest {
	private static final double[] ONE = {1, 1, 1};

	/** 하네스 particle_visual.py 의 lua_random 으로 뽑은 값 — 아바타 템플릿의 셈과 같다 */
	@Test
	void drawsLikeTheAvatarTemplate() {
		check(1, 64320674, 0.7832225541506067, 0.9359114039390867, 0.37937954365246906);
		check(7, 257282699, 0.13289021660242706, 0.7436456157563467, 0.5175181746098764);
		check(2147483646, 1105902160, 0.8916112770753034, 0.9679557019695433, 0.18968977182623453);
		check(-5, 912940135, 0.5419436146234831, 0.16022149015228335, 0.051551140868827304);
		check(12345.9, 1914535726, 0.8328267716955519, 0.38109651598199107, 0.9099229666916295);
	}

	private static void check(double seed, long next, double... drawn) {
		Scatter.One one = new Scatter(seed).next(ONE, null);
		for (int axis = 0; axis < 3; axis++) {
			assertEquals(drawn[axis] * 2 - 1, one.offset()[axis], 1.0E-12);
		}
		assertArrayEquals(new double[3], one.push());
		assertEquals(next, one.seed());
	}

	@Test
	void drawsNothingForWhatIsNotScattered() {
		assertEquals(new Scatter(7.0).next(null, ONE).push()[0], new Scatter(7.0).next(ONE, null).offset()[0]);
	}
}
