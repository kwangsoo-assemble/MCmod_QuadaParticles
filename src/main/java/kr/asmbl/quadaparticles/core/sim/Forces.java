/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.React;
import kr.asmbl.quadaparticles.core.spec.Var;

/** 바깥에서 미는 힘 — 바람 · 힘 지점 · 지나가는 엔티티. */
final class Forces {
	private static final double SCATTER_REACH = 1.5;
	/** 바로 옆을 지나갈 때 한 틱에 따라붙는 정도 */
	private static final double SCATTER_RATE = 0.3;
	private static final double SCATTER_ALONG = 0.8;
	private static final double SCATTER_ASIDE = 0.6;
	private static final double SCATTER_UP = 0.3;
	private static final double STANDING = 0.01;

	private static final int X = Var.X.ordinal();
	private static final int Y = Var.Y.ordinal();
	private static final int Z = Var.Z.ordinal();
	private static final int XD = Var.XD.ordinal();
	private static final int YD = Var.YD.ordinal();
	private static final int ZD = Var.ZD.ordinal();

	private Forces() {
	}

	static void push(double[] v, Rng rng, React react, SimWorld world) {
		Air air = world.air();
		if (air.xd() != 0 || air.yd() != 0 || air.zd() != 0) {
			// 마찰은 멈춘 공기에 끌리는 것이다 — 공기가 움직이면 그 빠르기로 끌린다
			double drag = react.wind().eval(v, rng) * (1 - v[Var.FRICTION.ordinal()]);
			add(v, air.xd() * drag, air.yd() * drag, air.zd() * drag);
		}
		if (!air.pulls().isEmpty()) {
			double much = react.force().eval(v, rng);
			for (Air.Pull pull : air.pulls()) {
				pull(v, pull, much);
			}
		}
		if (!(react.scatter() instanceof Expr.Num(double none) && none == 0)) {
			double much = react.scatter().eval(v, rng);
			for (Passer passer : world.passers()) {
				scatter(v, passer, much);
			}
		}
	}

	private static void pull(double[] v, Air.Pull pull, double much) {
		double dx = pull.x() - v[X];
		double dy = pull.y() - v[Y];
		double dz = pull.z() - v[Z];
		double far = Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (far > 0 && far < pull.radius()) {
			double each = pull.power() * much * (1 - far / pull.radius()) / far;
			add(v, dx * each, dy * each, dz * each);
		}
	}

	/** 지나가는 몸이 만든 바람 — 가는 쪽으로 끌리고 옆과 위로 흩어진다 */
	private static void scatter(double[] v, Passer passer, double much) {
		double speed = Math.sqrt(passer.xd() * passer.xd() + passer.yd() * passer.yd() + passer.zd() * passer.zd());
		if (speed < STANDING) {
			return;
		}
		double[] box = passer.box();
		double gap = Math.sqrt(square(outside(v[X], box[0], box[3])) + square(outside(v[Y], box[1], box[4])) + square(outside(v[Z], box[2], box[5])));
		if (gap >= SCATTER_REACH) {
			return;
		}
		double sideX = v[X] - (box[0] + box[3]) / 2;
		double sideZ = v[Z] - (box[2] + box[5]) / 2;
		double side = Math.sqrt(sideX * sideX + sideZ * sideZ);
		double aside = side > 0 ? speed * SCATTER_ASIDE / side : 0;
		double rate = Math.clamp(much * SCATTER_RATE * (1 - gap / SCATTER_REACH), 0, 1);
		add(v, (passer.xd() * SCATTER_ALONG + sideX * aside - v[XD]) * rate,
				(passer.yd() * SCATTER_ALONG + speed * SCATTER_UP - v[YD]) * rate,
				(passer.zd() * SCATTER_ALONG + sideZ * aside - v[ZD]) * rate);
	}

	private static double outside(double at, double low, double high) {
		return at < low ? low - at : Math.max(0, at - high);
	}

	private static double square(double a) {
		return a * a;
	}

	/** 수가 아닌 힘은 버린다 — 한 번 섞이면 자리까지 못 쓰게 된다 */
	private static void add(double[] v, double x, double y, double z) {
		if (Double.isFinite(x + y + z)) {
			v[XD] += x;
			v[YD] += y;
			v[ZD] += z;
		}
	}
}
