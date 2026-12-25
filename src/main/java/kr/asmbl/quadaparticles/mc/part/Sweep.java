/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * 떠 있는 파티클을 지워 달라는 말. 말하기 전에 태어난 것만 지운다.
 * 갓 태어난 것은 아직 묶음 밖에서 기다린다 — 그래서 말을 다음 틱까지 쥐고 있는다.
 */
public final class Sweep {
	private static final int HELD_TICKS = 2;

	private static final List<Sweep> ALL = new ArrayList<>();

	private final long before = QuadaParticle.countBorn();
	private final String tag;
	private final @Nullable UUID caller;
	private int left = HELD_TICKS;

	private Sweep(String tag, @Nullable UUID caller) {
		this.tag = tag;
		this.caller = caller;
	}

	/**
	 * @param tag    이름표 · 빈 글이면 모두
	 * @param caller 이 아바타가 부른 것만 · null 이면 누가 불렀든
	 */
	public static void ask(String tag, @Nullable UUID caller) {
		ALL.add(new Sweep(tag, caller));
	}

	static boolean isIdle() {
		return ALL.isEmpty();
	}

	static boolean takes(QuadaParticle particle) {
		for (Sweep each : ALL) {
			if (particle.number() < each.before && (each.tag.isEmpty() || particle.tags().contains(each.tag))
					&& (each.caller == null || each.caller.equals(particle.caller()))) {
				return true;
			}
		}
		return false;
	}

	/** 파티클이 도는 틱이 끝날 때마다 */
	static void tickDone() {
		ALL.removeIf(each -> --each.left <= 0);
	}
}
