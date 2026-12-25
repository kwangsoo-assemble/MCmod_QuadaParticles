/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.List;
import java.util.Map;
import kr.asmbl.quadaparticles.core.expr.Expr;

/** 규칙이 하는 일. */
public sealed interface Action {
	record Remove() implements Action {
	}

	/** 값 바꾸기 */
	record Put(List<Program.Assign> values) implements Action {
	}

	/** 단계 넘어가기 */
	record Turn(int phase) implements Action {
	}

	/**
	 * 다른 파티클 내기.
	 *
	 * @param size  뿌리는 모양의 크기 — 모양마다 {@link Shape#sizes} 개
	 * @param speed 바깥쪽(원뿔은 겨눈 쪽)으로 나가는 빠르기 — 하나마다 새로 셈한다
	 */
	record Emit(String particle, Expr count, Shape from, List<Expr> size, Toward toward, List<Expr> way, Expr speed,
			boolean givesColor, boolean givesVelocity, Map<String, Expr> vars) implements Action {
	}

	record Sound(String id, Expr volume, Expr pitch) implements Action {
	}

	/** 파티클을 부른 아바타에 알리기 */
	record Notify(String name) implements Action {
	}

	/** 뿌리는 모양 */
	enum Shape {
		POINT(0), BOX(3), BALL(1), SPHERE(1), RING(1), DISC(1), CONE(1), LINE(3);

		public final int sizes;

		Shape(int sizes) {
			this.sizes = sizes;
		}
	}

	/** 고리 · 원판 · 원뿔이 향하는 쪽 */
	enum Toward {
		UP, VELOCITY, SURFACE,
		/** 적어 준 방향 */
		GIVEN
	}
}
