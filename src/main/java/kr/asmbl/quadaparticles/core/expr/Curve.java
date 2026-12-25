/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.expr;

/**
 * 점을 곧은 선으로 이은 곡선. 양 끝 밖은 끝 값이다.
 *
 * @param xs 앞에서 뒤로 커진다 · 하나 넘게 있다
 */
public record Curve(double[] xs, double[] ys) {
	double at(double x) {
		int last = this.xs.length - 1;
		if (!(x > this.xs[0])) {
			return this.ys[0];
		}
		for (int i = 1; i <= last; i++) {
			if (x < this.xs[i]) {
				double part = (x - this.xs[i - 1]) / (this.xs[i] - this.xs[i - 1]);
				return this.ys[i - 1] + (this.ys[i] - this.ys[i - 1]) * part;
			}
		}
		return this.ys[last];
	}
}
