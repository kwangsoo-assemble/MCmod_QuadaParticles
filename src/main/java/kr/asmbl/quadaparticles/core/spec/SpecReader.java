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
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import java.util.TreeSet;
import kr.asmbl.quadaparticles.core.expr.Curve;
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.expr.ExprReader;
import kr.asmbl.quadaparticles.core.spec.Touch.Water;
import org.jspecify.annotations.Nullable;

/** 이어받기가 풀린 파일 한 장 → {@link ParticleSpec}. 틀린 곳을 만나도 끝까지 읽어 한 번에 알린다. */
final class SpecReader {
	private static final int FORMAT = 1;
	private static final int DEFAULT_PRIORITY = 1;
	private static final String ROOT = SpecBook.BLOCK;
	private static final Set<String> KEYS = new TreeSet<>(Set.of(
			"format", "parent", "vars", "curves", "keep", "birth", "body", "phases", "start", "priority", "tag"));
	private static final Set<String> BODY_KEYS = Set.of("width", "height", "center");

	static {
		KEYS.addAll(PhaseReader.KEYS);
	}

	private final String name;
	private final JsonObject file;
	private final Names names = new Names();
	private final Map<String, Curve> curves = new HashMap<>();
	private final ExprReader exprs = new ExprReader(this.names.slots(), this.curves);
	private final Fields fields = new Fields(this.exprs);

	SpecReader(String name, JsonObject file) {
		this.name = name;
		this.file = file;
	}

	ParticleSpec read() throws SpecException {
		JsonObject quada = this.file.getAsJsonObject(ROOT);
		this.fields.onlyKeys(quada, ROOT, KEYS);
		JsonElement format = quada.get("format");
		if (!Fields.isNumber(format) || format.getAsDouble() != FORMAT) {
			this.fields.wrong(ROOT + ".format", "숫자 " + FORMAT + " 을 적어야 한다 - 적힌 값 " + format);
		}
		List<String> textures = textures(this.file.get("textures"));

		// 수식이 부를 수 있는 이름이 차례로 는다 — vars · 곡선 · keep
		Map<String, Integer> vars = new LinkedHashMap<>();
		Map<Integer, Double> varValues = new HashMap<>();
		block(quada, "vars").forEach((word, value) -> {
			Integer slot = this.names.add(this.fields, ROOT + ".vars." + word, word);
			if (slot != null) {
				vars.put(word, slot);
				varValues.put(slot, this.fields.number(ROOT + ".vars." + word, value));
			}
		});
		block(quada, "curves").forEach(this::curve);
		List<Program.Assign> keep = new ArrayList<>();
		block(quada, "keep").forEach((word, value) -> {
			String path = ROOT + ".keep." + word;
			// 자기 이름은 아직 모른다 — 먼저 읽고 나서 이름을 준다
			Expr expr = this.fields.expr(path, value);
			Integer slot = this.names.add(this.fields, path, word);
			if (slot != null) {
				keep.add(new Program.Assign(slot, expr, false));
			}
		});
		List<Program.Assign> birth = new ArrayList<>();
		block(quada, "birth").forEach((word, value) -> {
			String path = ROOT + ".birth." + word;
			Integer slot = this.names.settable(this.fields, path, word, true, false);
			if (slot != null) {
				birth.add(new Program.Assign(slot, this.fields.expr(path, value), Names.isLook(slot)));
			}
		});
		Body body = body(this.fields.child(quada, ROOT, "body"));

		// 단계는 서로를 부른다 — 이름부터 모두 알아 둔다
		Map<String, JsonElement> written = block(quada, "phases");
		Map<String, Integer> numbers = new LinkedHashMap<>();
		written.keySet().forEach(phase -> numbers.put(phase, numbers.size() + 1));
		RuleReader rules = new RuleReader(this.fields, this.names, numbers);
		PhaseReader base = new PhaseReader(this.fields, this.names, rules, textures.size(), keep).read(ROOT, quada);
		Map<String, PhaseReader> readers = new LinkedHashMap<>();
		readers.put("", base);
		written.forEach((phase, value) -> {
			String path = ROOT + ".phases." + phase;
			JsonObject block = this.fields.object(path, value);
			this.fields.onlyKeys(block, path, PhaseReader.KEYS);
			readers.put(phase, base.copy().read(path, block));
		});
		List<Phase> phases = new ArrayList<>();
		readers.forEach((phase, reader) -> phases.add(reader.build(phase)));
		int first = first(quada, numbers);
		int priority = quada.has("priority")
				? this.fields.whole(ROOT + ".priority", quada.get("priority"), 0, ParticleSpec.MAX_PRIORITY, DEFAULT_PRIORITY) : DEFAULT_PRIORITY;
		String tag = quada.has("tag") ? this.fields.text(quada, ROOT, "tag") : "";

		if (!this.fields.problems().isEmpty()) {
			throw new SpecException(this.fields.problems());
		}
		return new ParticleSpec(this.name, textures, priority, tag,
				new Program(start(varValues), vars, keep, birth, body, phases, first, rules.timers(), tail(phases), heedsSpeed(keep, birth), around(phases)));
	}

	private double[] start(Map<Integer, Double> varValues) {
		double[] start = new double[this.names.count()];
		for (Var var : Var.values()) {
			start[var.ordinal()] = var.start();
		}
		varValues.forEach((slot, value) -> start[slot] = value);
		return start;
	}

	private static int tail(List<Phase> phases) {
		return phases.stream().map(Phase::look).filter(look -> look.shape() == Look.Shape.RIBBON)
				.mapToInt(look -> look.tail().ticks()).max().orElse(0);
	}

	private static boolean heedsSpeed(List<Program.Assign> keep, List<Program.Assign> birth) {
		return Stream.concat(keep.stream(), birth.stream().filter(assign -> Var.isSpeed(assign.slot())))
				.anyMatch(assign -> Stream.of(Var.XD, Var.YD, Var.ZD, Var.SPEED).anyMatch(var -> assign.value().uses(var.ordinal())));
	}

	private Set<Var> around(List<Phase> phases) {
		Set<Var> around = EnumSet.noneOf(Var.class);
		for (Var var : List.of(Var.IN_WATER, Var.DISTANCE, Var.TIME, Var.LIGHT)) {
			if (this.exprs.uses(var.ordinal())) {
				around.add(var);
			}
		}
		if (phases.stream().anyMatch(phase -> phase.touch().water() == Water.REMOVE)) {
			around.add(Var.IN_WATER);
		}
		return around;
	}

	/** 빈 목록은 «안 보이는 파티클» 이라는 뜻이다 */
	private List<String> textures(@Nullable JsonElement value) {
		List<String> out = new ArrayList<>();
		if (!(value instanceof JsonArray list)) {
			this.fields.wrong("textures", "그림 이름의 목록이어야 한다 - 안 보이는 파티클이면 []");
			return out;
		}
		for (int i = 0; i < list.size(); i++) {
			if (Fields.isText(list.get(i))) {
				out.add(list.get(i).getAsString());
			} else {
				this.fields.wrong("textures[" + i + "]", "글자여야 한다");
			}
		}
		return out;
	}

	private Body body(JsonObject block) {
		String path = ROOT + ".body";
		this.fields.onlyKeys(block, path, BODY_KEYS);
		return new Body(this.fields.expr(block, path, "width", Body.DEFAULT.width()),
				this.fields.expr(block, path, "height", Body.DEFAULT.height()),
				this.fields.flag(block, path, "center", Body.DEFAULT.center()));
	}

	/** @return 처음 단계의 번호 — 안 적었으면 바탕 */
	private int first(JsonObject quada, Map<String, Integer> numbers) {
		if (!quada.has("start")) {
			return 0;
		}
		String start = this.fields.text(quada, ROOT, "start");
		Integer number = numbers.get(start);
		if (number == null && !start.isEmpty()) {
			this.fields.wrong(ROOT + ".start", "phases 에 없는 단계다 " + start + " - 있는 것 " + String.join(" ", numbers.keySet()));
		}
		return number == null ? 0 : number;
	}

	private void curve(String word, JsonElement value) {
		String path = ROOT + ".curves." + word;
		if (!ExprReader.isName(word)) {
			this.fields.wrong(path, "이름은 글자 · 숫자 · _ 로만 적고 숫자로 시작하지 않는다");
			return;
		}
		// 틀렸어도 이름은 알려 둔다 — 부르는 수식마다 «모르는 곡선» 이 따라 나오지 않게
		this.curves.put(word, new Curve(new double[] {0}, new double[] {0}));
		if (!(value instanceof JsonArray points) || points.isEmpty()) {
			this.fields.wrong(path, "점 목록이어야 한다 - [[0, 0], [1, 1]]");
			return;
		}
		double[] xs = new double[points.size()];
		double[] ys = new double[points.size()];
		for (int i = 0; i < points.size(); i++) {
			if (!(points.get(i) instanceof JsonArray point) || point.size() != 2 || !Fields.isNumber(point.get(0)) || !Fields.isNumber(point.get(1))) {
				this.fields.wrong(path + "[" + i + "]", "숫자 둘이어야 한다 - [자리, 값]");
				return;
			}
			xs[i] = point.get(0).getAsDouble();
			ys[i] = point.get(1).getAsDouble();
			if (i > 0 && xs[i] <= xs[i - 1]) {
				this.fields.wrong(path + "[" + i + "]", "자리가 앞 점보다 커야 한다");
				return;
			}
		}
		this.curves.put(word, new Curve(xs, ys));
	}

	private Map<String, JsonElement> block(JsonObject quada, String key) {
		return this.fields.child(quada, ROOT, key).asMap();
	}
}
