/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.List;

/** 셈이 월드에 묻는 것 전부 — 게임과 시뮬 도구가 저마다 답한다. */
public interface SimWorld {
	/**
	 * 상자를 옮기려 할 때 블록에 막히는 만큼 줄인다.
	 *
	 * @param y    상자 바닥 · x 와 z 는 상자 가운데
	 * @param half 상자 폭의 절반
	 * @param move 가려는 만큼 — 갈 수 있는 만큼으로 고쳐 쓴다
	 */
	void collide(double x, double y, double z, double half, double height, double[] move);

	/** 그 자리를 덮은 물의 윗면 높이 · 물 밖이면 NaN */
	double waterTop(double x, double y, double z);

	/** 그 자리의 물이 흐르는 쪽 {x, z} · 고인 물이면 0 */
	double[] waterFlow(double x, double y, double z);

	/** 둘레의 엔티티 */
	List<Passer> passers();

	/** 맵 전체 바람 · 힘 지점 */
	Air air();

	/** 카메라까지의 거리(블록) */
	double distance(double x, double y, double z);

	/** 세계 시간(틱) */
	double time();

	/** 그 자리의 밝기 0 ~ 15 */
	double light(double x, double y, double z);
}
