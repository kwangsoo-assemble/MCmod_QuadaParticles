/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.concurrent.ThreadLocalRandom;
import org.jspecify.annotations.Nullable;

/**
 * 한 번에 여러 개를 낼 때 하나하나의 자리 · 속도 · 씨앗값을 뽑는다. 씨앗값이 같으면 어느 화면에서나 같다.
 * ⚠ 셈과 뽑는 차례는 아바타 템플릿 customParticles.lua · 하네스 particle_visual.py 와 같아야 한다.
 */
public final class Scatter {
	private static final long TIMES = 48271;
	private static final long MODULUS = 2147483647;

	/** 하나가 나올 자리와 속도 — 가운데에서 벗어난 만큼 */
	public record One(double[] offset, double[] push, long seed) {
	}

	private long state;

	/** @param seed null 이면 부를 때마다 다르다 */
	public Scatter(@Nullable Double seed) {
		double given = seed == null ? ThreadLocalRandom.current().nextInt() : Math.floor(seed);
		// Lua 의 나머지는 늘 0 이상이다
		this.state = (long) (given - Math.floor(given / (MODULUS - 1)) * (MODULUS - 1)) + 1;
		for (int i = 0; i < 3; i++) {
			next();
		}
	}

	/**
	 * @param spread 자리를 흩는 폭 {x, y, z} · null 이면 안 흩는다
	 * @param push   속도를 흩는 폭 · 위와 같다
	 */
	public One next(double @Nullable [] spread, double @Nullable [] push) {
		return new One(within(spread), within(push), (long) (next() * (MODULUS - 1)));
	}

	private double[] within(double @Nullable [] range) {
		double[] out = new double[3];
		for (int axis = 0; range != null && axis < 3; axis++) {
			out[axis] = (next() * 2 - 1) * range[axis];
		}
		return out;
	}

	private double next() {
		this.state = this.state * TIMES % MODULUS;
		return (double) this.state / MODULUS;
	}
}
