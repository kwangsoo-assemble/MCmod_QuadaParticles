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
import kr.asmbl.quadaparticles.core.expr.Expr;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.core.spec.Phase;
import kr.asmbl.quadaparticles.core.spec.SpecBook;
import kr.asmbl.quadaparticles.core.spec.Touch;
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

	private static Look look(ParticleSpec spec) {
		return spec.program().phases().getFirst().look();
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
		assertEquals(Look.DEFAULT, look(read(file(""))));
		assertEquals(new Look(Look.Shape.RIBBON, Look.Facing.SURFACE, 1, true, new Look.Tail(20, 1, 0.5), "", Look.Layer.ADD, true, 0, 15),
				look(read(file("\"look\":{\"shape\":\"ribbon\",\"facing\":\"surface\",\"double_sided\":true,\"tail\":20,\"tail_width\":1,\"tail_alpha\":0.5,"
						+ "\"layer\":\"add\",\"see_through\":true,\"light\":15}"))));
		Look item = look(read(file("\"look\":{\"shape\":\"item\",\"item\":\"gold_nugget\"}")));
		assertEquals("minecraft:gold_nugget", item.item());
		assertEquals(Look.DEFAULT, look(read(file("\"look\":{\"light\":\"world\"}"))));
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
		assertEquals(Look.Layer.ADD, look(leaf).layer());
		assertEquals(7, look(leaf).light());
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

	@Test
	void namesTheWrongFieldInsideRulesAndPhases() {
		fails(file("\"touch\":{\"block\":\"jump\",\"entity\":\"stick\",\"wet\":1}"), "quada.touch.wet", "quada.touch.block", "quada.touch.entity");
		fails(file("\"body\":{\"center\":1},\"react\":{\"magnet\":1},\"priority\":4"), "quada.body.center", "quada.react.magnet", "quada.priority");
		fails(file("\"rules\":{}"), "quada.rules:");
		fails(file("\"rules\":[{\"when\":\"agee\"}]"), "quada.rules[0].when: 모르는 이름 agee", "quada.rules[0].do");
		fails(file("\"rules\":[{\"once\":true,\"every\":3,\"do\":[\"remove\"]}]"), "quada.rules[0]: once");
		fails(file("\"rules\":[{\"every\":0,\"do\":[\"die\",{\"shout\":\"a\"},{\"notify\":\"\"}]}],\"tag\":\"\""),
				"quada.rules[0].every", "quada.rules[0].do[0]", "quada.rules[0].do[1]", "quada.rules[0].do[2].notify", "quada.tag");
		fails(file("\"rules\":[{\"do\":[{\"set\":{\"age\":1}},{\"phase\":\"b\"}]}],\"phases\":{\"a\":{}},\"start\":\"c\""),
				"quada.rules[0].do[0].set.age", "quada.rules[0].do[1].phase", "quada.start");
		fails(file("\"rules\":[{\"do\":[{\"emit\":{\"from\":{\"cube\":1},\"inherit\":[\"size\"],\"toward\":[1,2]}}]}]"),
				"quada.rules[0].do[0].emit.from", "quada.rules[0].do[0].emit.toward", "quada.rules[0].do[0].emit.inherit", "quada.rules[0].do[0].emit.particle");
		fails(file("\"phases\":{\"a\":{\"tick\":{\"sise\":1},\"birth\":{}}}"), "quada.phases.a.birth", "quada.phases.a.tick.sise");
	}

	@Test
	void refusesLooksThatCannotGoTogether() {
		fails(file("\"look\":{\"shape\":\"item\"}"), "quada.look.item: shape 가 item 이면");
		fails(file("\"look\":{\"shape\":\"item\",\"item\":\"stone\",\"layer\":\"add\"}"), "quada.look: shape 가 item 이면");
		fails(file("\"look\":{\"soft\":0.5,\"see_through\":true}"), "quada.look.soft: see_through");
		fails(file("\"look\":{\"soft\":0.5},\"phases\":{\"a\":{\"look\":{\"layer\":\"opaque\"}}}"), "quada.phases.a.look.soft");
		fails(file("\"look\":{\"planes\":5,\"tail\":1,\"soft\":-1,\"pivot\":0}"), "quada.look.planes", "quada.look.tail", "quada.look.soft", "quada.look.pivot");
		// 비율은 look 으로만 적는다 · 이름은 수식에서 못 부른다
		fails(file("\"tick\":{\"width\":2,\"size\":\"stretch\"}"), "quada.tick.width", "quada.tick.size: 모르는 이름 stretch");
	}

	@Test
	void tagIsEmptyUnlessWritten() {
		SpecBook book = SpecBook.read(Map.of("test:a", file("\"tag\":\"dust\""), "test:b", file("\"tick\":{}")));
		assertEquals("dust", book.specs().get("test:a").tag());
		assertEquals("", book.specs().get("test:b").tag());
	}

	@Test
	void parentsShareRulesAndPhases() {
		SpecBook book = SpecBook.read(Map.of(
				"test:base", file("\"rules\":[{\"do\":[\"remove\"]}],\"phases\":{\"a\":{\"touch\":{\"block\":\"bounce\",\"strength\":0.2}}}"),
				"test:leaf", "{\"quada\":{\"parent\":\"test:base\",\"rules\":[],\"phases\":{\"a\":{\"touch\":{\"strength\":0.9}},\"b\":{}}}}"));
		assertEquals(Map.of(), book.problems());
		List<Phase> phases = book.specs().get("test:leaf").program().phases();
		assertEquals(List.of("", "a", "b"), phases.stream().map(Phase::name).toList());
		assertEquals(List.of(), phases.getFirst().rules());
		assertEquals(Touch.Response.BOUNCE, phases.get(1).touch().block());
		assertEquals(new Expr.Num(0.9), phases.get(1).touch().strength());
	}

	@Test
	void doubtsWhatOtherFilesDoNotHave() {
		String emit = "{\"do\":[{\"emit\":{\"particle\":\"%s\",\"vars\":{\"heat\":1}}}]}";
		SpecBook book = SpecBook.read(Map.of(
				"test:a", file("\"rules\":[" + String.join(",", emit.formatted("test:b"), emit.formatted("test:c"), emit.formatted("flame"), emit.formatted("test:none")) + "]"),
				"test:b", file("\"vars\":{\"heat\":0}"),
				"test:c", file("\"vars\":{\"cold\":0}")));
		assertEquals(Map.of(), book.problems());
		assertEquals(Set.of("test:a"), book.doubts().keySet());
		List<String> doubts = book.doubts().get("test:a");
		assertEquals(3, doubts.size(), doubts.toString());
		assertTrue(doubts.get(0).contains("test:c") && doubts.get(1).contains("minecraft:flame") && doubts.get(2).contains("test:none"));
	}

	@Test
	void allowsAnInvisibleParticle() {
		assertEquals(List.of(), read("{\"textures\":[],\"quada\":{\"format\":1}}").textures());
	}
}
