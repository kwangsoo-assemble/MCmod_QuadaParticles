/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.core.expr.Expr;

/**
 * 파티클 하나가 태어나고 움직이는 셈 전부.
 *
 * @param start  칸마다의 처음 값 — 베껴 쓴다
 * @param vars   부른 쪽이 바꿀 수 있는 값의 이름 → 칸
 * @param keep   태어날 때 한 번 · 적힌 차례대로
 * @param birth  keep 다음
 * @param phases 첫째는 바탕이다
 * @param first  처음 단계의 번호
 * @param timers 쉬는 규칙의 수
 * @param tail   리본이 잇는 가장 긴 꼬리(틱) · 리본이 없으면 0
 * @param heedsSpeed 태어날 때의 속도식이 부른 쪽 속도를 읽어 쓰나 — 그러면 그 식을 믿는다
 * @param around 수식이 쓰는 둘레 값 — 안 쓰면 월드에 묻지 않는다
 */
public record Program(double[] start, Map<String, Integer> vars, List<Assign> keep, List<Assign> birth, Body body,
		List<Phase> phases, int first, int timers, int tail, boolean heedsSpeed, Set<Var> around) {
	/** @param look 모습 칸인가 — 첫 그림을 만들 때 이것만 미리 셈한다 */
	public record Assign(int slot, Expr value, boolean look) {
	}
}
