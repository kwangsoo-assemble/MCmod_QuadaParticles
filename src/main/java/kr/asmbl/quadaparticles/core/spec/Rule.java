/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.List;
import kr.asmbl.quadaparticles.core.expr.Expr;

/**
 * 언제 → 무엇을. {@code quada.rules} 의 한 칸.
 *
 * @param rest  한 번 한 뒤 쉬는 틱 · {@link #FOREVER} 면 처음 한 번뿐
 * @param timer 쉬는 것을 재는 칸 번호 · 안 쉬면 {@link #NO_TIMER}
 */
public record Rule(Expr when, int rest, int timer, List<Action> actions) {
	public static final int FOREVER = Integer.MAX_VALUE;
	public static final int NO_TIMER = -1;
}
