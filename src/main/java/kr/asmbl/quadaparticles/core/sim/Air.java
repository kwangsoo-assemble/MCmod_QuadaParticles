/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.List;

/**
 * 맵 전체에 걸리는 힘 — 서버가 정한다.
 *
 * @param xd 바람의 빠르기(블록/틱)
 */
public record Air(double xd, double yd, double zd, List<Pull> pulls) {
	public static final Air CALM = new Air(0, 0, 0, List.of());

	/** @param power 한가운데에서 한 틱에 더하는 빠르기 · 음수면 밀어낸다 */
	public record Pull(double x, double y, double z, double power, double radius) {
	}
}
