/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.Action.Shape;

/** 뿌리는 모양 안에서 자리와 날아갈 쪽을 하나 뽑는다. */
record Spray(double[] offset, double[] way) {
	/**
	 * @param size 모양의 크기
	 * @param axis 고리 · 원판 · 원뿔이 향하는 쪽 — 길이 1
	 */
	static Spray pick(Shape shape, double[] size, double[] axis, Rng rng) {
		return switch (shape) {
			case POINT -> new Spray(new double[3], anyWay(rng));
			case BOX -> new Spray(new double[] {(rng.next() - 0.5) * size[0], (rng.next() - 0.5) * size[1], (rng.next() - 0.5) * size[2]}, anyWay(rng));
			case LINE -> {
				double part = rng.next();
				yield new Spray(new double[] {part * size[0], part * size[1], part * size[2]}, anyWay(rng));
			}
			case BALL -> outward(anyWay(rng), size[0] * Math.cbrt(rng.next()));
			case SPHERE -> outward(anyWay(rng), size[0]);
			case RING -> outward(tilted(axis, 0, rng), size[0]);
			case DISC -> outward(tilted(axis, 0, rng), size[0] * Math.sqrt(rng.next()));
			case CONE -> {
				double edge = Math.cos(Math.clamp(size[0], 0, Math.PI));
				yield new Spray(new double[3], tilted(axis, edge + (1 - edge) * rng.next(), rng));
			}
		};
	}

	private static Spray outward(double[] way, double far) {
		return new Spray(new double[] {way[0] * far, way[1] * far, way[2] * far}, way);
	}

	private static double[] anyWay(Rng rng) {
		return tilted(new double[] {0, 1, 0}, rng.next() * 2 - 1, rng);
	}

	/** 축과 이루는 각의 cos 이 along 인 방향 가운데 하나 */
	private static double[] tilted(double[] axis, double along, Rng rng) {
		double turn = rng.next() * Math.TAU;
		double across = Math.sqrt(Math.max(0, 1 - along * along));
		// 축과 가장 안 나란한 좌표축에서 옆 방향을 만든다
		double[] a = Math.abs(axis[1]) < 0.9 ? unit(axis[2], 0, -axis[0]) : unit(0, -axis[2], axis[1]);
		double[] b = {axis[1] * a[2] - axis[2] * a[1], axis[2] * a[0] - axis[0] * a[2], axis[0] * a[1] - axis[1] * a[0]};
		double[] out = new double[3];
		for (int i = 0; i < 3; i++) {
			out[i] = axis[i] * along + (a[i] * Math.cos(turn) + b[i] * Math.sin(turn)) * across;
		}
		return out;
	}

	/** 길이 1 로 · 길이가 없으면 위 */
	static double[] unit(double x, double y, double z) {
		double length = Math.sqrt(x * x + y * y + z * z);
		return length > 1.0E-9 && Double.isFinite(length) ? new double[] {x / length, y / length, z / length} : new double[] {0, 1, 0};
	}
}
