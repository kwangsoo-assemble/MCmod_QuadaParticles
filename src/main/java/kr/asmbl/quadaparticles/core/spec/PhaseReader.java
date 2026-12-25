/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.spec.Program.Assign;
import kr.asmbl.quadaparticles.core.spec.Touch.Response;
import kr.asmbl.quadaparticles.core.spec.Touch.Water;

/** 단계 하나를 모은다. {@link #copy} 로 바탕을 베낀 뒤 {@link #read} 로 적힌 칸만 덮는다. */
final class PhaseReader {
	static final Set<String> KEYS = Set.of("tick", "touch", "react", "look", "rules");
	private static final Set<String> TOUCH_KEYS = Set.of("block", "strength", "ground_friction", "entity", "water");
	private static final Set<String> REACT_KEYS = Set.of("wind", "force", "scatter");
	private static final Set<String> LOOK_KEYS = Set.of("layer", "see_through", "light", "frame");

	private final Fields fields;
	private final Names names;
	private final RuleReader ruleReader;
	private final int pictures;
	/** 그림을 태어날 때 뽑으면 여기에 더한다 */
	private final List<Assign> keep;

	/** 칸 번호 → 수식 · 적힌 차례대로 */
	private final Map<Integer, Assign> tick = new LinkedHashMap<>();
	private Expr frame;
	private Touch touch = Touch.DEFAULT;
	private React react = React.DEFAULT;
	private Look look = Look.DEFAULT;
	private List<Rule> rules = List.of();

	PhaseReader(Fields fields, Names names, RuleReader ruleReader, int pictures, List<Assign> keep) {
		this.fields = fields;
		this.names = names;
		this.ruleReader = ruleReader;
		this.pictures = pictures;
		this.keep = keep;
		this.frame = byAge();
	}

	PhaseReader copy() {
		PhaseReader out = new PhaseReader(this.fields, this.names, this.ruleReader, this.pictures, this.keep);
		out.tick.putAll(this.tick);
		out.frame = this.frame;
		out.touch = this.touch;
		out.react = this.react;
		out.look = this.look;
		out.rules = this.rules;
		return out;
	}

	PhaseReader read(String path, JsonObject block) {
		this.fields.child(block, path, "tick").asMap().forEach((word, value) -> {
			String inside = path + ".tick." + word;
			Integer slot = this.names.settable(this.fields, inside, word, false, false);
			if (slot != null) {
				this.tick.put(slot, new Assign(slot, this.fields.expr(inside, value), Names.isLook(slot)));
			}
		});
		touch(path + ".touch", this.fields.child(block, path, "touch"));
		react(path + ".react", this.fields.child(block, path, "react"));
		look(path + ".look", this.fields.child(block, path, "look"));
		if (block.has("rules")) {
			this.rules = this.ruleReader.read(path + ".rules", block.get("rules"));
		}
		return this;
	}

	Phase build(String name) {
		List<Assign> all = new ArrayList<>(this.tick.values());
		all.add(new Assign(Var.FRAME.ordinal(), this.frame, true));
		return new Phase(name, all, this.touch, this.react, this.look, this.rules);
	}

	private void touch(String path, JsonObject block) {
		this.fields.onlyKeys(block, path, TOUCH_KEYS);
		this.touch = new Touch(
				this.fields.word(block, path, "block", this.touch.block(), List.of(Response.values())),
				this.fields.expr(block, path, "strength", this.touch.strength()),
				this.fields.expr(block, path, "ground_friction", this.touch.groundFriction()),
				// 움직이는 몸에는 붙을 수 없다
				this.fields.word(block, path, "entity", this.touch.entity(), List.of(Response.NONE, Response.SLIDE, Response.BOUNCE, Response.REMOVE)),
				this.fields.word(block, path, "water", this.touch.water(), List.of(Water.values())));
	}

	private void react(String path, JsonObject block) {
		this.fields.onlyKeys(block, path, REACT_KEYS);
		this.react = new React(
				this.fields.expr(block, path, "wind", this.react.wind()),
				this.fields.expr(block, path, "force", this.react.force()),
				this.fields.expr(block, path, "scatter", this.react.scatter()));
	}

	private void look(String path, JsonObject block) {
		this.fields.onlyKeys(block, path, LOOK_KEYS);
		this.look = new Look(
				this.fields.word(block, path, "layer", this.look.layer(), List.of(Look.Layer.OPAQUE, Look.Layer.TRANSLUCENT, Look.Layer.ADD)),
				this.fields.flag(block, path, "see_through", this.look.seeThrough()),
				block.has("light") ? light(path + ".light", block.get("light")) : this.look.light());
		if (block.has("frame")) {
			this.frame = frame(path + ".frame", block.get("frame"));
		}
	}

	private int light(String path, JsonElement value) {
		if (Fields.isText(value) && value.getAsString().equals("world")) {
			return Look.WORLD_LIGHT;
		}
		return this.fields.whole(path, value, 0, Look.MAX_LIGHT, Look.WORLD_LIGHT);
	}

	/** 몇 번째 그림인가 — 낱말 둘도 수식으로 바꿔 뒤에서는 가르지 않는다 */
	private Expr frame(String path, JsonElement value) {
		String word = Fields.isText(value) ? value.getAsString() : "";
		if (word.equals("random")) {
			int slot = this.names.addHidden();
			this.keep.add(new Assign(slot, new Expr.Rand(new Expr.Num(0), new Expr.Num(this.pictures)), false));
			return new Expr.Slot(slot);
		}
		return word.equals("by_age") ? byAge() : this.fields.expr(path, value);
	}

	private Expr byAge() {
		int last = Math.max(0, this.pictures - 1);
		return new Expr.Op1(new Expr.Slot(Var.LIFE.ordinal()), life -> life * last);
	}
}
