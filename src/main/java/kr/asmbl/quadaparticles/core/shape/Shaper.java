/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.shape;

import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.sim.Trace;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.Look.Facing;
import kr.asmbl.quadaparticles.core.spec.Look.Shape;
import kr.asmbl.quadaparticles.core.spec.Var;

/**
 * 파티클 하나를 네모들로 바꾼다. 게임도 시뮬 도구도 이것으로 그린다.
 * 배열을 돌려 쓰므로 스레드마다 하나씩 둔다 — {@link #pose} 다음에 {@link #draw} 를 부른다.
 */
public final class Shaper {
	/** 면에 딱 붙이면 블록 그림과 번갈아 깜빡인다 */
	private static final double OFF_SURFACE = 0.02;

	private final Pose pose = new Pose();
	/** 지금 그리는 면의 밝기 */
	private double shade = 1;
	/** 중심점을 옮기기 전의 자리 — 리본의 머리 */
	private final double[] head = new double[3];
	/** 닿은 면까지 당긴 만큼 */
	private final double[] shift = new double[3];
	private final double[] way = new double[3];

	private final double[][] points = new double[Look.MAX_TAIL + 2][3];
	private final double[][] sides = new double[Look.MAX_TAIL + 2][3];
	private final double[] along = new double[Look.MAX_TAIL + 2];

	/**
	 * 가운데에서 가장 먼 꼭짓점까지 — 화면 밖인지 볼 때 쓴다. 조금 넉넉하다.
	 *
	 * @param scale 부른 쪽이 준 크기
	 */
	public static double reach(SimParticle sim, double scale) {
		double size = most(sim, Var.SIZE) * scale;
		double width = size * most(sim, Var.WIDTH) * (1 + most(sim, Var.PIVOT_X));
		double longer = Math.max(sim.trace().step(0), sim.trace().step(1)) * most(sim, Var.STRETCH) / 2;
		double height = (size * most(sim, Var.HEIGHT) + longer) * (1 + most(sim, Var.PIVOT_Y));
		double reach = Math.sqrt(2 * width * width + height * height);
		return sim.look().shape() == Shape.RIBBON ? reach + sim.spread() : reach;
	}

	private static double most(SimParticle sim, Var var) {
		return Math.max(Math.abs(sim.between(var, 0)), Math.abs(sim.between(var, 1)));
	}

	/**
	 * 어디에 · 어느 쪽을 보고 · 얼마나 크게 놓이나.
	 *
	 * @param x 보는 이에서 잰 자리
	 * @return 다음에 부를 때까지만 맞는 값
	 */
	public Pose pose(SimParticle sim, double part, double scale, Eye eye, double x, double y, double z) {
		Pose pose = this.pose;
		Vec.set(this.head, x, y, z);
		Vec.set(this.shift, 0, 0, 0);
		face(sim, part, eye);
		Vec.add(this.head, this.shift, 1);
		Vec.spin(pose.right, pose.front, sim.between(Var.YAW, part));
		Vec.spin(pose.up, pose.front, sim.between(Var.PITCH, part));
		Vec.spin(pose.right, pose.up, sim.between(Var.ROLL, part));

		double size = sim.between(Var.SIZE, part) * scale;
		double longer = sim.trace().step(part) * sim.between(Var.STRETCH, part) / 2;
		pose.width = size * sim.between(Var.WIDTH, part);
		pose.height = size * sim.between(Var.HEIGHT, part);
		pose.height += pose.height < 0 ? -longer : longer;
		Vec.copy(this.head, pose.at);
		Vec.add(pose.at, pose.right, -sim.between(Var.PIVOT_X, part) * Math.abs(pose.width));
		Vec.add(pose.at, pose.up, -sim.between(Var.PIVOT_Y, part) * Math.abs(pose.height));
		return pose;
	}

	private void face(SimParticle sim, double part, Eye eye) {
		double[] right = this.pose.right;
		double[] up = this.pose.up;
		double[] front = this.pose.front;
		switch (sim.look().facing()) {
			case CAMERA -> {
				Vec.copy(eye.right(), right);
				Vec.copy(eye.up(), up);
				Vec.copy(eye.back(), front);
			}
			case CAMERA_Y -> {
				Vec.set(up, 0, 1, 0);
				Vec.set(right, eye.right()[0], 0, eye.right()[2]);
				if (!Vec.normalize(right)) {
					Vec.set(right, 1, 0, 0);
				}
				Vec.cross(right, up, front);
			}
			case CAMERA_POINT -> {
				toEye(this.head, eye, front);
				Vec.cross(eye.up(), front, right);
				if (!Vec.normalize(right)) {
					Vec.copy(eye.right(), right);
				}
				Vec.cross(front, right, up);
			}
			case FIXED -> {
				Vec.set(right, 1, 0, 0);
				Vec.set(up, 0, 1, 0);
				Vec.set(front, 0, 0, 1);
			}
			case VELOCITY -> {
				sim.trace().heading(part, up);
				toEye(this.head, eye, front);
				Vec.cross(up, front, right);
				if (!Vec.normalize(right)) {
					// 정면으로 날아온다 — 화면의 오른쪽에서 날아가는 쪽만큼을 뺀다
					Vec.copy(eye.right(), right);
					Vec.add(right, up, -Vec.dot(right, up));
					Vec.normalize(right);
				}
				Vec.cross(right, up, front);
			}
			case SURFACE -> {
				double gap = sim.surface(front);
				Vec.add(this.shift, front, OFF_SURFACE - gap);
				// 바닥 · 천장이면 그림의 위가 북쪽이다
				Vec.set(up, 0, front[1] == 0 ? 1 : 0, front[1] == 0 ? 0 : -1);
				Vec.cross(up, front, right);
			}
		}
	}

	private static void toEye(double[] from, Eye eye, double[] out) {
		Vec.set(out, -from[0], -from[1], -from[2]);
		if (!Vec.normalize(out)) {
			Vec.copy(eye.back(), out);
		}
	}

	/** 바로 앞의 {@link #pose} 대로 그린다. 아이템은 모델 대신 그 크기의 상자다 — 시뮬 도구의 자리표 */
	public void draw(SimParticle sim, double part, Eye eye, Mesh out) {
		Look look = sim.look();
		Pose at = this.pose;
		double wide = Math.abs(at.width);
		double high = Math.abs(at.height);
		switch (look.shape()) {
			case QUAD -> {
				for (int i = 0; i < look.planes(); i++) {
					Vec.spin(at.right, at.front, i == 0 ? 0 : Math.PI / look.planes());
					sheet(at.front, 0, at.right, wide, at.up, high, look.doubleSided(), out);
				}
			}
			case RIBBON -> ribbon(sim, part, eye, out);
			case BOX, ITEM -> {
				boolean both = look.shape() == Shape.BOX && look.doubleSided();
				boolean shades = look.shape() == Shape.ITEM || look.light() == Look.WORLD_LIGHT;
				side(at.front, wide, at.right, wide, at.up, high, both, shades, out);
				side(at.front, -wide, at.right, -wide, at.up, high, both, shades, out);
				side(at.right, wide, at.front, -wide, at.up, high, both, shades, out);
				side(at.right, -wide, at.front, wide, at.up, high, both, shades, out);
				side(at.up, high, at.right, wide, at.front, -wide, both, shades, out);
				side(at.up, -high, at.right, wide, at.front, wide, both, shades, out);
			}
		}
	}

	/** 상자의 한 면 — 블록처럼 위 1 · 남북 0.8 · 동서 0.6 · 아래 0.5 로 어둡고, 기울면 그 사이다. 스스로 빛나면 고르다 */
	private void side(double[] normal, double off, double[] right, double wide, double[] up, double high, boolean both, boolean shades, Mesh out) {
		if (shades) {
			double y = Math.signum(off) * normal[1];
			this.shade = 0.6 * normal[0] * normal[0] + (0.75 + 0.25 * y) * y * y + 0.8 * normal[2] * normal[2];
		}
		sheet(normal, off, right, wide, up, high, both, out);
		this.shade = 1;
	}

	/**
	 * 네모 한 장.
	 *
	 * @param off   가운데에서 normal 쪽으로 떨어진 만큼
	 * @param wide  반 폭 — 음수면 right 의 반대가 이 장의 오른쪽이다 · high 도 같다
	 */
	private void sheet(double[] normal, double off, double[] right, double wide, double[] up, double high, boolean both, Mesh out) {
		corner(normal, off, right, wide, up, -high, 1, 1, out);
		corner(normal, off, right, wide, up, high, 1, 0, out);
		corner(normal, off, right, -wide, up, high, 0, 0, out);
		corner(normal, off, right, -wide, up, -high, 0, 1, out);
		if (both) {
			corner(normal, off, right, -wide, up, -high, 0, 1, out);
			corner(normal, off, right, -wide, up, high, 0, 0, out);
			corner(normal, off, right, wide, up, high, 1, 0, out);
			corner(normal, off, right, wide, up, -high, 1, 1, out);
		}
	}

	private void corner(double[] normal, double off, double[] right, double x, double[] up, double y, int u, int v, Mesh out) {
		double[] at = this.pose.at;
		out.vertex(
				at[0] + normal[0] * off + right[0] * x + up[0] * y,
				at[1] + normal[1] * off + right[1] * x + up[1] * y,
				at[2] + normal[2] * off + right[2] * x + up[2] * y,
				this.pose.width < 0 ? 1 - u : u, this.pose.height < 0 ? 1 - v : v, 1, this.shade);
	}

	// ── 리본 ──

	private void ribbon(SimParticle sim, double part, Eye eye, Mesh out) {
		Look look = sim.look();
		int count = walk(sim.trace(), look.tail().ticks(), part, eye);
		if (count < 2) {
			return;
		}
		Facing facing = look.facing();
		boolean flat = facing == Facing.FIXED || facing == Facing.SURFACE;
		for (int i = 0; i < count; i++) {
			lean(i, count, flat, eye);
		}
		double left = (-1 - sim.between(Var.PIVOT_X, part)) * Math.abs(this.pose.width);
		double right = (1 - sim.between(Var.PIVOT_X, part)) * Math.abs(this.pose.width);
		for (int i = 0; i + 1 < count; i++) {
			edge(i + 1, right, 1, look.tail(), out);
			edge(i, right, 1, look.tail(), out);
			edge(i, left, 0, look.tail(), out);
			edge(i + 1, left, 0, look.tail(), out);
			if (look.doubleSided()) {
				edge(i + 1, left, 0, look.tail(), out);
				edge(i, left, 0, look.tail(), out);
				edge(i, right, 1, look.tail(), out);
				edge(i + 1, right, 1, look.tail(), out);
			}
		}
	}

	/**
	 * 머리부터 끝까지의 점과, 점마다의 자리(머리 0 · 끝 1).
	 *
	 * @return 점의 수
	 */
	private int walk(Trace trace, int ticks, double part, Eye eye) {
		int past = Math.min(trace.past(), ticks + 1);
		Vec.copy(this.head, this.points[0]);
		this.along[0] = 0;
		for (int i = 1; i <= past; i++) {
			trace.at(i, this.points[i]);
			this.along[i] = i - 1 + part;
		}
		if (past > ticks) {
			// 끝은 다음 자리 쪽으로 미끄러진다 — 안 그러면 틱마다 한 마디씩 툭 줄어든다
			trace.at(past - 1, this.way);
			for (int axis = 0; axis < 3; axis++) {
				this.points[past][axis] += (this.way[axis] - this.points[past][axis]) * part;
			}
			this.along[past] = ticks;
		}
		double length = this.along[past];
		for (int i = 1; i <= past; i++) {
			this.along[i] = length > 0 ? this.along[i] / length : 0;
			Vec.add(this.points[i], eye.at(), -1);
			Vec.add(this.points[i], this.shift, 1);
		}
		return length > 0 ? past + 1 : 0;
	}

	/** 점 하나에서 띠의 오른쪽을 정한다 — 앞뒤 점을 이은 쪽과 보는 쪽에 모두 직각이다 */
	private void lean(int i, int count, boolean flat, Eye eye) {
		double[] ahead = this.points[Math.max(0, i - 1)];
		double[] behind = this.points[Math.min(count - 1, i + 1)];
		Vec.set(this.way, ahead[0] - behind[0], ahead[1] - behind[1], ahead[2] - behind[2]);
		double[] normal = this.pose.front;
		if (!flat) {
			toEye(this.points[i], eye, normal);
		}
		Vec.cross(this.way, normal, this.sides[i]);
		if (!Vec.normalize(this.sides[i])) {
			if (i > 0) {
				Vec.copy(this.sides[i - 1], this.sides[i]);
			} else {
				Vec.copy(eye.right(), this.sides[i]);
			}
		}
	}

	private void edge(int i, double x, int u, Look.Tail tail, Mesh out) {
		double t = this.along[i];
		double wide = x * (1 + (tail.width() - 1) * t);
		double[] at = this.points[i];
		double[] side = this.sides[i];
		out.vertex(at[0] + side[0] * wide, at[1] + side[1] * wide, at[2] + side[2] * wide,
				this.pose.width < 0 ? 1 - u : u, this.pose.height < 0 ? 1 - t : t, 1 + (tail.alpha() - 1) * t, 1);
	}
}
