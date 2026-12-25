/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.List;
import java.util.function.Function;

/** 세워진 상자끼리의 셈. 상자는 {x0, y0, z0, x1, y1, z1} 이다. */
public final class Boxes {
	private static final double TOUCH = 1.0E-7;

	private Boxes() {
	}

	/**
	 * 상자를 옮기려 할 때 다른 것들에 막히는 만큼 줄인다. 이미 겹친 것은 막지 않는다.
	 *
	 * @param boxOf 다른 것의 상자
	 */
	public static <T> void collide(List<T> others, Function<T, double[]> boxOf, double x, double y, double z, double half, double height, double[] move) {
		double[] box = {x - half, y, z - half, x + half, y + height, z + half};
		// 바닐라와 같은 차례 — 위아래를 먼저, 그다음 더 많이 가는 쪽
		int far = Math.abs(move[0]) < Math.abs(move[2]) ? 2 : 0;
		for (int axis : new int[] {1, far, 2 - far}) {
			for (T other : others) {
				move[axis] = shorten(box, axis, move[axis], boxOf.apply(other));
			}
			box[axis] += move[axis];
			box[axis + 3] += move[axis];
		}
	}

	private static double shorten(double[] box, int axis, double move, double[] other) {
		for (int side = 0; side < 3; side++) {
			if (side != axis && (box[side + 3] <= other[side] + TOUCH || box[side] >= other[side + 3] - TOUCH)) {
				return move;
			}
		}
		if (move > 0 && box[axis + 3] <= other[axis] + TOUCH) {
			return Math.min(move, other[axis] - box[axis + 3]);
		}
		if (move < 0 && box[axis] >= other[axis + 3] - TOUCH) {
			return Math.max(move, other[axis + 3] - box[axis]);
		}
		return move;
	}

	static boolean overlap(double x, double y, double z, double half, double height, double[] other) {
		return x + half > other[0] && x - half < other[3]
				&& y + height > other[1] && y < other[4]
				&& z + half > other[2] && z - half < other[5];
	}
}
