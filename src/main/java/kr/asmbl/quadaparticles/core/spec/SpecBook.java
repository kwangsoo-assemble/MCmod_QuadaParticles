/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;

/**
 * 파티클 파일 여러 장 → 규격. 이어받기(parent)를 풀려면 모두 있어야 해서 한꺼번에 읽는다.
 *
 * @param specs    잘 읽힌 것
 * @param problems 틀린 파일의 이름 → 틀린 곳 전부
 * @param doubts   잘 읽힌 파일의 이름 → 다른 파일과 어긋난 곳
 */
public record SpecBook(Map<String, ParticleSpec> specs, Map<String, List<String>> problems, Map<String, List<String>> doubts) {
	/** 우리 것임을 알리는 칸 — 없으면 바닐라 파일이다 */
	static final String BLOCK = "quada";
	private static final String PARENT = "parent";
	private static final String VANILLA = "minecraft:";

	/** @param files «이름공간:이름» → JSON 글 */
	public static SpecBook read(Map<String, String> files) {
		Map<String, ParticleSpec> specs = new TreeMap<>();
		Map<String, List<String>> problems = new TreeMap<>();

		Map<String, JsonObject> ours = new TreeMap<>();
		files.forEach((name, text) -> {
			try {
				JsonElement root = JsonParser.parseString(text);
				if (root instanceof JsonObject file && file.has(BLOCK)) {
					ours.put(name, file);
				}
			} catch (JsonParseException e) {
				problems.put(name, List.of("JSON 을 읽지 못했다: " + e.getMessage()));
			}
		});

		for (String name : ours.keySet()) {
			try {
				specs.put(name, new SpecReader(name, withParents(name, ours, new LinkedHashSet<>())).read());
			} catch (SpecException e) {
				problems.put(name, e.problems());
			}
		}
		return new SpecBook(specs, problems, doubts(specs));
	}

	/** 이름공간을 안 적었으면 바닐라 것이다 · 뒤에 붙은 {…} 는 건드리지 않는다 */
	static String fullName(String written) {
		return written.split("\\{", 2)[0].contains(":") ? written : VANILLA + written;
	}

	/** 내려는 파티클이 정말 있나 — 파일 하나만 봐서는 모른다 */
	private static Map<String, List<String>> doubts(Map<String, ParticleSpec> specs) {
		Map<String, List<String>> out = new TreeMap<>();
		specs.forEach((name, spec) -> {
			Set<String> found = new LinkedHashSet<>();
			for (Phase phase : spec.program().phases()) {
				for (Rule rule : phase.rules()) {
					for (Action action : rule.actions()) {
						if (action instanceof Action.Emit emit) {
							doubt(emit, specs.get(emit.particle()), found);
						}
					}
				}
			}
			if (!found.isEmpty()) {
				out.put(name, List.copyOf(found));
			}
		});
		return out;
	}

	private static void doubt(Action.Emit emit, @Nullable ParticleSpec target, Set<String> found) {
		if (target == null) {
			if (!emit.particle().startsWith(VANILLA)) {
				found.add("emit: 잘 읽힌 파일이 없는 파티클이다 - " + emit.particle());
			} else if (!emit.vars().isEmpty()) {
				found.add("emit: 바닐라 파티클은 vars 를 못 받는다 - " + emit.particle());
			}
			return;
		}
		for (String each : emit.vars().keySet()) {
			if (!target.program().vars().containsKey(each)) {
				found.add("emit: " + emit.particle() + " 의 vars 에 없는 이름이다 - " + each);
			}
		}
	}

	private static JsonObject withParents(String name, Map<String, JsonObject> ours, Set<String> children) throws SpecException {
		if (!children.add(name)) {
			throw new SpecException(BLOCK + "." + PARENT + ": 서로를 이어받아 끝이 없다 - " + String.join(" → ", children) + " → " + name);
		}
		JsonObject file = ours.get(name);
		if (!(file.get(BLOCK) instanceof JsonObject quada)) {
			throw new SpecException(BLOCK + ": 묶음({ })이어야 한다");
		}
		JsonElement written = quada.get(PARENT);
		if (written == null) {
			return file;
		}
		if (!(written instanceof JsonPrimitive p) || !p.isString()) {
			throw new SpecException(BLOCK + "." + PARENT + ": 파티클 이름을 글자로 적어야 한다");
		}
		String parent = fullName(p.getAsString());
		if (!ours.containsKey(parent)) {
			throw new SpecException(BLOCK + "." + PARENT + ": 이어받을 파일이 없거나 " + BLOCK + " 칸이 없다 - " + parent);
		}
		return merge(withParents(parent, ours, children), file);
	}

	/** 묶음은 칸마다 덮고, 목록과 값은 통째로 바꾼다 */
	private static JsonObject merge(JsonObject under, JsonObject over) {
		JsonObject out = new JsonObject();
		under.asMap().forEach(out::add);
		over.asMap().forEach((key, value) -> out.add(key,
				value instanceof JsonObject top && under.get(key) instanceof JsonObject bottom ? merge(bottom, top) : value));
		return out;
	}
}
