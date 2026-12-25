/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** JSON 글 → {@link ParticleSpec}. */
public final class SpecReader {
	/** 우리 것임을 알리는 칸 — 없으면 바닐라 파일이다 */
	public static final String BLOCK = "quada";
	public static final int FORMAT = 1;

	private SpecReader() {
	}

	/** @return 우리 칸이 없는 파일이면 빈 값 */
	public static Optional<ParticleSpec> read(String name, Reader json) throws SpecException {
		JsonElement root;
		try {
			root = JsonParser.parseReader(json);
		} catch (JsonParseException e) {
			throw new SpecException("JSON 을 읽지 못했다: " + e.getMessage());
		}
		if (!root.isJsonObject() || !root.getAsJsonObject().has(BLOCK)) {
			return Optional.empty();
		}
		JsonObject file = root.getAsJsonObject();
		if (!file.get(BLOCK).isJsonObject()) {
			throw new SpecException(BLOCK + ": 묶음({ })이어야 한다");
		}
		JsonObject quada = file.getAsJsonObject(BLOCK);
		checkFormat(quada.get("format"));
		return Optional.of(new ParticleSpec(name, textures(file.get("textures")), look(quada.get("look"))));
	}

	private static void checkFormat(JsonElement format) throws SpecException {
		if (!(format instanceof JsonPrimitive p) || !p.isNumber()) {
			throw new SpecException(BLOCK + ".format: 숫자 " + FORMAT + " 을 적어야 한다");
		}
		if (p.getAsDouble() != FORMAT) {
			throw new SpecException(BLOCK + ".format: 이 판은 " + FORMAT + " 만 안다 - 적힌 값 " + p.getAsString());
		}
	}

	private static Look look(JsonElement value) throws SpecException {
		if (value == null) {
			return Look.DEFAULT;
		}
		if (!(value instanceof JsonObject look)) {
			throw new SpecException(BLOCK + ".look: 묶음({ })이어야 한다");
		}
		return new Look(layer(look.get("layer")), seeThrough(look.get("see_through")), light(look.get("light")));
	}

	private static Look.Layer layer(JsonElement value) throws SpecException {
		if (value == null) {
			return Look.DEFAULT.layer();
		}
		String word = value instanceof JsonPrimitive p && p.isString() ? p.getAsString() : value.toString();
		return switch (word) {
			case "opaque" -> Look.Layer.OPAQUE;
			case "translucent" -> Look.Layer.TRANSLUCENT;
			case "add" -> Look.Layer.ADD;
			default -> throw new SpecException(BLOCK + ".look.layer: opaque · translucent · add 가운데 하나여야 한다 - 적힌 값 " + word);
		};
	}

	private static boolean seeThrough(JsonElement value) throws SpecException {
		if (value == null) {
			return Look.DEFAULT.seeThrough();
		}
		if (!(value instanceof JsonPrimitive p) || !p.isBoolean()) {
			throw new SpecException(BLOCK + ".look.see_through: true 나 false 여야 한다");
		}
		return p.getAsBoolean();
	}

	private static int light(JsonElement value) throws SpecException {
		if (value == null || value instanceof JsonPrimitive p && p.isString() && p.getAsString().equals("world")) {
			return Look.WORLD_LIGHT;
		}
		if (value instanceof JsonPrimitive n && n.isNumber()) {
			double light = n.getAsDouble();
			if (light == Math.rint(light) && light >= 0 && light <= Look.MAX_LIGHT) {
				return (int) light;
			}
		}
		throw new SpecException(BLOCK + ".look.light: world 나 0 ~ " + Look.MAX_LIGHT + " 정수여야 한다 - 적힌 값 " + value);
	}

	private static List<String> textures(JsonElement value) throws SpecException {
		if (!(value instanceof JsonArray list) || list.isEmpty()) {
			throw new SpecException("textures: 그림 이름을 하나 넘게 적어야 한다");
		}
		List<String> out = new ArrayList<>(list.size());
		for (int i = 0; i < list.size(); i++) {
			if (!(list.get(i) instanceof JsonPrimitive p) || !p.isString()) {
				throw new SpecException("textures[" + i + "]: 글자여야 한다");
			}
			out.add(p.getAsString());
		}
		return out;
	}
}
