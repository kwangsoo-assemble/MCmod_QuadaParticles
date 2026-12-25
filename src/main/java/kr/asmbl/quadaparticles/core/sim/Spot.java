/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.function.IntPredicate;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.AutoRule.At;
import org.jspecify.annotations.Nullable;

/** 상자의 어디에서 나오나. 면의 번호는 축마다 둘 — x 의 음 · 양, y 의 음 · 양, z 의 음 · 양. */
public final class Spot {
	private static final int FACES = 6;
	private static final int BOTTOM = 2;
	private static final int TOP = 3;
	/** 면에서 이만큼 띄운다 — 바닐라가 블록의 면에서 낼 때와 같다 */
	private static final double OFF = 0.0625;

	private Spot() {
	}

	/**
	 * @param box  {x0, y0, z0, x1, y1, z1}
	 * @param open 그 면이 열려 있나 — 막힌 면에서는 안 나온다
	 * @return 나올 자리 · 나올 면이 모두 막혔으면 null
	 */
	public static double @Nullable [] pick(double[] box, At at, IntPredicate open, Rng rng) {
		double[] spot = new double[3];
		for (int axis = 0; axis < 3; axis++) {
			spot[axis] = box[axis] + (box[axis + 3] - box[axis]) * rng.next();
		}
		if (at == At.INSIDE) {
			return spot;
		}
		int face = switch (at) {
			case TOP -> open.test(TOP) ? TOP : -1;
			case BOTTOM -> open.test(BOTTOM) ? BOTTOM : -1;
			default -> anyFace(box, open, rng);
		};
		if (face < 0) {
			return null;
		}
		int axis = face / 2;
		spot[axis] = isUpper(face) ? box[axis + 3] + OFF : box[axis] - OFF;
		return spot;
	}

	/** 넓은 면일수록 자주 · 모두 막혔으면 -1 */
	private static int anyFace(double[] box, IntPredicate open, Rng rng) {
		double[] wide = new double[FACES];
		double all = 0;
		for (int face = 0; face < FACES; face++) {
			if (open.test(face)) {
				int a = (face / 2 + 1) % 3;
				int b = (face / 2 + 2) % 3;
				// 점이나 다름없는 상자도 어느 면이든 골라야 한다
				wide[face] = Math.max((box[a + 3] - box[a]) * (box[b + 3] - box[b]), 1.0E-6);
				all += wide[face];
			}
		}
		double left = all * rng.next();
		int last = -1;
		for (int face = 0; face < FACES; face++) {
			if (wide[face] > 0) {
				last = face;
				left -= wide[face];
				if (left < 0) {
					break;
				}
			}
		}
		return last;
	}

	/** 축의 큰 쪽을 보는 면인가 */
	public static boolean isUpper(int face) {
		return face % 2 == 1;
	}
}
