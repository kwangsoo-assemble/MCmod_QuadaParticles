/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.Body;
import kr.asmbl.quadaparticles.core.spec.Touch;
import kr.asmbl.quadaparticles.core.spec.Touch.Response;
import kr.asmbl.quadaparticles.core.spec.Touch.Water;
import kr.asmbl.quadaparticles.core.spec.Var;

/**
 * 중력 → 이동 → 마찰, 그리고 닿음.
 * 바닐라의 이동은 땅에 한 번 닿으면 영영 멈춘다 — 튕기고 미끄러지려고 새로 쓴다.
 */
final class Motion {
	static final double[] NO_PUSH = new double[3];

	private static final double GRAVITY_PER_TICK = 0.04;
	/** 바닐라처럼 이보다 빠르면 블록을 안 본다 — 훑을 블록이 너무 많다 */
	private static final double MAX_COLLIDING_SPEED = 100;
	/** 이보다 멀면 닿음을 안 본다 */
	private static final double FAR = 64;
	/** 이만큼도 안 막혔으면 셈의 찌꺼기다 — 바닐라는 1e-7 아래의 움직임을 0 으로 만든다 */
	private static final double HIT = 1.0E-7;
	private static final double STILL = 1.0E-4;
	/** 앉거나 붙은 것은 이 틱마다만 아직 받쳐 주는지 본다 */
	private static final int LOOK_EVERY = 10;
	private static final double PROBE = 0.02;

	private static final double FLOAT_BAND = 0.05;
	private static final double FLOW_SPEED = 0.07;

	private static final int X = Var.X.ordinal();
	private static final int Y = Var.Y.ordinal();
	private static final int Z = Var.Z.ordinal();
	private static final int XD = Var.XD.ordinal();
	private static final int YD = Var.YD.ordinal();
	private static final int ZD = Var.ZD.ordinal();

	private final double[] v;
	private final Body body;
	private final int turn;
	private double width = Double.NaN;
	private double height = Double.NaN;
	/** 지금 닿아 있는 면 — 축마다 두 자리(음 · 양) */
	private int faces;
	private double[] normal = {0, 1, 0};
	private boolean stuck;
	private boolean resting;
	private boolean ended;

	/** @param turn 파티클마다 다른 수 — 한꺼번에 태어난 것들이 같은 틱에 발밑을 보지 않게 */
	Motion(double[] v, Body body, int turn) {
		this.v = v;
		this.body = body;
		this.turn = turn;
	}

	/** 마지막으로 닿은 면이 향하는 쪽 */
	double[] normal() {
		return this.normal;
	}

	/** 파티클의 자리에서 그 면까지 — 상자가 면에 딱 닿아 있다고 친다 */
	double gap() {
		double up = this.normal[1];
		double upright = this.body.center() ? this.height / 2 : up > 0 ? 0 : this.height;
		return number(up == 0 ? this.width / 2 : upright, 0);
	}

	/** 닿아서 사라지나 */
	boolean ended() {
		return this.ended;
	}

	/** 상자의 크기를 다시 셈한다 — 태어났거나 커졌으면 블록에 파묻히지 않게 자리를 민다 */
	void fit(Rng rng, double scale, Touch touch, SimWorld world, boolean collides) {
		double width = this.body.width().eval(this.v, rng) * scale;
		double height = this.body.height().eval(this.v, rng) * scale;
		if (!(width >= 0 && height >= 0) || width == this.width && height == this.height) {
			return;
		}
		this.width = width;
		this.height = height;
		if (!collides || !this.body.center() || touch.block() == Response.NONE) {
			return;
		}
		// 가운데 점에서 상자의 모서리까지 가 본다 — 모자란 만큼이 파묻힌 깊이다
		double lift = 0.01;
		double[] low = {-width / 2, -height / 2 - lift, -width / 2};
		double[] high = {width / 2, height / 2 - lift, width / 2};
		double[] wantLow = low.clone();
		double[] wantHigh = high.clone();
		world.collide(this.v[X], this.v[Y] + lift, this.v[Z], 0.001, 0.001, low);
		world.collide(this.v[X], this.v[Y] + lift, this.v[Z], 0.001, 0.001, high);
		for (int axis = 0; axis < 3; axis++) {
			double under = low[axis] - wantLow[axis];
			double over = wantHigh[axis] - high[axis];
			if (under > HIT != over > HIT) {
				this.v[X + axis] += under > HIT ? under : -over;
			}
		}
	}

	/** @param push 이번 틱에만 더 가는 만큼 — 속도에는 안 남는다 */
	void step(Rng rng, Touch touch, SimWorld world, boolean collides, double[] push) {
		set(Var.TOUCHED, 0);
		boolean near = collides && world.distance(this.v[X], this.v[Y], this.v[Z]) <= FAR;
		boolean look = near && Math.floorMod((int) get(Var.AGE) + this.turn, LOOK_EVERY) == 0;
		if (near && isTaken(touch, world)) {
			set(Var.TOUCHED, 1);
			this.ended = true;
		}

		if (this.stuck) {
			if (touch.block() == Response.STICK && !(look && isLoose(world))) {
				stop();
				return;
			}
			this.stuck = false;
		}
		boolean floats = near && touch.water() == Water.FLOAT && floats(world);
		double gravity = floats ? 0 : GRAVITY_PER_TICK * get(Var.GRAVITY);
		boolean sits = touch.block() == Response.SLIDE || touch.block() == Response.BOUNCE;
		if (this.resting && sits && !look && gravity > 0 && isStill() && push == NO_PUSH) {
			return;
		}

		this.v[YD] -= gravity;
		move(rng, touch, world, near, gravity, push);
		if (this.stuck) {
			return;
		}
		boolean grounded = get(Var.ON_GROUND) != 0;
		double friction = get(Var.FRICTION);
		double sideways = grounded ? friction * number(touch.groundFriction().eval(this.v, rng), 1) : friction;
		this.v[XD] *= sideways;
		this.v[YD] *= friction;
		this.v[ZD] *= sideways;
		this.resting = grounded && sits && isStill();
		if (this.resting) {
			stop();
		}
	}

	private void move(Rng rng, Touch touch, SimWorld world, boolean collides, double gravity, double[] push) {
		double[] want = {this.v[XD] + push[0], this.v[YD] + push[1], this.v[ZD] + push[2]};
		double fast = want[0] * want[0] + want[1] * want[1] + want[2] * want[2];
		double[] go = want.clone();
		double[] pastBlocks = go;
		if (collides && fast > 0 && fast < MAX_COLLIDING_SPEED * MAX_COLLIDING_SPEED) {
			double bottom = bottom();
			if (touch.block() != Response.NONE) {
				world.collide(this.v[X], bottom, this.v[Z], this.width / 2, this.height, go);
			}
			pastBlocks = go.clone();
			if (touch.entity() != Response.NONE) {
				Boxes.collide(world.passers(), Passer::box, this.v[X], bottom, this.v[Z], this.width / 2, this.height, go);
			}
		}

		int touching = 0;
		double hardest = 0;
		for (int axis = 0; axis < 3; axis++) {
			this.v[X + axis] += go[axis];
			if (Math.abs(want[axis] - go[axis]) <= HIT) {
				continue;
			}
			touching |= face(axis, want[axis]);
			double own = want[axis] - push[axis];
			if (Math.abs(want[axis]) > hardest) {
				hardest = Math.abs(want[axis]);
				this.normal = new double[3];
				this.normal[axis] = -Math.signum(want[axis]);
			}
			Response response = pastBlocks[axis] != go[axis] ? touch.entity() : touch.block();
			// 떠나던 것이 밀려서 닿았다 — 제 속도는 그대로 둔다
			boolean leaving = own * want[axis] < 0 && (response == Response.SLIDE || response == Response.BOUNCE);
			if (!leaving) {
				answer(rng, touch, response, axis, own, gravity);
			}
		}
		set(Var.TOUCHED, this.ended || (touching & ~this.faces) != 0 ? 1 : 0);
		set(Var.ON_GROUND, (touching & face(1, -1)) != 0 ? 1 : 0);
		this.faces = touching;
		if (this.stuck) {
			stop();
		}
	}

	private void answer(Rng rng, Touch touch, Response response, int axis, double speed, double gravity) {
		switch (response) {
			case BOUNCE -> {
				double back = -speed * number(touch.strength().eval(this.v, rng), 0);
				// 한 틱의 중력도 못 이기면 앉는다 — 안 그러면 땅에서 끝없이 떤다
				this.v[XD + axis] = axis == 1 && speed < 0 && back < gravity ? 0 : back;
			}
			case STICK -> this.stuck = true;
			case REMOVE -> this.ended = true;
			default -> this.v[XD + axis] = 0;
		}
	}

	/** 몸이나 물에 닿으면 사라지는 것이 지금 닿아 있나 */
	private boolean isTaken(Touch touch, SimWorld world) {
		if (touch.water() == Water.REMOVE && get(Var.IN_WATER) != 0) {
			return true;
		}
		return touch.entity() == Response.REMOVE && world.passers().stream().anyMatch(passer ->
				Boxes.overlap(this.v[X], bottom(), this.v[Z], this.width / 2, this.height, passer.box()));
	}

	/** 붙어 있던 블록이 없어졌나 */
	private boolean isLoose(SimWorld world) {
		double[] go = {-this.normal[0] * PROBE, -this.normal[1] * PROBE, -this.normal[2] * PROBE};
		double[] want = go.clone();
		world.collide(this.v[X], bottom(), this.v[Z], this.width / 2, this.height, go);
		for (int axis = 0; axis < 3; axis++) {
			if (Math.abs(want[axis] - go[axis]) > HIT) {
				return false;
			}
		}
		return true;
	}

	/** 물속이면 윗면으로 떠오르고 물살 쪽으로 끌린다 */
	private boolean floats(SimWorld world) {
		// 윗면에 다 오른 것도 물에 있는 것으로 친다 — 아니면 물 위에서 떤다
		double under = this.v[Y] - FLOAT_BAND;
		double top = world.waterTop(this.v[X], under, this.v[Z]);
		if (Double.isNaN(top)) {
			return false;
		}
		double[] flow = world.waterFlow(this.v[X], under, this.v[Z]);
		this.v[XD] += (flow[0] * FLOW_SPEED - this.v[XD]) * 0.2;
		this.v[ZD] += (flow[1] * FLOW_SPEED - this.v[ZD]) * 0.2;
		this.v[YD] += (Math.min(top - this.v[Y], 0.3) * 0.3 - this.v[YD]) * 0.3;
		return true;
	}

	private double bottom() {
		return this.body.center() ? this.v[Y] - this.height / 2 : this.v[Y];
	}

	private boolean isStill() {
		return Math.abs(this.v[XD]) < STILL && this.v[YD] == 0 && Math.abs(this.v[ZD]) < STILL;
	}

	private void stop() {
		this.v[XD] = 0;
		this.v[YD] = 0;
		this.v[ZD] = 0;
	}

	private static int face(int axis, double toward) {
		return 1 << axis * 2 + (toward > 0 ? 1 : 0);
	}

	private static double number(double value, double otherwise) {
		return Double.isFinite(value) ? value : otherwise;
	}

	private double get(Var var) {
		return this.v[var.ordinal()];
	}

	private void set(Var var, double value) {
		this.v[var.ordinal()] = value;
	}
}
