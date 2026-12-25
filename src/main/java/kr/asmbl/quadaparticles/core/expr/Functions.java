/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.expr;

import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/** 수식이 부르는 함수 — 이름과 뜻은 QuadaAdvancedText 와 같다. 각도는 라디안이다. */
final class Functions {
	private static final Map<String, DoubleUnaryOperator> ONE = Map.ofEntries(
			Map.entry("sin", Math::sin),
			Map.entry("cos", Math::cos),
			Map.entry("tan", Math::tan),
			Map.entry("abs", Math::abs),
			Map.entry("sign", Math::signum),
			Map.entry("floor", Math::floor),
			Map.entry("ceil", Math::ceil),
			Map.entry("round", Math::rint),
			Map.entry("fract", a -> a - Math.floor(a)),
			Map.entry("sqrt", a -> Math.sqrt(Math.max(0, a))),
			Map.entry("exp", Math::exp),
			Map.entry("rad", Math::toRadians),
			Map.entry("noise", Functions::noise));

	private static final Map<String, DoubleBinaryOperator> TWO = Map.of(
			"min", Math::min,
			"max", Math::max,
			"pow", Math::pow,
			"atan2", Math::atan2,
			"mod", Functions::mod,
			"step", (edge, a) -> a < edge ? 0 : 1,
			"hash", Functions::hash);

	private static final Map<String, Expr.Three> THREE = Map.of(
			"clamp", (a, low, high) -> Math.max(low, Math.min(high, a)),
			"mix", (a, b, part) -> a + (b - a) * part,
			"smoothstep", Functions::smoothstep);

	private Functions() {
	}

	static boolean has(String name) {
		return name.equals("rand") || name.equals("curve") || ONE.containsKey(name) || TWO.containsKey(name) || THREE.containsKey(name);
	}

	/** @param at 함수 이름이 적힌 자리 */
	static Expr call(String name, List<Expr> args, int at) throws ExprException {
		int wants;
		if (ONE.containsKey(name)) {
			wants = 1;
		} else if (TWO.containsKey(name) || name.equals("rand")) {
			wants = 2;
		} else if (THREE.containsKey(name)) {
			wants = 3;
		} else {
			throw new ExprException("모르는 함수 " + name, at);
		}
		if (args.size() != wants) {
			throw new ExprException(name + " 에는 값을 " + wants + "개 넣는다 - 적힌 것 " + args.size() + "개", at);
		}
		if (name.equals("rand")) {
			return new Expr.Rand(args.get(0), args.get(1));
		}
		return switch (wants) {
			case 1 -> new Expr.Op1(args.get(0), ONE.get(name));
			case 2 -> new Expr.Op2(args.get(0), args.get(1), TWO.get(name));
			default -> new Expr.Op3(args.get(0), args.get(1), args.get(2), THREE.get(name));
		};
	}

	/** 음수에서도 0 이상 — 각도와 되풀이가 끊기지 않게 */
	static double mod(double a, double b) {
		return a - b * Math.floor(a / b);
	}

	private static double smoothstep(double from, double to, double a) {
		double x = from == to ? (a < from ? 0 : 1) : Math.max(0, Math.min(1, (a - from) / (to - from)));
		return x * x * (3 - 2 * x);
	}

	/** 두 수로 정해지는 난수 0 ~ 1 */
	private static double hash(double a, double b) {
		long h = Double.doubleToLongBits(a * 0.618033988749895 + b * 12.9898 + 0.5);
		h ^= h >>> 33;
		h *= 0xff51afd7ed558ccdL;
		h ^= h >>> 33;
		h *= 0xc4ceb9fe1a85ec53L;
		h ^= h >>> 33;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** 부드럽게 이어지는 난수 0 ~ 1 — 정수마다 새 값 */
	private static double noise(double x) {
		double whole = Math.floor(x);
		double part = x - whole;
		double ease = part * part * (3 - 2 * part);
		return hash(whole, 7) * (1 - ease) + hash(whole + 1, 7) * ease;
	}
}
