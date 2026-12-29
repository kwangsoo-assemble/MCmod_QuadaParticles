/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.expr;

import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/**
 * 수식 하나. 읽을 때 나무로 만들고 틱마다 셈만 한다.
 * 나무는 셈하는 도중의 값을 들고 있지 않다 — 어느 스레드에서 불러도 된다.
 */
public sealed interface Expr {
	/** @param v 칸마다의 값 */
	double eval(double[] v, Rng rng);

	/** 언제 셈해도 같은가 — 그러면 읽을 때 수 하나로 접는다 */
	default boolean constant() {
		return false;
	}

	/** 이 칸의 값을 읽나 */
	default boolean uses(int slot) {
		return false;
	}

	interface Three {
		double apply(double a, double b, double c);
	}

	record Num(double n) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			return this.n;
		}

		@Override
		public boolean constant() {
			return true;
		}
	}

	record Slot(int slot) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			return v[this.slot];
		}

		@Override
		public boolean uses(int slot) {
			return this.slot == slot;
		}
	}

	record Op1(Expr a, DoubleUnaryOperator op) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			return this.op.applyAsDouble(this.a.eval(v, rng));
		}

		@Override
		public boolean constant() {
			return this.a.constant();
		}

		@Override
		public boolean uses(int slot) {
			return this.a.uses(slot);
		}
	}

	record Op2(Expr a, Expr b, DoubleBinaryOperator op) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			return this.op.applyAsDouble(this.a.eval(v, rng), this.b.eval(v, rng));
		}

		@Override
		public boolean constant() {
			return this.a.constant() && this.b.constant();
		}

		@Override
		public boolean uses(int slot) {
			return this.a.uses(slot) || this.b.uses(slot);
		}
	}

	record Op3(Expr a, Expr b, Expr c, Three op) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			return this.op.apply(this.a.eval(v, rng), this.b.eval(v, rng), this.c.eval(v, rng));
		}

		@Override
		public boolean constant() {
			return this.a.constant() && this.b.constant() && this.c.constant();
		}

		@Override
		public boolean uses(int slot) {
			return this.a.uses(slot) || this.b.uses(slot) || this.c.uses(slot);
		}
	}

	record Choose(Expr when, Expr yes, Expr no) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			return this.when.eval(v, rng) != 0 ? this.yes.eval(v, rng) : this.no.eval(v, rng);
		}

		@Override
		public boolean constant() {
			return this.when.constant() && this.yes.constant() && this.no.constant();
		}

		@Override
		public boolean uses(int slot) {
			return this.when.uses(slot) || this.yes.uses(slot) || this.no.uses(slot);
		}
	}

	record Rand(Expr from, Expr to) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			double low = this.from.eval(v, rng);
			double high = this.to.eval(v, rng);
			return low + (high - low) * rng.next();
		}

		@Override
		public boolean uses(int slot) {
			return this.from.uses(slot) || this.to.uses(slot);
		}
	}

	record OnCurve(Curve curve, Expr at) implements Expr {
		@Override
		public double eval(double[] v, Rng rng) {
			return this.curve.at(this.at.eval(v, rng));
		}

		@Override
		public boolean constant() {
			return this.at.constant();
		}

		@Override
		public boolean uses(int slot) {
			return this.at.uses(slot);
		}
	}
}
