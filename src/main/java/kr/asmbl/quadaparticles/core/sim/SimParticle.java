/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.List;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.Program;
import kr.asmbl.quadaparticles.core.spec.Program.Assign;
import kr.asmbl.quadaparticles.core.spec.Var;

/**
 * 파티클 하나의 셈. 게임도 시뮬 도구도 이것을 돌린다.
 *
 * <p>차례(중력 → 이동 → 마찰)와 수명은 바닐라와 같다 — 같은 숫자를 넣으면 같게 난다.
 */
public final class SimParticle {
	private static final double GRAVITY_PER_TICK = 0.04;
	private static final double GROUND_FRICTION = 0.7;
	private static final double HALF_WIDTH = 0.1;
	/** 바닐라처럼 이보다 빠르면 블록을 안 본다 — 훑을 블록이 너무 많다 */
	private static final double MAX_COLLIDING_SPEED = 100;

	private final Program program;
	private final double[] v;
	private final double[] before = new double[Var.DRAWN];
	private boolean lifetimeGiven;
	private boolean gravityGiven;
	private Rng rng;
	private boolean dead;

	public SimParticle(Program program, double x, double y, double z, double xd, double yd, double zd) {
		this.program = program;
		this.v = program.start().clone();
		set(Var.X, x);
		set(Var.Y, y);
		set(Var.Z, z);
		set(Var.XD, xd);
		set(Var.YD, yd);
		set(Var.ZD, zd);
	}

	public double get(Var var) {
		return this.v[var.ordinal()];
	}

	public void set(Var var, double value) {
		this.v[var.ordinal()] = value;
	}

	/** 앞 틱과 이번 틱 사이의 값 */
	public double between(Var var, double part) {
		double from = this.before[var.ordinal()];
		return from + (this.v[var.ordinal()] - from) * part;
	}

	/** 그림이 count 장일 때 몇 번째인가 — 넘치면 처음부터 되풀이한다 */
	public int frame(int count) {
		return Math.floorMod((int) Math.floor(get(Var.FRAME)), count);
	}

	/** 부른 쪽이 준 수명 — 파일의 birth 를 이긴다 */
	public void giveLifetime(int ticks) {
		this.lifetimeGiven = true;
		set(Var.LIFETIME, ticks);
	}

	/** 부른 쪽이 준 중력 — birth 를 이기고 tick 에는 진다 */
	public void giveGravity(double gravity) {
		this.gravityGiven = true;
		set(Var.GRAVITY, gravity);
	}

	/** @return 파일의 vars 에 없는 이름이면 false */
	public boolean setVar(String name, double value) {
		Integer slot = this.program.vars().get(name);
		if (slot == null) {
			return false;
		}
		this.v[slot] = value;
		return true;
	}

	/** @return 파일의 vars 에 없는 이름이면 NaN */
	public double getVar(String name) {
		Integer slot = this.program.vars().get(name);
		return slot == null ? Double.NaN : this.v[slot];
	}

	public boolean isBorn() {
		return this.rng != null;
	}

	public boolean isDead() {
		return this.dead;
	}

	public void birth(long seed, SimWorld world) {
		this.rng = new Rng(seed);
		lookAround(world);
		run(this.program.keep(), false);
		for (Assign assign : this.program.birth()) {
			boolean given = this.lifetimeGiven && assign.slot() == Var.LIFETIME.ordinal()
					|| this.gravityGiven && assign.slot() == Var.GRAVITY.ordinal();
			if (!given) {
				run(assign);
			}
		}
		if (!this.lifetimeGiven) {
			set(Var.LIFETIME, Math.max(1, Math.rint(get(Var.LIFETIME))));
		}
		// 첫 틱이 오기 전에 한 번 그려진다 — 그때의 모습
		run(this.program.tick(), true);
		remember();
	}

	public void tick(SimWorld world, boolean collides) {
		remember();
		double age = get(Var.AGE) + 1;
		double lifetime = get(Var.LIFETIME);
		if (age > lifetime) {
			this.dead = true;
			return;
		}
		set(Var.AGE, age);
		set(Var.LIFE, age / lifetime);
		set(Var.BORN, age == 1 ? 1 : 0);
		set(Var.ENDING, age == lifetime ? 1 : 0);
		lookAround(world);
		run(this.program.tick(), false);

		this.v[Var.YD.ordinal()] -= GRAVITY_PER_TICK * get(Var.GRAVITY);
		move(world, collides);
		double friction = get(Var.FRICTION);
		double sideways = get(Var.ON_GROUND) != 0 ? friction * GROUND_FRICTION : friction;
		this.v[Var.XD.ordinal()] *= sideways;
		this.v[Var.YD.ordinal()] *= friction;
		this.v[Var.ZD.ordinal()] *= sideways;
	}

	private void remember() {
		System.arraycopy(this.v, 0, this.before, 0, this.before.length);
	}

	private void lookAround(SimWorld world) {
		double xd = get(Var.XD);
		double yd = get(Var.YD);
		double zd = get(Var.ZD);
		set(Var.SPEED, Math.sqrt(xd * xd + yd * yd + zd * zd));
		for (Var var : this.program.around()) {
			set(var, switch (var) {
				case DISTANCE -> world.distance(get(Var.X), get(Var.Y), get(Var.Z));
				case TIME -> world.time();
				default -> world.light(get(Var.X), get(Var.Y), get(Var.Z));
			});
		}
	}

	private void run(List<Assign> assigns, boolean onlyLook) {
		for (Assign assign : assigns) {
			if (!onlyLook || assign.look()) {
				run(assign);
			}
		}
	}

	/** 수가 아닌 결과(0 으로 나누기)는 버리고 앞 값을 지킨다 */
	private void run(Assign assign) {
		double value = assign.value().eval(this.v, this.rng);
		if (Double.isFinite(value)) {
			this.v[assign.slot()] = value;
		}
	}

	private void move(SimWorld world, boolean collides) {
		double xd = get(Var.XD);
		double yd = get(Var.YD);
		double zd = get(Var.ZD);
		double length = xd * xd + yd * yd + zd * zd;
		if (!collides || length == 0 || length >= MAX_COLLIDING_SPEED * MAX_COLLIDING_SPEED) {
			this.v[Var.X.ordinal()] += xd;
			this.v[Var.Y.ordinal()] += yd;
			this.v[Var.Z.ordinal()] += zd;
			set(Var.ON_GROUND, 0);
			return;
		}
		double[] move = {xd, yd, zd};
		world.collide(get(Var.X), get(Var.Y), get(Var.Z), HALF_WIDTH, move);
		this.v[Var.X.ordinal()] += move[0];
		this.v[Var.Y.ordinal()] += move[1];
		this.v[Var.Z.ordinal()] += move[2];
		set(Var.ON_GROUND, move[1] != yd && yd < 0 ? 1 : 0);
		if (move[0] != xd) {
			set(Var.XD, 0);
		}
		if (move[1] != yd) {
			set(Var.YD, 0);
		}
		if (move[2] != zd) {
			set(Var.ZD, 0);
		}
	}
}
