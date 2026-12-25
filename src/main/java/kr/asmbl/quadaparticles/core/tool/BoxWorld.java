/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.tool;

import java.util.List;
import kr.asmbl.quadaparticles.core.sim.SimWorld;

/**
 * 게임 없이 돌릴 때의 월드 — 상자 몇 개뿐이다.
 *
 * @param boxes 상자마다 {x0, y0, z0, x1, y1, z1}
 * @param eye   카메라 자리
 */
record BoxWorld(List<double[]> boxes, double[] eye, double time, double light) implements SimWorld {
	private static final double TOUCH = 1.0E-7;

	/** 바닐라와 같은 차례 — 위아래를 먼저, 그다음 더 많이 가는 쪽 */
	@Override
	public void collide(double x, double y, double z, double half, double[] move) {
		double[] at = {x, y, z};
		int far = Math.abs(move[0]) < Math.abs(move[2]) ? 2 : 0;
		for (int axis : new int[] {1, far, 2 - far}) {
			for (double[] box : this.boxes) {
				move[axis] = shorten(at, half, axis, move[axis], box);
			}
			at[axis] += move[axis];
		}
	}

	private static double shorten(double[] at, double half, int axis, double move, double[] box) {
		for (int other = 0; other < 3; other++) {
			if (other != axis && (at[other] + half <= box[other] + TOUCH || at[other] - half >= box[other + 3] - TOUCH)) {
				return move;
			}
		}
		if (move > 0 && at[axis] + half <= box[axis] + TOUCH) {
			return Math.min(move, box[axis] - at[axis] - half);
		}
		if (move < 0 && at[axis] - half >= box[axis + 3] - TOUCH) {
			return Math.max(move, box[axis + 3] - at[axis] + half);
		}
		return move;
	}

	@Override
	public double distance(double x, double y, double z) {
		return Math.sqrt((x - this.eye[0]) * (x - this.eye[0]) + (y - this.eye[1]) * (y - this.eye[1]) + (z - this.eye[2]) * (z - this.eye[2]));
	}

	@Override
	public double light(double x, double y, double z) {
		return this.light;
	}
}
