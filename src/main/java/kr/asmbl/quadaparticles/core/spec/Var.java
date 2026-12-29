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
	SIZE(When.ALWAYS), R(When.ALWAYS), G(When.ALWAYS), B(When.ALWAYS), ALPHA(When.ALWAYS),
	/** 놓인 방향에서 yaw → pitch → roll 차례로 더 돌린다 */
	ROLL(When.ALWAYS), YAW(When.ALWAYS), PITCH(When.ALWAYS),
	/** 크기의 몇 배 — 음수면 뒤집는다 */
	WIDTH(When.IN_LOOK), HEIGHT(When.IN_LOOK),
	/** 한 틱에 간 거리의 몇 배만큼 길어지나 */
	STRETCH(When.IN_LOOK),
	/** 그림의 어디가 파티클의 자리인가 — 가운데 0 · 가장자리 -1 과 1 */
	PIVOT_X(When.IN_LOOK), PIVOT_Y(When.IN_LOOK),

	/** 몇 번째 그림 */
	FRAME(When.IN_LOOK),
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

	public static final int DRAWN = PIVOT_Y.ordinal() + 1;

	private final When settable;

	Var(When settable) {
		this.settable = settable;
	}

	/** 아무 데도 안 적었을 때의 값 */
	double start() {
		return switch (this) {
			case SIZE -> 0.1;
			case R, G, B, ALPHA, WIDTH, HEIGHT -> 1;
			case FRICTION -> 0.98;
			case LIFETIME -> 40;
			default -> 0;
		};
	}

	/** 파일에 적는 이름 */
	public String word() {
		return this.name().toLowerCase(Locale.ROOT);
	}

	/** look 의 칸으로만 적는다 — 수식에서는 못 부른다 */
	boolean isInLook() {
		return this.settable == When.IN_LOOK;
	}

	boolean canSet(boolean atBirth) {
		return this.settable == When.ALWAYS || atBirth && this.settable == When.AT_BIRTH;
	}

	/** 속도 세 칸 가운데 하나인가 */
	public static boolean isSpeed(int slot) {
		return slot >= XD.ordinal() && slot <= ZD.ordinal();
	}

	/** 모습만 바꾸는 칸인가 — 자리 · 움직임은 아니다 */
	boolean isLook() {
		return this.ordinal() >= SIZE.ordinal() && this.ordinal() <= FRAME.ordinal();
	}

	private enum When {
		ALWAYS, AT_BIRTH, IN_LOOK, NEVER
	}
}
