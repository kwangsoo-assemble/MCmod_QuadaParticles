/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.shape;

/** 세 칸짜리 벡터 셈 — 프레임마다 수천 번 불려 새 배열을 만들지 않는다 */
final class Vec {
	private static final double TINY = 1.0E-6;

	private Vec() {
	}

	static void set(double[] out, double x, double y, double z) {
		out[0] = x;
		out[1] = y;
		out[2] = z;
	}

	static void copy(double[] from, double[] out) {
		System.arraycopy(from, 0, out, 0, 3);
	}

	static void add(double[] out, double[] way, double amount) {
		out[0] += way[0] * amount;
		out[1] += way[1] * amount;
		out[2] += way[2] * amount;
	}

	/** @param out a · b 와 다른 배열 */
	static void cross(double[] a, double[] b, double[] out) {
		out[0] = a[1] * b[2] - a[2] * b[1];
		out[1] = a[2] * b[0] - a[0] * b[2];
		out[2] = a[0] * b[1] - a[1] * b[0];
	}

	static double dot(double[] a, double[] b) {
		return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
	}

	/** @return 너무 짧아 쪽을 모르면 false */
	static boolean normalize(double[] v) {
		double length = Math.sqrt(dot(v, v));
		if (length < TINY) {
			return false;
		}
		v[0] /= length;
		v[1] /= length;
		v[2] /= length;
		return true;
	}

	/** 직각인 두 방향을 그 평면에서 함께 돌린다 — a 가 b 쪽으로 간다 */
	static void spin(double[] a, double[] b, double angle) {
		if (angle == 0) {
			return;
		}
		double cos = Math.cos(angle);
		double sin = Math.sin(angle);
		for (int axis = 0; axis < 3; axis++) {
			double was = a[axis];
			a[axis] = was * cos + b[axis] * sin;
			b[axis] = b[axis] * cos - was * sin;
		}
	}
}
