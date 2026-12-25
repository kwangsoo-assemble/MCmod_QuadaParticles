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

/**
 * 파티클 파일 여러 장 → 규격. 이어받기(parent)를 풀려면 모두 있어야 해서 한꺼번에 읽는다.
 *
 * @param specs    잘 읽힌 것
 * @param problems 틀린 파일의 이름 → 틀린 곳 전부
 */
public record SpecBook(Map<String, ParticleSpec> specs, Map<String, List<String>> problems) {
	/** 우리 것임을 알리는 칸 — 없으면 바닐라 파일이다 */
	static final String BLOCK = "quada";
	private static final String PARENT = "parent";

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
		return new SpecBook(specs, problems);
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
		String parent = p.getAsString().contains(":") ? p.getAsString() : "minecraft:" + p.getAsString();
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
