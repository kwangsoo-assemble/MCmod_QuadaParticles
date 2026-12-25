/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.expr.ExprException;
import kr.asmbl.quadaparticles.core.expr.ExprReader;
import org.jspecify.annotations.Nullable;

/** JSON 칸을 하나씩 읽는다. 틀린 곳은 모아 두고, 읽던 것은 기본값으로 이어 간다. */
final class Fields {
	private final List<String> problems = new ArrayList<>();
	private final ExprReader exprs;

	Fields(ExprReader exprs) {
		this.exprs = exprs;
	}

	List<String> problems() {
		return this.problems;
	}

	void wrong(String path, String what) {
		this.problems.add(path + ": " + what);
	}

	private void wrong(String path, String what, @Nullable JsonElement written) {
		wrong(path, what + " - 적힌 값 " + written);
	}

	// ── 값 하나 ──

	Expr expr(String path, JsonElement value) {
		if (isNumber(value)) {
			return new Expr.Num(value.getAsDouble());
		}
		if (isText(value)) {
			try {
				return this.exprs.read(value.getAsString());
			} catch (ExprException e) {
				wrong(path, e.getMessage());
			}
		} else {
			wrong(path, "숫자나 수식이어야 한다", value);
		}
		return new Expr.Num(0);
	}

	/** @param otherwise 안 적혔을 때 */
	Expr expr(JsonObject block, String path, String key, Expr otherwise) {
		JsonElement value = block.get(key);
		return value == null ? otherwise : expr(path + "." + key, value);
	}

	/** 숫자나 수식 count 개 */
	List<Expr> exprs(String path, JsonElement value, int count) {
		if (value instanceof JsonArray list && list.size() == count) {
			List<Expr> out = new ArrayList<>();
			for (int i = 0; i < count; i++) {
				out.add(expr(path + "[" + i + "]", list.get(i)));
			}
			return out;
		}
		wrong(path, "숫자나 수식 " + count + "개의 목록이어야 한다", value);
		return Stream.<Expr>generate(() -> new Expr.Num(0)).limit(count).toList();
	}

	double number(String path, JsonElement value) {
		if (isNumber(value)) {
			return value.getAsDouble();
		}
		wrong(path, "숫자여야 한다", value);
		return 0;
	}

	/** @return low ~ high 의 정수 · 틀렸으면 otherwise */
	int whole(String path, JsonElement value, int low, int high, int otherwise) {
		if (isNumber(value)) {
			double number = value.getAsDouble();
			if (number == Math.rint(number) && number >= low && number <= high) {
				return (int) number;
			}
		}
		wrong(path, low + " ~ " + high + " 정수여야 한다", value);
		return otherwise;
	}

	int whole(JsonObject block, String path, String key, int low, int high, int otherwise) {
		return block.has(key) ? whole(path + "." + key, block.get(key), low, high, otherwise) : otherwise;
	}

	/** 0 이상의 숫자 */
	double amount(JsonObject block, String path, String key, double otherwise) {
		JsonElement value = block.get(key);
		if (value == null) {
			return otherwise;
		}
		if (isNumber(value) && value.getAsDouble() >= 0) {
			return value.getAsDouble();
		}
		wrong(path + "." + key, "0 이상의 숫자여야 한다", value);
		return otherwise;
	}

	boolean flag(JsonObject block, String path, String key, boolean otherwise) {
		JsonElement value = block.get(key);
		if (value == null) {
			return otherwise;
		}
		if (value instanceof JsonPrimitive p && p.isBoolean()) {
			return p.getAsBoolean();
		}
		wrong(path + "." + key, "true 나 false 여야 한다", value);
		return otherwise;
	}

	/** @return 빈 글이면 틀린 것이다 */
	String text(JsonObject block, String path, String key) {
		JsonElement value = block.get(key);
		if (isText(value) && !value.getAsString().isBlank()) {
			return value.getAsString();
		}
		wrong(path + "." + key, "글자로 적어야 한다", value);
		return "";
	}

	/** 낱말 하나 — can 의 이름을 소문자로 적은 것 */
	<E extends Enum<E>> E word(JsonObject block, String path, String key, E otherwise, Collection<E> can) {
		JsonElement value = block.get(key);
		if (value == null) {
			return otherwise;
		}
		for (E each : can) {
			if (isText(value) && wordOf(each).equals(value.getAsString())) {
				return each;
			}
		}
		wrong(path + "." + key, words(can) + " 가운데 하나여야 한다", value);
		return otherwise;
	}

	static String wordOf(Enum<?> each) {
		return each.name().toLowerCase(Locale.ROOT);
	}

	static String words(Collection<? extends Enum<?>> all) {
		return all.stream().map(Fields::wordOf).collect(Collectors.joining(" · "));
	}

	// ── 묶음 ──

	/** @return 안 적혔거나 틀렸으면 빈 묶음 */
	JsonObject child(JsonObject parent, String path, String key) {
		JsonElement value = parent.get(key);
		return value == null ? new JsonObject() : object(path + "." + key, value);
	}

	JsonObject object(String path, JsonElement value) {
		if (value instanceof JsonObject object) {
			return object;
		}
		wrong(path, "묶음({ })이어야 한다", value);
		return new JsonObject();
	}

	void onlyKeys(JsonObject object, String path, Set<String> known) {
		for (String key : object.keySet()) {
			if (!known.contains(key)) {
				wrong(path + "." + key, "이 판이 모르는 칸이다 - 아는 것 " + String.join(" ", new TreeSet<>(known)));
			}
		}
	}

	static boolean isNumber(@Nullable JsonElement value) {
		return value instanceof JsonPrimitive p && p.isNumber();
	}

	static boolean isText(@Nullable JsonElement value) {
		return value instanceof JsonPrimitive p && p.isString();
	}
}
