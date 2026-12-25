/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import kr.asmbl.quadaparticles.core.expr.Expr;

/**
 * 바깥 힘을 얼마나 받나 — {@code quada.react}.
 *
 * @param scatter 엔티티가 지나갈 때 휩쓸리는 정도
 * @param apart   이보다 가까운 파티클과 서로 민다(블록) · 0 이면 안 민다
 */
public record React(Expr wind, Expr force, Expr scatter, Expr apart) {
	static final React DEFAULT = new React(new Expr.Num(1), new Expr.Num(1), new Expr.Num(0), new Expr.Num(0));
}
