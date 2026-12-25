/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import kr.asmbl.quadaparticles.core.expr.Curve;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.expr.ExprException;
import kr.asmbl.quadaparticles.core.expr.ExprReader;
import kr.asmbl.quadaparticles.core.expr.Rng;
import org.junit.jupiter.api.Test;

class ExprTest {
	private static final Map<String, Integer> SLOTS = Map.of("a", 0, "b", 1);
	private static final Map<String, Curve> CURVES = Map.of("flash", new Curve(new double[] {0, 0.5, 1}, new double[] {0, 4, 2}));

	private static Expr read(String text) throws ExprException {
		return new ExprReader(SLOTS, CURVES).read(text);
	}

	private static void is(double want, String text) throws ExprException {
		assertEquals(want, read(text).eval(new double[] {3, 5}, new Rng(1)), 1.0E-9, text);
	}

	private static void fails(String part, int letter, String text) {
		String message = assertThrows(ExprException.class, () -> read(text)).getMessage();
		assertTrue(message.contains(part) && message.endsWith("(" + letter + "번째 글자)"), message);
	}

	@Test
	void keepsTheOrderOfOperations() throws ExprException {
		is(13, "a + b * 2");
		is(-9, "-a ^ 2");
		is(512, "2 ^ a ^ 2");
		is(0.125, "2 ^ -a");
		is(1, "a < b && !(a == b) || 0");
		is(7, "a > b ? 1 : a == 3 ? 7 : 9");
		is(2, "-a % b");
		is(1500, "1.5e3");
	}

	@Test
	void callsFunctions() throws ExprException {
		is(1, "sin(rad(90))");
		is(4, "mix(a, b, 0.5)");
		is(5, "clamp(9, a, b)");
		is(0, "sqrt(-4)");
		is(2, "curve(flash, 0.25)");
		is(3, "curve(flash, 0.75)");
		is(0, "curve(flash, -1)");
		is(2, "curve(flash, 9)");
	}

	@Test
	void sameSeedGivesSameNumbers() throws ExprException {
		Expr rand = read("rand(a, b)");
		Rng one = new Rng(7);
		Rng two = new Rng(7);
		double[] v = {3, 5};
		for (int i = 0; i < 100; i++) {
			double x = rand.eval(v, one);
			assertEquals(x, rand.eval(v, two));
			assertTrue(x >= 3 && x < 5);
		}
	}

	@Test
	void foldsWhatNeverChanges() throws ExprException {
		assertEquals(new Expr.Num(6), read("2 * max(1, 3)"));
		assertFalse(read("rand(1, 2)").constant());
	}

	@Test
	void pointsAtTheWrongLetter() {
		fails("모르는 이름 spni", 5, "a + spni");
		fails("모르는 함수 sine", 1, "sine(a)");
		fails("값을 2개", 5, "a + rand(1)");
		fails("모르는 곡선 a", 7, "curve(a, 1)");
		fails("여기부터 읽지 못했다", 3, "a = 1");
		fails(") 가 없다", 7, "(a + b");
		fails("수식이 끝나 버렸다", 4, "a +");
		fails("수가 아니다", 1, "1.2.3");
	}
}
