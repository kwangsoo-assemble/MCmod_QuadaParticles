/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.List;

/**
 * 단계 하나 — 바탕 위에 {@code quada.phases} 의 칸을 덮은 것.
 *
 * @param name 바탕이면 빈 글
 * @param tick 매 틱 · 적힌 차례대로
 */
public record Phase(String name, List<Program.Assign> tick, Touch touch, React react, Look look, List<Rule> rules) {
}
