/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import kr.asmbl.quadaparticles.core.expr.Expr;

/**
 * 닿았을 때 — {@code quada.touch}.
 *
 * @param strength       튕길 때 남는 빠르기(1 이면 그대로)
 * @param groundFriction 땅에 닿은 틱의 옆 빠르기에 더 곱한다
 */
public record Touch(Response block, Expr strength, Expr groundFriction, Response entity, Water water) {
	static final Touch DEFAULT = new Touch(Response.SLIDE, new Expr.Num(0.5), new Expr.Num(0.7), Response.NONE, Water.NONE);

	public enum Response {
		NONE, SLIDE, BOUNCE, STICK, REMOVE
	}

	public enum Water {
		NONE,
		/** 물 위로 떠올라 물살을 따라간다 */
		FLOAT,
		REMOVE
	}
}
