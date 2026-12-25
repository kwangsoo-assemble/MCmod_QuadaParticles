/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.shape;

/** 네모를 받는 곳 — 꼭짓점 넷이 모이면 한 장이다. 차례가 도는 쪽이 앞면이다. */
@FunctionalInterface
public interface Mesh {
	/**
	 * @param x     보는 이에서 잰 자리
	 * @param u     그림 안의 자리 0 ~ 1 · v 는 위가 0
	 * @param alpha 파티클의 투명도에 곱한다
	 * @param shade 파티클의 색에 곱한다 — 상자의 면마다 다르다
	 */
	void vertex(double x, double y, double z, double u, double v, double alpha, double shade);
}
