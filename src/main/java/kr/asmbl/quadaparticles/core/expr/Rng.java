/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.expr;

/** 씨앗값이 같으면 어느 컴퓨터에서나 같은 차례로 나오는 난수(SplitMix64). */
public final class Rng {
	private long state;

	public Rng(long seed) {
		this.state = seed;
	}

	/** 0 이상 1 미만 */
	public double next() {
		return (nextLong() >>> 11) * 0x1.0p-53;
	}

	public long nextLong() {
		this.state += 0x9E3779B97F4A7C15L;
		long z = this.state;
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}
}
