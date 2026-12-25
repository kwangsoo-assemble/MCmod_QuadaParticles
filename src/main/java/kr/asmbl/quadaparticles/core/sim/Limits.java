/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import kr.asmbl.quadaparticles.core.spec.ParticleSpec;

/** 너무 많아지지 않게 막는 수. */
public final class Limits {
	/** 대를 잇는 깊이 — 서로를 내는 두 파티클이 끝없이 불지 않게 */
	public static final int DEPTH = 4;
	public static final int CHILDREN_PER_TICK = 512;
	/** 게임이 한꺼번에 내는 소리에는 끝이 있다 — 다 쓰면 다른 소리가 안 난다 */
	public static final int SOUNDS_PER_TICK = 16;
	private static final int CROWDED = 6000;
	private static final int PER_PRIORITY = 1000;

	private Limits() {
	}

	/** 0 은 6,000개 · 1 은 7,000개 · 2 는 8,000개부터 안 받는다 */
	public static boolean hasRoom(int alive, int priority) {
		return priority == ParticleSpec.MAX_PRIORITY || alive < CROWDED + priority * PER_PRIORITY;
	}
}
