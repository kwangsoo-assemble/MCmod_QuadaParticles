/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.spec.Look.Facing;
import kr.asmbl.quadaparticles.core.spec.Look.Layer;
import kr.asmbl.quadaparticles.core.spec.Look.Shape;
import kr.asmbl.quadaparticles.core.spec.Look.Tail;
import kr.asmbl.quadaparticles.core.spec.Program.Assign;
import kr.asmbl.quadaparticles.core.spec.Touch.Response;
import kr.asmbl.quadaparticles.core.spec.Touch.Water;

/** 단계 하나를 모은다. {@link #copy} 로 바탕을 베낀 뒤 {@link #read} 로 적힌 칸만 덮는다. */
final class PhaseReader {
	static final Set<String> KEYS = Set.of("tick", "touch", "react", "look", "rules");
	private static final Set<String> TOUCH_KEYS = Set.of("block", "strength", "ground_friction", "entity", "water");
	private static final Set<String> REACT_KEYS = Set.of("wind", "force", "scatter", "apart");
	private static final Set<String> LOOK_KEYS = Set.of("shape", "facing", "width", "height", "pivot", "stretch", "planes", "double_sided",
			"tail", "tail_width", "tail_alpha", "item", "layer", "see_through", "soft", "light", "frame");

	private final Fields fields;
	private final Names names;
	private final RuleReader ruleReader;
	private final int pictures;
	/** 그림을 태어날 때 뽑으면 여기에 더한다 */
	private final List<Assign> keep;

	/** 칸 번호 → 수식 · 적힌 차례대로 */
	private final Map<Integer, Assign> tick = new LinkedHashMap<>();
	/** 모습 칸의 수식 — 안 적힌 것은 없다 */
	private final Map<Var, Expr> shown = new EnumMap<>(Var.class);
	/** 어느 단계든 적은 모습 칸 — 단계가 바뀌면 안 적은 쪽이 처음 값으로 되돌려야 한다 */
	private final Set<Var> anyShown;
	private Touch touch = Touch.DEFAULT;
	private React react = React.DEFAULT;
	private Look look = Look.DEFAULT;
	private List<Rule> rules = List.of();

	PhaseReader(Fields fields, Names names, RuleReader ruleReader, int pictures, List<Assign> keep) {
		this(fields, names, ruleReader, pictures, keep, EnumSet.noneOf(Var.class));
		show(Var.FRAME, byAge());
	}

	private PhaseReader(Fields fields, Names names, RuleReader ruleReader, int pictures, List<Assign> keep, Set<Var> anyShown) {
		this.fields = fields;
		this.names = names;
		this.ruleReader = ruleReader;
		this.pictures = pictures;
		this.keep = keep;
		this.anyShown = anyShown;
	}

	PhaseReader copy() {
		PhaseReader out = new PhaseReader(this.fields, this.names, this.ruleReader, this.pictures, this.keep, this.anyShown);
		out.tick.putAll(this.tick);
		out.shown.putAll(this.shown);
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

	/** 단계를 모두 읽은 뒤에 부른다 */
	Phase build(String name) {
		List<Assign> all = new ArrayList<>(this.tick.values());
		for (Var var : this.anyShown) {
			all.add(new Assign(var.ordinal(), this.shown.getOrDefault(var, new Expr.Num(var.start())), true));
		}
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
				this.fields.expr(block, path, "scatter", this.react.scatter()),
				this.fields.expr(block, path, "apart", this.react.apart()));
	}

	private void look(String path, JsonObject block) {
		this.fields.onlyKeys(block, path, LOOK_KEYS);
		Look under = this.look;
		this.look = new Look(
				this.fields.word(block, path, "shape", under.shape(), List.of(Shape.values())),
				this.fields.word(block, path, "facing", under.facing(), List.of(Facing.values())),
				this.fields.whole(block, path, "planes", 1, Look.MAX_PLANES, under.planes()),
				this.fields.flag(block, path, "double_sided", under.doubleSided()),
				new Tail(this.fields.whole(block, path, "tail", 2, Look.MAX_TAIL, under.tail().ticks()),
						this.fields.amount(block, path, "tail_width", under.tail().width()),
						this.fields.amount(block, path, "tail_alpha", under.tail().alpha())),
				block.has("item") ? SpecBook.fullName(this.fields.text(block, path, "item")) : under.item(),
				this.fields.word(block, path, "layer", under.layer(), List.of(Layer.OPAQUE, Layer.TRANSLUCENT, Layer.ADD)),
				this.fields.flag(block, path, "see_through", under.seeThrough()),
				this.fields.amount(block, path, "soft", under.soft()),
				block.has("light") ? light(path + ".light", block.get("light")) : under.light());
		together(path);

		for (Var var : List.of(Var.WIDTH, Var.HEIGHT, Var.STRETCH)) {
			if (block.has(var.word())) {
				show(var, this.fields.expr(path + "." + var.word(), block.get(var.word())));
			}
		}
		if (block.has("pivot")) {
			List<Expr> pivot = this.fields.exprs(path + ".pivot", block.get("pivot"), 2);
			show(Var.PIVOT_X, pivot.get(0));
			show(Var.PIVOT_Y, pivot.get(1));
		}
		if (block.has("frame")) {
			show(Var.FRAME, frame(path + ".frame", block.get("frame")));
		}
	}

	private void show(Var var, Expr value) {
		this.shown.put(var, value);
		this.anyShown.add(var);
	}

	/** 함께 쓰면 뜻이 없는 칸 — 이어받거나 바탕에서 온 것까지 합쳐서 본다 */
	private void together(String path) {
		if (this.look.shape() == Shape.ITEM) {
			if (this.look.item().isEmpty()) {
				this.fields.wrong(path + ".item", "shape 가 item 이면 모델 이름을 적어야 한다");
			}
			if (this.look.layer() != Layer.BY_PICTURE || this.look.seeThrough() || this.look.soft() > 0) {
				this.fields.wrong(path, "shape 가 item 이면 layer · see_through · soft 를 못 쓴다 - 모델은 게임이 아이템처럼 그린다");
			}
		} else if (this.look.soft() > 0 && (this.look.seeThrough() || this.look.layer() == Layer.OPAQUE)) {
			this.fields.wrong(path + ".soft", "see_through 나 layer opaque 와 함께 못 쓴다 - 끄려면 soft 를 0 으로 적는다");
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
