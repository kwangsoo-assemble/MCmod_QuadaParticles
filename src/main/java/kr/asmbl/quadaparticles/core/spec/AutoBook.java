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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import kr.asmbl.quadaparticles.core.expr.ExprReader;
import kr.asmbl.quadaparticles.core.spec.AutoRule.At;
import kr.asmbl.quadaparticles.core.spec.AutoRule.From;
import org.jspecify.annotations.Nullable;

/**
 * 저절로 나오기 파일 여러 장 → 규칙.
 *
 * @param rules    잘 읽힌 것
 * @param problems 틀린 파일의 이름 → 틀린 곳 전부
 */
public record AutoBook(Map<String, AutoRule> rules, Map<String, List<String>> problems) {
	private static final String ROOT = "auto";
	private static final Set<String> KEYS = Set.of("block", "item", "entity", "biome", "area", "particle", "chance", "count", "at");

	/** @param files «이름공간:이름» → JSON 글 */
	public static AutoBook read(Map<String, String> files) {
		Map<String, AutoRule> rules = new TreeMap<>();
		Map<String, List<String>> problems = new TreeMap<>();
		files.forEach((name, text) -> {
			try {
				rules.put(name, rule(JsonParser.parseString(text)));
			} catch (JsonParseException e) {
				problems.put(name, List.of("JSON 을 읽지 못했다: " + e.getMessage()));
			} catch (SpecException e) {
				problems.put(name, e.problems());
			}
		});
		return new AutoBook(rules, problems);
	}

	private static AutoRule rule(JsonElement written) throws SpecException {
		Fields fields = new Fields(new ExprReader(Map.of(), Map.of()));
		JsonObject file = fields.object(ROOT, written);
		fields.onlyKeys(file, ROOT, KEYS);

		List<From> from = Arrays.stream(From.values()).filter(each -> file.has(Fields.wordOf(each))).toList();
		if (from.size() > 1 || from.isEmpty() && !file.has("area")) {
			fields.wrong(ROOT, "어디서 나오나 하나를 적는다 - " + Fields.words(List.of(From.values())) + " · 구역이면 area 만");
		}
		From source = from.isEmpty() ? From.BIOME : from.getFirst();
		String what = from.isEmpty() ? "" : fields.text(file, ROOT, Fields.wordOf(source));
		if (source == From.BIOME && file.has("at")) {
			fields.wrong(ROOT + ".at", "biome 이나 area 만 적은 것은 공기 어디서나 나온다 - at 을 못 쓴다");
		}
		AutoRule rule = new AutoRule(source, what, area(fields, file.get("area")),
				SpecBook.fullName(fields.text(file, ROOT, "particle")), chance(fields, file.get("chance")),
				fields.whole(file, ROOT, "count", 1, AutoRule.MAX_COUNT, 1),
				fields.word(file, ROOT, "at", At.SURFACE, List.of(At.values())));
		if (!fields.problems().isEmpty()) {
			throw new SpecException(fields.problems());
		}
		return rule;
	}

	/** 꼭 적게 한다 — 공기에서 늘 나오면 한 틱에 천 개다 */
	private static double chance(Fields fields, @Nullable JsonElement value) {
		if (Fields.isNumber(value) && value.getAsDouble() > 0 && value.getAsDouble() <= 1) {
			return value.getAsDouble();
		}
		fields.wrong(ROOT + ".chance", "0 보다 크고 1 이하인 숫자를 적어야 한다 - 적힌 값 " + value);
		return 0;
	}

	/** 두 모서리 블록까지 든다 — /fill 과 같다. 어느 쪽을 먼저 적어도 된다 */
	private static double @Nullable [] area(Fields fields, @Nullable JsonElement value) {
		if (value == null) {
			return null;
		}
		double[] box = new double[6];
		if (!(value instanceof JsonArray corners) || corners.size() != box.length) {
			fields.wrong(ROOT + ".area", "두 모서리 블록의 숫자 여섯이어야 한다 - [x, y, z, x, y, z] - 적힌 값 " + value);
			return null;
		}
		for (int i = 0; i < 3; i++) {
			double a = fields.number(ROOT + ".area[" + i + "]", corners.get(i));
			double b = fields.number(ROOT + ".area[" + (i + 3) + "]", corners.get(i + 3));
			box[i] = Math.floor(Math.min(a, b));
			box[i + 3] = Math.floor(Math.max(a, b)) + 1;
		}
		return box;
	}
}
