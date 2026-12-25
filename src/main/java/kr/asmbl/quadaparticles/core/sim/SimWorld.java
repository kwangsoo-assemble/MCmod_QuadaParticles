/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

/** 셈이 월드에 묻는 것 전부 — 게임과 시뮬 도구가 저마다 답한다. */
public interface SimWorld {
	/**
	 * 상자를 옮기려 할 때 블록에 막히는 만큼 줄인다.
	 *
	 * @param x    상자 가운데
	 * @param half 상자 한 변의 절반
	 * @param move 가려는 만큼 — 갈 수 있는 만큼으로 고쳐 쓴다
	 */
	void collide(double x, double y, double z, double half, double[] move);

	/** 카메라까지의 거리(블록) */
	double distance(double x, double y, double z);

	/** 세계 시간(틱) */
	double time();

	/** 그 자리의 밝기 0 ~ 15 */
	double light(double x, double y, double z);
}
