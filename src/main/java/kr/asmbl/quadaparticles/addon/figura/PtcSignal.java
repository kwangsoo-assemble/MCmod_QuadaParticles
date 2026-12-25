/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import kr.asmbl.quadaparticles.api.Burst;
import org.jspecify.annotations.Nullable;

/**
 * `/ptc` 신호의 내용을 읽는다 — {id, pos: [x, y, z], sub: {…}, key}.
 * 값은 아무 꼴로나 온다. 틀린 칸은 안 적은 것으로 친다 — 아바타 템플릿 customParticles.lua 와 같다.
 */
public final class PtcSignal {
	private interface Three {
		void take(double x, double y, double z);
	}

	private PtcSignal() {
	}

	/**
	 * @param names 옛 꼴 이름을 요즘 꼴로
	 * @return 무엇을 어디에 낼지가 없으면 null
	 */
	public static @Nullable Burst read(JsonElement data, UnaryOperator<String> names) {
		if (!(data instanceof JsonObject all) || !isText(all.get("id"))) {
			return null;
		}
		double[] at = three(all.get("pos"));
		if (at == null) {
			return null;
		}
		Burst burst = Burst.of(names.apply(all.get("id").getAsString()), at[0], at[1], at[2]);
		if (all.get("sub") instanceof JsonObject sub) {
			number(sub, "amount", amount -> burst.amount((int) Math.floor(amount)));
			three(sub, "spread", burst::spread);
			three(sub, "vel", burst::velocity);
			three(sub, "vel_spread", burst::velocitySpread);
			number(sub, "seed", burst::seed);
			color(sub.get("color"), burst);
			number(sub, "gravity", gravity -> burst.gravity(gravity.floatValue()));
			number(sub, "lifetime", ticks -> burst.lifetime((int) Math.floor(ticks)));
			if (sub.get("physics") instanceof JsonPrimitive physics && physics.isBoolean()) {
				burst.physics(physics.getAsBoolean());
			}
			number(sub, "power", power -> burst.power(power.floatValue()));
			if (sub.get("vars") instanceof JsonObject vars) {
				vars.keySet().forEach(name -> number(vars, name, value -> burst.var(name, value)));
			}
			if (sub.get("tag") instanceof JsonPrimitive tag) {
				burst.tag(tag.getAsString());
			}
		}
		return burst;
	}

	/** 요청마다 다른 이름 — 같은 요청이 신호 둘로 온다. 없으면 null */
	public static @Nullable String key(JsonElement data) {
		return data instanceof JsonObject all && all.get("key") instanceof JsonPrimitive key ? key.getAsString() : null;
	}

	/** 0 ~ 1 · 1 을 넘는 값이 있으면 0 ~ 255 로 적은 것이다 */
	private static void color(@Nullable JsonElement value, Burst burst) {
		if (!(value instanceof JsonArray given)) {
			return;
		}
		float[] rgba = new float[4];
		for (int i = 0; i < 4; i++) {
			Double one = i < given.size() ? number(given.get(i)) : null;
			rgba[i] = one == null ? 1 : one.floatValue();
		}
		if (rgba[0] > 1 || rgba[1] > 1 || rgba[2] > 1) {
			for (int i = 0; i < 3; i++) {
				rgba[i] /= 255;
			}
		}
		burst.color(rgba[0], rgba[1], rgba[2], rgba[3] > 1 ? rgba[3] / 255 : rgba[3]);
	}

	private static void three(JsonObject from, String name, Three use) {
		double[] value = three(from.get(name));
		if (value != null) {
			use.take(value[0], value[1], value[2]);
		}
	}

	private static double @Nullable [] three(@Nullable JsonElement value) {
		if (!(value instanceof JsonArray given) || given.size() < 3) {
			return null;
		}
		double[] out = new double[3];
		for (int i = 0; i < 3; i++) {
			Double one = number(given.get(i));
			if (one == null) {
				return null;
			}
			out[i] = one;
		}
		return out;
	}

	private static void number(JsonObject from, String name, Consumer<Double> use) {
		Double value = number(from.get(name));
		if (value != null) {
			use.accept(value);
		}
	}

	/** 글로 적은 수도 받는다 */
	private static @Nullable Double number(@Nullable JsonElement value) {
		if (!(value instanceof JsonPrimitive one) || one.isBoolean()) {
			return null;
		}
		try {
			double number = one.getAsDouble();
			return Double.isFinite(number) ? number : null;
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static boolean isText(@Nullable JsonElement value) {
		return value instanceof JsonPrimitive one && one.isString();
	}
}
