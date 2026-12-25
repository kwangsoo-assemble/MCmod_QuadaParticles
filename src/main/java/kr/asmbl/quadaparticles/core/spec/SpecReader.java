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
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import kr.asmbl.quadaparticles.core.expr.Curve;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.expr.ExprException;
import kr.asmbl.quadaparticles.core.expr.ExprReader;
import org.jspecify.annotations.Nullable;

/** 이어받기가 풀린 파일 한 장 → {@link ParticleSpec}. 틀린 곳을 만나도 끝까지 읽어 한 번에 알린다. */
final class SpecReader {
	private static final int FORMAT = 1;
	private static final Set<String> QUADA_KEYS = Set.of("format", "parent", "vars", "curves", "keep", "birth", "tick", "look");
	private static final Set<String> LOOK_KEYS = Set.of("layer", "see_through", "light", "frame");
	/** 다음 단계에서 뜻이 생길 이름 — 지금 vars · keep 에 쓰면 그때 깨진다 */
	private static final Set<String> KEPT_NAMES = Set.of("touched", "in_water", Var.FRAME.word());

	private final String name;
	private final JsonObject file;
	private final List<String> problems = new ArrayList<>();

	/** 이름 → 칸 */
	private final Map<String, Integer> slots = new HashMap<>();
	private final Map<String, Curve> curves = new HashMap<>();
	private final ExprReader exprs = new ExprReader(this.slots, this.curves);
	private int nextSlot = Var.values().length;

	SpecReader(String name, JsonObject file) {
		this.name = name;
		this.file = file;
		for (Var var : Var.values()) {
			if (var != Var.FRAME) {
				this.slots.put(var.word(), var.ordinal());
			}
		}
	}

	ParticleSpec read() throws SpecException {
		JsonObject quada = this.file.getAsJsonObject(SpecBook.BLOCK);
		onlyKeys(quada, SpecBook.BLOCK, QUADA_KEYS);
		format(quada.get("format"));
		List<String> textures = textures(this.file.get("textures"));

		Map<String, Integer> varSlots = new LinkedHashMap<>();
		Map<Integer, Double> varValues = new HashMap<>();
		block(quada, "vars").forEach((key, value) -> {
			Integer slot = newName("quada.vars", key);
			if (slot != null) {
				varSlots.put(key, slot);
				varValues.put(slot, number("quada.vars." + key, value));
			}
		});
		block(quada, "curves").forEach(this::curve);

		List<Program.Assign> keep = new ArrayList<>();
		block(quada, "keep").forEach((key, value) -> {
			// 자기 이름은 아직 모른다 — 먼저 읽고 나서 이름을 준다
			Expr expr = expr("quada.keep." + key, value);
			Integer slot = newName("quada.keep", key);
			if (slot != null) {
				keep.add(new Program.Assign(slot, expr, false));
			}
		});
		List<Program.Assign> birth = assigns(quada, "birth", true);
		List<Program.Assign> tick = assigns(quada, "tick", false);

		JsonObject lookBlock = child(quada, "look");
		onlyKeys(lookBlock, "quada.look", LOOK_KEYS);
		Look look = new Look(layer(lookBlock.get("layer")), seeThrough(lookBlock.get("see_through")), light(lookBlock.get("light")));
		tick.add(new Program.Assign(Var.FRAME.ordinal(), frame(lookBlock.get("frame"), textures.size(), keep), true));

		if (!this.problems.isEmpty()) {
			throw new SpecException(this.problems);
		}
		return new ParticleSpec(this.name, textures, look,
				new Program(start(varValues), varSlots, keep, birth, tick, around()));
	}

	private double[] start(Map<Integer, Double> varValues) {
		double[] start = new double[this.nextSlot];
		start[Var.SIZE.ordinal()] = 0.1;
		start[Var.R.ordinal()] = 1;
		start[Var.G.ordinal()] = 1;
		start[Var.B.ordinal()] = 1;
		start[Var.ALPHA.ordinal()] = 1;
		start[Var.FRICTION.ordinal()] = 0.98;
		start[Var.LIFETIME.ordinal()] = 40;
		varValues.forEach((slot, value) -> start[slot] = value);
		return start;
	}

	private Set<Var> around() {
		Set<Var> around = EnumSet.noneOf(Var.class);
		for (Var var : List.of(Var.DISTANCE, Var.TIME, Var.LIGHT)) {
			if (this.exprs.uses(var.ordinal())) {
				around.add(var);
			}
		}
		return around;
	}

	private void format(@Nullable JsonElement format) {
		if (!isNumber(format) || format.getAsDouble() != FORMAT) {
			this.problems.add("quada.format: 숫자 " + FORMAT + " 을 적어야 한다 - 적힌 값 " + format);
		}
	}

	private List<String> textures(@Nullable JsonElement value) {
		List<String> out = new ArrayList<>();
		if (value instanceof JsonArray list) {
			for (int i = 0; i < list.size(); i++) {
				if (isText(list.get(i))) {
					out.add(list.get(i).getAsString());
				} else {
					this.problems.add("textures[" + i + "]: 글자여야 한다");
				}
			}
		}
		if (out.isEmpty()) {
			this.problems.add("textures: 그림 이름을 하나 넘게 적어야 한다");
		}
		return out;
	}

	// ── 값 · 수식 ──

	private List<Program.Assign> assigns(JsonObject quada, String key, boolean atBirth) {
		List<Program.Assign> out = new ArrayList<>();
		block(quada, key).forEach((word, value) -> {
			String path = "quada." + key + "." + word;
			Var var = Arrays.stream(Var.values()).filter(v -> v.word().equals(word) && v.canSet(atBirth)).findFirst().orElse(null);
			if (var == null) {
				TreeSet<String> can = new TreeSet<>();
				Arrays.stream(Var.values()).filter(v -> v.canSet(atBirth)).forEach(v -> can.add(v.word()));
				this.problems.add(path + ": 여기서 정할 수 없는 값이다 - 정할 수 있는 것 " + String.join(" ", can));
				return;
			}
			out.add(new Program.Assign(var.ordinal(), expr(path, value), var.isLook()));
		});
		return out;
	}

	/** @return 새 칸 번호 · 쓸 수 없는 이름이면 null */
	private @Nullable Integer newName(String path, String word) {
		if (!ExprReader.isName(word)) {
			this.problems.add(path + "." + word + ": 이름은 글자 · 숫자 · _ 로만 적고 숫자로 시작하지 않는다");
			return null;
		}
		if (this.slots.containsKey(word) || ExprReader.isTaken(word) || KEPT_NAMES.contains(word)) {
			this.problems.add(path + "." + word + ": 이미 뜻이 있는 이름이다");
			return null;
		}
		this.slots.put(word, this.nextSlot);
		return this.nextSlot++;
	}

	private Expr expr(String path, JsonElement value) {
		if (isNumber(value)) {
			return new Expr.Num(value.getAsDouble());
		}
		if (isText(value)) {
			try {
				return this.exprs.read(value.getAsString());
			} catch (ExprException e) {
				this.problems.add(path + ": " + e.getMessage());
			}
		} else {
			this.problems.add(path + ": 숫자나 수식이어야 한다 - 적힌 값 " + value);
		}
		return new Expr.Num(0);
	}

	private double number(String path, JsonElement value) {
		if (isNumber(value)) {
			return value.getAsDouble();
		}
		this.problems.add(path + ": 숫자여야 한다 - 적힌 값 " + value);
		return 0;
	}

	private void curve(String key, JsonElement value) {
		String path = "quada.curves." + key;
		if (!ExprReader.isName(key)) {
			this.problems.add(path + ": 이름은 글자 · 숫자 · _ 로만 적고 숫자로 시작하지 않는다");
			return;
		}
		// 틀렸어도 이름은 알려 둔다 — 부르는 수식마다 «모르는 곡선» 이 따라 나오지 않게
		this.curves.put(key, new Curve(new double[] {0}, new double[] {0}));
		if (!(value instanceof JsonArray points) || points.isEmpty()) {
			this.problems.add(path + ": 점 목록이어야 한다 - [[0, 0], [1, 1]]");
			return;
		}
		double[] xs = new double[points.size()];
		double[] ys = new double[points.size()];
		for (int i = 0; i < points.size(); i++) {
			if (!(points.get(i) instanceof JsonArray point) || point.size() != 2 || !isNumber(point.get(0)) || !isNumber(point.get(1))) {
				this.problems.add(path + "[" + i + "]: 숫자 둘이어야 한다 - [자리, 값]");
				return;
			}
			xs[i] = point.get(0).getAsDouble();
			ys[i] = point.get(1).getAsDouble();
			if (i > 0 && xs[i] <= xs[i - 1]) {
				this.problems.add(path + "[" + i + "]: 자리가 앞 점보다 커야 한다");
				return;
			}
		}
		this.curves.put(key, new Curve(xs, ys));
	}

	// ── 모습 ──

	private Look.Layer layer(@Nullable JsonElement value) {
		if (value == null) {
			return Look.DEFAULT.layer();
		}
		return switch (isText(value) ? value.getAsString() : "") {
			case "opaque" -> Look.Layer.OPAQUE;
			case "translucent" -> Look.Layer.TRANSLUCENT;
			case "add" -> Look.Layer.ADD;
			default -> {
				this.problems.add("quada.look.layer: opaque · translucent · add 가운데 하나여야 한다 - 적힌 값 " + value);
				yield Look.DEFAULT.layer();
			}
		};
	}

	private boolean seeThrough(@Nullable JsonElement value) {
		if (value == null) {
			return Look.DEFAULT.seeThrough();
		}
		if (!(value instanceof JsonPrimitive p) || !p.isBoolean()) {
			this.problems.add("quada.look.see_through: true 나 false 여야 한다 - 적힌 값 " + value);
			return false;
		}
		return p.getAsBoolean();
	}

	private int light(@Nullable JsonElement value) {
		if (value == null || isText(value) && value.getAsString().equals("world")) {
			return Look.WORLD_LIGHT;
		}
		if (isNumber(value)) {
			double light = value.getAsDouble();
			if (light == Math.rint(light) && light >= 0 && light <= Look.MAX_LIGHT) {
				return (int) light;
			}
		}
		this.problems.add("quada.look.light: world 나 0 ~ " + Look.MAX_LIGHT + " 정수여야 한다 - 적힌 값 " + value);
		return Look.WORLD_LIGHT;
	}

	/** 몇 번째 그림인가 — 낱말 둘도 수식으로 바꿔 뒤에서는 가르지 않는다 */
	private Expr frame(@Nullable JsonElement value, int count, List<Program.Assign> keep) {
		String word = value == null ? "by_age" : isText(value) ? value.getAsString() : "";
		if (word.equals("random")) {
			keep.add(new Program.Assign(this.nextSlot, new Expr.Rand(new Expr.Num(0), new Expr.Num(count)), false));
			return new Expr.Slot(this.nextSlot++);
		}
		if (word.equals("by_age")) {
			return new Expr.Op1(new Expr.Slot(Var.LIFE.ordinal()), life -> life * (count - 1));
		}
		return expr("quada.look.frame", value);
	}

	// ── JSON ──

	private Map<String, JsonElement> block(JsonObject parent, String key) {
		return child(parent, key).asMap();
	}

	/** @return 안 적혔거나 틀렸으면 빈 묶음 */
	private JsonObject child(JsonObject parent, String key) {
		JsonElement value = parent.get(key);
		if (value instanceof JsonObject object) {
			return object;
		}
		if (value != null) {
			this.problems.add("quada." + key + ": 묶음({ })이어야 한다");
		}
		return new JsonObject();
	}

	private void onlyKeys(JsonObject object, String path, Set<String> known) {
		for (String key : object.keySet()) {
			if (!known.contains(key)) {
				this.problems.add(path + "." + key + ": 이 판이 모르는 칸이다 - 아는 것 " + String.join(" ", new TreeSet<>(known)));
			}
		}
	}

	private static boolean isNumber(@Nullable JsonElement value) {
		return value instanceof JsonPrimitive p && p.isNumber();
	}

	private static boolean isText(@Nullable JsonElement value) {
		return value instanceof JsonPrimitive p && p.isString();
	}
}
