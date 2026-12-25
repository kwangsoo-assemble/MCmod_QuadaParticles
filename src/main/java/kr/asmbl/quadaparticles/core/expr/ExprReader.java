/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.expr;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 글 → {@link Expr}. 문법은 QuadaAdvancedText 의 수식과 같다.
 *
 * <p>약한 것부터: {@code ? :} · {@code ||} · {@code &&} · 비교(참 1 · 거짓 0) · {@code + -} · {@code * / %} · 앞에 붙는 {@code - !} · {@code ^}
 */
public final class ExprReader {
	private static final Map<String, Double> CONSTANTS = Map.of("pi", Math.PI, "tau", Math.TAU);

	private final Map<String, Integer> slots;
	private final Map<String, Curve> curves;
	private final Set<Integer> used = new HashSet<>();
	private String text;
	private int pos;

	/**
	 * @param slots  이름 → 칸 번호 · 읽는 사이에 늘어나도 된다
	 * @param curves 이름 → 곡선
	 */
	public ExprReader(Map<String, Integer> slots, Map<String, Curve> curves) {
		this.slots = slots;
		this.curves = curves;
	}

	/** 수식의 낱말이라 값 이름으로 쓸 수 없나 */
	public static boolean isTaken(String name) {
		return CONSTANTS.containsKey(name) || Functions.has(name);
	}

	/** 수식에서 이름으로 읽히는 꼴인가 */
	public static boolean isName(String name) {
		return !name.isEmpty() && startsName(name.charAt(0)) && name.chars().allMatch(c -> insideName((char) c));
	}

	/** 지금까지 읽은 수식 가운데 이 칸을 쓰는 것이 있나 */
	public boolean uses(int slot) {
		return this.used.contains(slot);
	}

	public Expr read(String text) throws ExprException {
		this.text = text;
		this.pos = 0;
		Expr whole = choose();
		skipSpace();
		if (this.pos < text.length()) {
			throw new ExprException("여기부터 읽지 못했다: " + text.substring(this.pos), this.pos);
		}
		return whole;
	}

	private Expr choose() throws ExprException {
		Expr when = or();
		if (!eat("?")) {
			return when;
		}
		Expr yes = choose();
		expect(":", "? 뒤에 : 가 없다");
		return fold(new Expr.Choose(when, yes, choose()));
	}

	private Expr or() throws ExprException {
		Expr a = and();
		while (eat("||")) {
			a = fold(new Expr.Op2(a, and(), (x, y) -> x != 0 || y != 0 ? 1 : 0));
		}
		return a;
	}

	private Expr and() throws ExprException {
		Expr a = compare();
		while (eat("&&")) {
			a = fold(new Expr.Op2(a, compare(), (x, y) -> x != 0 && y != 0 ? 1 : 0));
		}
		return a;
	}

	private Expr compare() throws ExprException {
		Expr a = add();
		while (true) {
			if (eat("<=")) {
				a = fold(new Expr.Op2(a, add(), (x, y) -> x <= y ? 1 : 0));
			} else if (eat(">=")) {
				a = fold(new Expr.Op2(a, add(), (x, y) -> x >= y ? 1 : 0));
			} else if (eat("==")) {
				a = fold(new Expr.Op2(a, add(), (x, y) -> x == y ? 1 : 0));
			} else if (eat("!=")) {
				a = fold(new Expr.Op2(a, add(), (x, y) -> x != y ? 1 : 0));
			} else if (eat("<")) {
				a = fold(new Expr.Op2(a, add(), (x, y) -> x < y ? 1 : 0));
			} else if (eat(">")) {
				a = fold(new Expr.Op2(a, add(), (x, y) -> x > y ? 1 : 0));
			} else {
				return a;
			}
		}
	}

	private Expr add() throws ExprException {
		Expr a = multiply();
		while (true) {
			if (eat("+")) {
				a = fold(new Expr.Op2(a, multiply(), Double::sum));
			} else if (eat("-")) {
				a = fold(new Expr.Op2(a, multiply(), (x, y) -> x - y));
			} else {
				return a;
			}
		}
	}

	/** 0 으로 나누면 수가 아닌 값이 나온다 — 받는 쪽이 앞 값을 지킨다 */
	private Expr multiply() throws ExprException {
		Expr a = sign();
		while (true) {
			if (eat("*")) {
				a = fold(new Expr.Op2(a, sign(), (x, y) -> x * y));
			} else if (eat("/")) {
				a = fold(new Expr.Op2(a, sign(), (x, y) -> x / y));
			} else if (eat("%")) {
				a = fold(new Expr.Op2(a, sign(), Functions::mod));
			} else {
				return a;
			}
		}
	}

	private Expr sign() throws ExprException {
		if (eat("-")) {
			return fold(new Expr.Op1(sign(), x -> -x));
		}
		if (eat("+")) {
			return sign();
		}
		if (eat("!")) {
			return fold(new Expr.Op1(sign(), x -> x == 0 ? 1 : 0));
		}
		return power();
	}

	private Expr power() throws ExprException {
		Expr a = value();
		return eat("^") ? fold(new Expr.Op2(a, sign(), Math::pow)) : a;
	}

	private Expr value() throws ExprException {
		skipSpace();
		if (this.pos >= this.text.length()) {
			throw new ExprException("수식이 끝나 버렸다", this.pos);
		}
		char c = this.text.charAt(this.pos);
		if (eat("(")) {
			Expr inside = choose();
			expect(")", ") 가 없다");
			return inside;
		}
		if (Character.isDigit(c) || c == '.') {
			return number();
		}
		if (startsName(c)) {
			return named();
		}
		throw new ExprException("여기 올 수 없는 글자 " + c, this.pos);
	}

	private Expr number() throws ExprException {
		int start = this.pos;
		digits();
		if (this.pos < this.text.length() && (this.text.charAt(this.pos) == 'e' || this.text.charAt(this.pos) == 'E')) {
			int beforeExponent = this.pos++;
			if (this.pos < this.text.length() && (this.text.charAt(this.pos) == '+' || this.text.charAt(this.pos) == '-')) {
				this.pos++;
			}
			int exponent = this.pos;
			digits();
			if (this.pos == exponent) {
				this.pos = beforeExponent;
			}
		}
		String word = this.text.substring(start, this.pos);
		try {
			return new Expr.Num(Double.parseDouble(word));
		} catch (NumberFormatException e) {
			throw new ExprException("수가 아니다: " + word, start);
		}
	}

	private Expr named() throws ExprException {
		int start = this.pos;
		String name = name();
		if (eat("(")) {
			return name.equals("curve") ? curve() : call(name, start);
		}
		Double constant = CONSTANTS.get(name);
		if (constant != null) {
			return new Expr.Num(constant);
		}
		Integer slot = this.slots.get(name);
		if (slot == null) {
			throw new ExprException("모르는 이름 " + name, start);
		}
		this.used.add(slot);
		return new Expr.Slot(slot);
	}

	private Expr call(String name, int start) throws ExprException {
		List<Expr> args = new ArrayList<>();
		if (!eat(")")) {
			do {
				args.add(choose());
			} while (eat(","));
			expect(")", name + "( 를 닫는 ) 가 없다");
		}
		return fold(Functions.call(name, args, start));
	}

	/** curve(이름, 값) — 첫째 값은 수식이 아니라 곡선 이름이다 */
	private Expr curve() throws ExprException {
		skipSpace();
		int start = this.pos;
		String name = name();
		Curve curve = this.curves.get(name);
		if (curve == null) {
			throw new ExprException("모르는 곡선 " + name, start);
		}
		expect(",", "curve(이름, 값) 꼴로 적는다");
		Expr at = choose();
		expect(")", "curve( 를 닫는 ) 가 없다");
		return fold(new Expr.OnCurve(curve, at));
	}

	private static Expr fold(Expr e) {
		return e.constant() ? new Expr.Num(e.eval(null, null)) : e;
	}

	private String name() {
		int start = this.pos;
		while (this.pos < this.text.length() && insideName(this.text.charAt(this.pos))) {
			this.pos++;
		}
		return this.text.substring(start, this.pos);
	}

	private void digits() {
		while (this.pos < this.text.length() && (Character.isDigit(this.text.charAt(this.pos)) || this.text.charAt(this.pos) == '.')) {
			this.pos++;
		}
	}

	private void skipSpace() {
		while (this.pos < this.text.length() && Character.isWhitespace(this.text.charAt(this.pos))) {
			this.pos++;
		}
	}

	private boolean eat(String word) {
		skipSpace();
		if (!this.text.startsWith(word, this.pos)) {
			return false;
		}
		this.pos += word.length();
		return true;
	}

	private void expect(String word, String otherwise) throws ExprException {
		if (!eat(word)) {
			throw new ExprException(otherwise, this.pos);
		}
	}

	private static boolean startsName(char c) {
		return Character.isLetter(c) || c == '_';
	}

	private static boolean insideName(char c) {
		return Character.isLetterOrDigit(c) || c == '_';
	}
}
