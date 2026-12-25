/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.core.spec.SpecBook;
import org.junit.jupiter.api.Test;

class SpecBookTest {
	private static String file(String quada) {
		return "{\"textures\":[\"test:a\"],\"quada\":{\"format\":1" + (quada.isEmpty() ? "" : "," + quada) + "}}";
	}

	private static ParticleSpec read(String json) {
		SpecBook book = SpecBook.read(Map.of("test:a", json));
		assertEquals(Map.of(), book.problems());
		return book.specs().get("test:a");
	}

	/** @param parts 줄마다 들어 있어야 할 글 — 줄 수까지 같아야 한다 */
	private static void fails(String json, String... parts) {
		SpecBook book = SpecBook.read(Map.of("test:a", json));
		List<String> problems = book.problems().getOrDefault("test:a", List.of());
		assertEquals(parts.length, problems.size(), problems.toString());
		for (int i = 0; i < parts.length; i++) {
			assertTrue(problems.get(i).contains(parts[i]), problems.get(i));
		}
		assertEquals(Map.of(), book.specs());
	}

	@Test
	void readsLook() {
		assertEquals(Look.DEFAULT, read(file("")).look());
		assertEquals(new Look(Look.Layer.ADD, true, 15), read(file("\"look\":{\"layer\":\"add\",\"see_through\":true,\"light\":15}")).look());
		assertEquals(Look.DEFAULT, read(file("\"look\":{\"light\":\"world\"}")).look());
	}

	@Test
	void leavesVanillaFilesAlone() {
		SpecBook book = SpecBook.read(Map.of("minecraft:flame", "{\"textures\":[\"minecraft:flame\"]}", "test:b", "{}", "test:c", "[]"));
		assertEquals(Map.of(), book.specs());
		assertEquals(Map.of(), book.problems());
	}

	@Test
	void namesTheWrongField() {
		fails("{\"quada\":", "JSON");
		fails("{\"quada\":1}", "quada:");
		fails("{\"textures\":[\"test:a\"],\"quada\":{\"format\":2}}", "quada.format");
		fails("{\"quada\":{\"format\":1}}", "textures");
		fails("{\"textures\":[\"test:a\",3],\"quada\":{\"format\":1}}", "textures[1]");
		fails(file("\"look\":3"), "quada.look:");
		fails(file("\"look\":{\"layer\":\"glow\",\"see_through\":\"yes\",\"light\":16}"), "quada.look.layer", "quada.look.see_through", "quada.look.light");
		fails(file("\"tikc\":{}"), "quada.tikc: 이 판이 모르는 칸");
		fails(file("\"tick\":{\"rol\":1,\"age\":1,\"lifetime\":1}"), "quada.tick.rol", "quada.tick.age", "quada.tick.lifetime");
		fails(file("\"tick\":{\"roll\":\"roll + spni\"}"), "quada.tick.roll: 모르는 이름 spni (8번째 글자)");
		fails(file("\"vars\":{\"speed\":1,\"sin\":1,\"touched\":1,\"2x\":1,\"ok\":\"1\"}"),
				"quada.vars.speed", "quada.vars.sin", "quada.vars.touched", "quada.vars.2x", "quada.vars.ok");
		fails(file("\"keep\":{\"a\":\"a + 1\"}"), "quada.keep.a: 모르는 이름 a");
		fails(file("\"curves\":{\"c\":[[0,0],[0,1]]},\"tick\":{\"size\":\"curve(c, life)\"}"), "quada.curves.c[1]");
	}

	@Test
	void inheritsFieldByField() {
		SpecBook book = SpecBook.read(Map.of(
				"test:base", file("\"vars\":{\"heat\":1},\"birth\":{\"size\":0.5,\"gravity\":1},\"look\":{\"layer\":\"add\",\"light\":15}"),
				"test:mid", "{\"quada\":{\"parent\":\"test:base\",\"vars\":{\"heat\":2}}}",
				"test:leaf", "{\"textures\":[\"test:b\"],\"quada\":{\"parent\":\"test:mid\",\"birth\":{\"gravity\":3},\"look\":{\"light\":7}}}"));
		assertEquals(Map.of(), book.problems());
		ParticleSpec leaf = book.specs().get("test:leaf");
		assertEquals(List.of("test:b"), leaf.textures());
		assertEquals(List.of("test:a"), book.specs().get("test:mid").textures());
		assertEquals(new Look(Look.Layer.ADD, false, 7), leaf.look());
		assertEquals(2, leaf.program().birth().size());
		assertEquals(2, leaf.program().start()[leaf.program().vars().get("heat")]);
	}

	@Test
	void refusesBrokenParents() {
		SpecBook book = SpecBook.read(Map.of(
				"test:a", file("\"parent\":\"test:b\""),
				"test:b", file("\"parent\":\"test:a\""),
				"test:c", file("\"parent\":\"smoke\""),
				"test:d", file("")));
		assertEquals(Set.of("test:d"), book.specs().keySet());
		assertTrue(book.problems().get("test:a").getFirst().contains("test:a → test:b → test:a"));
		assertTrue(book.problems().get("test:c").getFirst().contains("minecraft:smoke"));
	}
}
