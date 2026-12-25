/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.Action;
import kr.asmbl.quadaparticles.core.spec.Program;
import kr.asmbl.quadaparticles.core.spec.Rule;
import kr.asmbl.quadaparticles.core.spec.Var;

/** 규칙을 위에서 아래로 보고 한다. */
final class Rules {
	static final int SAME = -1;
	private static final long CHILDREN = 0x5851F42D4C957F2DL;

	private final double[] v;
	private final Rng rng;
	/** 자식 몫의 난수 — 수식의 난수와 섞이지 않게 따로 둔다 */
	private final Rng childRng;
	/** 규칙마다 다시 할 수 있는 나이 */
	private final double[] readyAt;
	private boolean removed;
	private int turnTo;

	Rules(double[] v, Rng rng, long seed, int timers) {
		this.v = v;
		this.rng = rng;
		this.childRng = new Rng(seed ^ CHILDREN);
		this.readyAt = new double[timers];
	}

	boolean removed() {
		return this.removed;
	}

	/** @return 넘어갈 단계 · 그대로면 {@link #SAME} — 한 틱에 처음 정한 것만 듣는다 */
	int run(List<Rule> rules, double[] normal, Out out) {
		this.turnTo = SAME;
		double age = get(Var.AGE);
		for (Rule rule : rules) {
			boolean timed = rule.timer() != Rule.NO_TIMER;
			if (timed && age < this.readyAt[rule.timer()]) {
				continue;
			}
			double when = eval(rule.when());
			if (when == 0 || Double.isNaN(when)) {
				continue;
			}
			if (timed) {
				this.readyAt[rule.timer()] = age + rule.rest();
			}
			for (Action action : rule.actions()) {
				act(action, normal, out);
			}
			if (this.removed) {
				break;
			}
		}
		return this.turnTo;
	}

	private void act(Action action, double[] normal, Out out) {
		switch (action) {
			case Action.Remove() -> this.removed = true;
			case Action.Put(List<Program.Assign> values) -> {
				for (Program.Assign assign : values) {
					double value = eval(assign.value());
					if (Double.isFinite(value)) {
						this.v[assign.slot()] = value;
					}
				}
			}
			case Action.Turn(int phase) -> {
				if (this.turnTo == SAME) {
					this.turnTo = phase;
				}
			}
			case Action.Sound(String id, Expr volume, Expr pitch) -> {
				double loud = eval(volume);
				double high = eval(pitch);
				if (loud > 0 && Double.isFinite(loud) && Double.isFinite(high)) {
					out.sound(id, get(Var.X), get(Var.Y), get(Var.Z), loud, high);
				}
			}
			case Action.Notify(String name) -> out.happen("notify", name);
			case Action.Emit emit -> emit(emit, normal, out);
		}
	}

	private void emit(Action.Emit emit, double[] normal, Out out) {
		double count = Math.rint(eval(emit.count()));
		if (!(count >= 1)) {
			return;
		}
		double[] axis = switch (emit.toward()) {
			case UP -> new double[] {0, 1, 0};
			case VELOCITY -> Spray.unit(get(Var.XD), get(Var.YD), get(Var.ZD));
			case SURFACE -> normal;
			case GIVEN -> Spray.unit(eval(emit.way().get(0)), eval(emit.way().get(1)), eval(emit.way().get(2)));
		};
		double[] color = emit.givesColor() ? new double[] {get(Var.R), get(Var.G), get(Var.B)} : null;
		double carry = emit.givesVelocity() ? 1 : 0;
		for (int i = 0; i < Math.min(count, Limits.CHILDREN_PER_TICK); i++) {
			Spray spray = Spray.pick(emit.from(), emit.size().stream().mapToDouble(this::eval).toArray(), axis, this.childRng);
			double speed = eval(emit.speed());
			long seed = this.childRng.nextLong();
			Map<String, Double> vars = new HashMap<>();
			emit.vars().forEach((name, value) -> vars.put(name, eval(value)));
			double[] motion = {
				get(Var.X) + spray.offset()[0], get(Var.Y) + spray.offset()[1], get(Var.Z) + spray.offset()[2],
				spray.way()[0] * speed + get(Var.XD) * carry, spray.way()[1] * speed + get(Var.YD) * carry, spray.way()[2] * speed + get(Var.ZD) * carry
			};
			if (!Arrays.stream(motion).allMatch(Double::isFinite)) {
				continue;
			}
			if (!out.emit(new Child(emit.particle(), motion[0], motion[1], motion[2], motion[3], motion[4], motion[5], seed, vars, color))) {
				return;
			}
		}
	}

	private double eval(Expr expr) {
		return expr.eval(this.v, this.rng);
	}

	private double get(Var var) {
		return this.v[var.ordinal()];
	}
}
