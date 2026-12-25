/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.Locale;

/** 파티클마다 있는 값 — 차례가 곧 칸 번호다. 그 뒤 칸에 파일의 vars · keep 이 온다. */
public enum Var {
	// 앞 DRAWN 개는 두 틱 사이를 이어 그린다
	X(When.ALWAYS), Y(When.ALWAYS), Z(When.ALWAYS),
	SIZE(When.ALWAYS), R(When.ALWAYS), G(When.ALWAYS), B(When.ALWAYS), ALPHA(When.ALWAYS), ROLL(When.ALWAYS),

	/** 몇 번째 그림 — 파일에서는 look.frame 으로만 적는다 */
	FRAME(When.NEVER),
	XD(When.ALWAYS), YD(When.ALWAYS), ZD(When.ALWAYS),
	GRAVITY(When.ALWAYS), FRICTION(When.ALWAYS),
	LIFETIME(When.AT_BIRTH),

	AGE(When.NEVER),
	/** 지금 단계에 들어온 뒤의 나이 */
	PHASE_AGE(When.NEVER),
	/** 0 → 1 로 가는 나이 */
	LIFE(When.NEVER),
	SPEED(When.NEVER), ON_GROUND(When.NEVER),
	/** 새 면에 닿은 틱에만 1 */
	TOUCHED(When.NEVER),
	/** 첫 틱 · 마지막 틱에만 1 */
	BORN(When.NEVER), ENDING(When.NEVER),
	IN_WATER(When.NEVER), DISTANCE(When.NEVER), TIME(When.NEVER), LIGHT(When.NEVER);

	public static final int DRAWN = ROLL.ordinal() + 1;

	private final When settable;

	Var(When settable) {
		this.settable = settable;
	}

	/** 파일에 적는 이름 */
	public String word() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	boolean canSet(boolean atBirth) {
		return this.settable == When.ALWAYS || atBirth && this.settable == When.AT_BIRTH;
	}

	/** 모습만 바꾸는 칸인가 — 자리 · 움직임은 아니다 */
	boolean isLook() {
		return this.ordinal() >= SIZE.ordinal() && this.ordinal() <= FRAME.ordinal();
	}

	private enum When {
		ALWAYS, AT_BIRTH, NEVER
	}
}
