/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.shape;

/** 파티클이 놓인 꼴 — 그림의 가운데 · 세 방향 · 반 크기 */
public final class Pose {
	/** 보는 이에서 잰 자리 */
	public final double[] at = new double[3];
	public final double[] right = new double[3];
	public final double[] up = new double[3];
	public final double[] front = new double[3];
	/** 음수면 그림을 그 방향으로 뒤집는다 · height 도 같다 */
	public double width;
	public double height;
}
