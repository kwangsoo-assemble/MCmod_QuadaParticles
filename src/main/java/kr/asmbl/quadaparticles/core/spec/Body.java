/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import kr.asmbl.quadaparticles.core.expr.Expr;

/**
 * 히트박스 — {@code quada.body}. 늘 세워진 상자다.
 *
 * @param center 그림 가운데에 맞춘다 · 아니면 바닐라처럼 그림 가운데가 상자의 바닥이다
 */
public record Body(Expr width, Expr height, boolean center) {
	static final Body DEFAULT = new Body(new Expr.Num(0.2), new Expr.Num(0.2), true);
}
