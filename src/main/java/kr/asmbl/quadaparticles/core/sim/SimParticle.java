/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.List;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.Phase;
import kr.asmbl.quadaparticles.core.spec.Program;
import kr.asmbl.quadaparticles.core.spec.Program.Assign;
import kr.asmbl.quadaparticles.core.spec.Var;

/**
 * 파티클 하나의 셈. 게임도 시뮬 도구도 이것을 돌린다.
 *
 * <p>차례(중력 → 이동 → 마찰)와 수명은 바닐라와 같다 — 같은 숫자를 넣으면 같게 난다.
 */
public final class SimParticle {
	/** 하나가 너무 넓으면 온 월드를 견주게 된다 */
	private static final double MAX_APART = 4;

	private final Program program;
	private final double[] v;
	private final double[] before = new double[Var.DRAWN];
	private final Trace trace;
	private boolean lifetimeGiven;
	private boolean gravityGiven;
	private boolean speedGiven;
	private double scaleGiven = 1;
	private Rng rng;
	private Motion motion;
	private Rules rules;
	private int phase;
	private int nextPhase = Rules.SAME;
	private boolean dead;
	private Shift shift = Shift.NONE;
	private Shift shiftBefore = Shift.NONE;
	private long seed;
	private double apart;
	/** 이번 틱에 다른 파티클에 밀린 만큼 */
	private double[] push = Motion.NO_PUSH;
	private double[] brake = Motion.NO_PUSH;

	public SimParticle(Program program, double x, double y, double z, double xd, double yd, double zd) {
		this.program = program;
		this.phase = program.first();
		this.v = program.start().clone();
		this.trace = new Trace(program.tail());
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

	/** 지금 단계의 번호 */
	public int phase() {
		return this.phase;
	}

	/** 지금 단계의 모습 */
	public Look look() {
		return now().look();
	}

	/** 지나온 길 */
	public Trace trace() {
		return this.trace;
	}

	/** 지금 자리에서 가장 먼 꼬리까지 */
	public double spread() {
		return this.trace.spread(get(Var.X) + this.shift.x(), get(Var.Y) + this.shift.y(), get(Var.Z) + this.shift.z());
	}

	/**
	 * 마지막으로 닿은 면 — 아직이면 바닥으로 친다.
	 *
	 * @param normal 면이 향하는 쪽으로 채운다
	 * @return 파티클의 자리에서 면까지의 거리
	 */
	public double surface(double[] normal) {
		System.arraycopy(this.motion.normal(), 0, normal, 0, 3);
		return this.motion.gap();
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

	/** 지금 속도는 부른 쪽이 준 것이다 — birth 를 이긴다. 그 식이 부른 쪽 속도를 읽어 쓰면 식대로 한다 */
	public void giveSpeed() {
		this.speedGiven = true;
	}

	/** 부른 쪽이 준 크기 — 히트박스에 곱한다 */
	public void giveScale(double scale) {
		this.scaleGiven = scale;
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

	/**
	 * 이번 틱의 월드 자리는 셈의 자리에서 이만큼 옮겨져 있다 — {@link #birth} 나 {@link #tick} 바로 앞에 부른다.
	 *
	 * @param jumped 앞 자리와 잇지 않는다
	 */
	public void carry(Shift shift, boolean jumped) {
		this.shiftBefore = jumped ? shift : this.shift;
		this.shift = shift;
		if (jumped) {
			this.trace.forget();
		}
	}

	public boolean isBorn() {
		return this.rng != null;
	}

	public boolean isDead() {
		return this.dead;
	}

	/** @param collides 블록 · 물 · 엔티티에 닿나 */
	public void birth(long seed, SimWorld world, boolean collides) {
		this.seed = seed;
		this.rng = new Rng(seed);
		this.motion = new Motion(this.v, this.program.body(), (int) seed);
		this.rules = new Rules(this.v, this.rng, seed, this.program.timers());
		SimWorld here = this.shift.in(world);
		lookAround(here);
		run(this.program.keep(), false);
		for (Assign assign : this.program.birth()) {
			boolean given = this.lifetimeGiven && assign.slot() == Var.LIFETIME.ordinal()
					|| this.gravityGiven && assign.slot() == Var.GRAVITY.ordinal()
					|| this.speedGiven && !this.program.heedsSpeed() && Var.isSpeed(assign.slot());
			if (!given) {
				run(assign);
			}
		}
		if (!this.lifetimeGiven) {
			set(Var.LIFETIME, Math.max(1, Math.rint(get(Var.LIFETIME))));
		}
		this.motion.fit(this.rng, this.scaleGiven, now().touch(), here, collides);
		this.apart = room();
		// 첫 틱이 오기 전에 한 번 그려진다 — 그때의 모습
		run(now().tick(), true);
		remember();
		this.trace.start(get(Var.X) + this.shift.x(), get(Var.Y) + this.shift.y(), get(Var.Z) + this.shift.z(),
				get(Var.XD), get(Var.YD), get(Var.ZD));
	}

	public void tick(SimWorld world, Out out, boolean collides) {
		remember();
		double age = get(Var.AGE) + 1;
		double lifetime = get(Var.LIFETIME);
		if (age > lifetime) {
			this.dead = true;
			return;
		}
		if (this.nextPhase != Rules.SAME) {
			this.phase = this.nextPhase;
			set(Var.PHASE_AGE, 0);
			out.happen("phase", now().name());
		}
		Phase now = now();
		set(Var.AGE, age);
		set(Var.PHASE_AGE, get(Var.PHASE_AGE) + 1);
		set(Var.LIFE, age / lifetime);
		set(Var.BORN, age == 1 ? 1 : 0);
		set(Var.ENDING, age == lifetime ? 1 : 0);
		SimWorld here = this.shift.in(world);
		lookAround(here);
		run(now.tick(), false);

		Forces.push(this.v, this.rng, now.react(), here);
		for (int axis = 0; axis < 3; axis++) {
			this.v[Var.XD.ordinal() + axis] += this.brake[axis];
		}
		this.motion.fit(this.rng, this.scaleGiven, now.touch(), here, collides);
		this.motion.step(this.rng, now.touch(), here, collides, this.push);
		this.push = Motion.NO_PUSH;
		this.brake = Motion.NO_PUSH;
		this.apart = room();
		this.trace.move(this.before[Var.X.ordinal()] + this.shiftBefore.x(), this.before[Var.Y.ordinal()] + this.shiftBefore.y(),
				this.before[Var.Z.ordinal()] + this.shiftBefore.z(),
				get(Var.X) + this.shift.x(), get(Var.Y) + this.shift.y(), get(Var.Z) + this.shift.z());
		if (get(Var.TOUCHED) != 0) {
			out.happen("touch", null);
		}
		this.nextPhase = this.rules.run(now.rules(), this.motion.normal(), this.shift.from(out));
		this.dead = this.motion.ended() || this.rules.removed();
	}

	// ── 서로 밀기 ──

	/** 이보다 가까우면 민다 · 0 이면 끼지 않는다 */
	double apart() {
		return this.dead ? 0 : this.apart;
	}

	long seed() {
		return this.seed;
	}

	/**
	 * 월드 자리와 빠르기를 적어 준다.
	 *
	 * @return 수가 아닌 것이 섞였으면 false
	 */
	boolean whereabouts(double[] at, double[] speed) {
		at[0] = get(Var.X) + this.shift.x();
		at[1] = get(Var.Y) + this.shift.y();
		at[2] = get(Var.Z) + this.shift.z();
		speed[0] = get(Var.XD);
		speed[1] = get(Var.YD);
		speed[2] = get(Var.ZD);
		return Double.isFinite(at[0] + at[1] + at[2] + speed[0] + speed[1] + speed[2]);
	}

	/** 다음 틱에 비켜날 만큼과 속도에 더할 만큼 */
	void press(double[] push, double[] brake) {
		this.push = push;
		this.brake = brake;
	}

	private double room() {
		double room = now().react().apart().eval(this.v, this.rng);
		return room > 0 ? Math.min(room, MAX_APART) : 0;
	}

	private Phase now() {
		return this.program.phases().get(this.phase);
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
			double x = get(Var.X);
			double y = get(Var.Y);
			double z = get(Var.Z);
			set(var, switch (var) {
				case DISTANCE -> world.distance(x, y, z);
				case TIME -> world.time();
				case IN_WATER -> Double.isNaN(world.waterTop(x, y, z)) ? 0 : 1;
				default -> world.light(x, y, z);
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
}
