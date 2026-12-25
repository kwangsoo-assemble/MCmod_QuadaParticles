/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.spec.Action.Shape;
import kr.asmbl.quadaparticles.core.spec.Action.Toward;
import org.jspecify.annotations.Nullable;

/** {@code rules} 를 읽는다. */
final class RuleReader {
	private static final Set<String> RULE_KEYS = Set.of("when", "do", "once", "every");
	private static final Set<String> EMIT_KEYS = Set.of("particle", "count", "from", "toward", "speed", "inherit", "vars");
	private static final Set<String> SOUND_KEYS = Set.of("id", "volume", "pitch");
	private static final Set<String> INHERITED = Set.of("color", "velocity");
	private static final String ACTIONS = "remove · set · phase · emit · sound · notify";
	private static final Expr ZERO = new Expr.Num(0);
	private static final Expr ONE = new Expr.Num(1);
	private static final int LONGEST_REST = 72000;

	private final Fields fields;
	private final Names names;
	/** 단계 이름 → 번호 */
	private final Map<String, Integer> phases;
	private int timers;

	RuleReader(Fields fields, Names names, Map<String, Integer> phases) {
		this.fields = fields;
		this.names = names;
		this.phases = phases;
	}

	/** 지금까지 읽은 쉬는 규칙의 수 */
	int timers() {
		return this.timers;
	}

	List<Rule> read(String path, JsonElement value) {
		List<Rule> out = new ArrayList<>();
		if (!(value instanceof JsonArray list)) {
			this.fields.wrong(path, "목록([ ])이어야 한다");
			return out;
		}
		for (int i = 0; i < list.size(); i++) {
			out.add(rule(path + "[" + i + "]", list.get(i)));
		}
		return out;
	}

	private Rule rule(String path, JsonElement value) {
		JsonObject rule = this.fields.object(path, value);
		this.fields.onlyKeys(rule, path, RULE_KEYS);
		Expr when = this.fields.expr(rule, path, "when", ONE);

		int rest = this.fields.flag(rule, path, "once", false) ? Rule.FOREVER : 1;
		if (rule.has("every")) {
			if (rest == Rule.FOREVER) {
				this.fields.wrong(path, "once 와 every 는 함께 못 쓴다");
			}
			rest = this.fields.whole(path + ".every", rule.get("every"), 1, LONGEST_REST, 1);
		}

		List<Action> actions = new ArrayList<>();
		if (rule.get("do") instanceof JsonArray list && !list.isEmpty()) {
			for (int i = 0; i < list.size(); i++) {
				Action action = action(path + ".do[" + i + "]", list.get(i));
				if (action != null) {
					actions.add(action);
				}
			}
		} else {
			this.fields.wrong(path + ".do", "할 일의 목록이어야 한다 - " + ACTIONS);
		}
		return new Rule(when, rest, rest == 1 ? Rule.NO_TIMER : this.timers++, actions);
	}

	/** @return 모르는 일이면 null */
	private @Nullable Action action(String path, JsonElement value) {
		if (Fields.isText(value) && value.getAsString().equals("remove")) {
			return new Action.Remove();
		}
		if (value instanceof JsonObject object && object.size() == 1) {
			String key = object.keySet().iterator().next();
			String inside = path + "." + key;
			switch (key) {
				case "set" -> {
					return put(inside, this.fields.child(object, path, key));
				}
				case "phase" -> {
					return turn(inside, this.fields.text(object, path, key));
				}
				case "emit" -> {
					return emit(inside, this.fields.child(object, path, key));
				}
				case "sound" -> {
					return sound(inside, this.fields.child(object, path, key));
				}
				case "notify" -> {
					return new Action.Notify(this.fields.text(object, path, key));
				}
				default -> {
				}
			}
		}
		this.fields.wrong(path, "모르는 일이다 - \"remove\" 이거나 {\"이름\": …} 하나를 적는다(" + ACTIONS + ") - 적힌 값 " + value);
		return null;
	}

	private Action put(String path, JsonObject values) {
		List<Program.Assign> out = new ArrayList<>();
		values.asMap().forEach((word, value) -> {
			Integer slot = this.names.settable(this.fields, path + "." + word, word, false, true);
			Expr expr = this.fields.expr(path + "." + word, value);
			if (slot != null) {
				out.add(new Program.Assign(slot, expr, false));
			}
		});
		return new Action.Put(out);
	}

	private Action turn(String path, String name) {
		Integer phase = this.phases.get(name);
		if (phase == null) {
			this.fields.wrong(path, "phases 에 없는 단계다 " + name + " - 있는 것 " + String.join(" ", this.phases.keySet()));
			return new Action.Turn(0);
		}
		return new Action.Turn(phase);
	}

	private Action sound(String path, JsonObject sound) {
		this.fields.onlyKeys(sound, path, SOUND_KEYS);
		return new Action.Sound(this.fields.text(sound, path, "id"),
				this.fields.expr(sound, path, "volume", ONE), this.fields.expr(sound, path, "pitch", ONE));
	}

	private Action emit(String path, JsonObject emit) {
		this.fields.onlyKeys(emit, path, EMIT_KEYS);
		Shape shape = Shape.POINT;
		List<Expr> size = List.of();
		JsonElement from = emit.get("from");
		if (from != null && !(Fields.isText(from) && from.getAsString().equals(Fields.wordOf(Shape.POINT)))) {
			Map.Entry<Shape, List<Expr>> read = shape(path + ".from", from);
			shape = read.getKey();
			size = read.getValue();
		}

		Toward toward = Toward.UP;
		List<Expr> way = List.of();
		if (emit.get("toward") instanceof JsonArray list) {
			toward = Toward.GIVEN;
			way = this.fields.exprs(path + ".toward", list, 3);
		} else {
			toward = this.fields.word(emit, path, "toward", toward, List.of(Toward.UP, Toward.VELOCITY, Toward.SURFACE));
		}

		List<String> inherit = inherit(path + ".inherit", emit.get("inherit"));
		Map<String, Expr> vars = new LinkedHashMap<>();
		this.fields.child(emit, path, "vars").asMap().forEach((name, value) -> vars.put(name, this.fields.expr(path + ".vars." + name, value)));
		return new Action.Emit(SpecBook.fullName(this.fields.text(emit, path, "particle")), this.fields.expr(emit, path, "count", ONE),
				shape, size, toward, way, this.fields.expr(emit, path, "speed", ZERO),
				inherit.contains("color"), inherit.contains("velocity"), vars);
	}

	/** {"cone": 0.5} · {"box": [1, 2, 1]} */
	private Map.Entry<Shape, List<Expr>> shape(String path, JsonElement value) {
		if (value instanceof JsonObject object && object.size() == 1) {
			String key = object.keySet().iterator().next();
			for (Shape shape : Shape.values()) {
				if (shape.sizes > 0 && Fields.wordOf(shape).equals(key)) {
					String inside = path + "." + key;
					return Map.entry(shape, shape.sizes == 1
							? List.of(this.fields.expr(inside, object.get(key))) : this.fields.exprs(inside, object.get(key), shape.sizes));
				}
			}
		}
		this.fields.wrong(path, "\"point\" 이거나 {\"모양\": 크기} 하나를 적는다(" + Fields.words(Arrays.asList(Shape.values())) + ") - 적힌 값 " + value);
		return Map.entry(Shape.POINT, List.of());
	}

	private List<String> inherit(String path, @Nullable JsonElement value) {
		List<String> out = new ArrayList<>();
		if (value instanceof JsonArray list) {
			list.forEach(each -> out.add(Fields.isText(each) ? each.getAsString() : each.toString()));
		}
		if (value != null && (out.isEmpty() || !INHERITED.containsAll(out))) {
			this.fields.wrong(path, "[\"color\", \"velocity\"] 가운데 물려줄 것을 적는다 - 적힌 값 " + value);
		}
		return out;
	}
}
