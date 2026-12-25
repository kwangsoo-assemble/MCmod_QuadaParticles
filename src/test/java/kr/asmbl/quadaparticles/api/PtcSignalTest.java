/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.api;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.google.gson.JsonParser;
import java.util.Map;
import java.util.function.UnaryOperator;
import kr.asmbl.quadaparticles.addon.figura.PtcSignal;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** `/ptc` 신호를 읽는 꼴 — 아바타 템플릿과 같은 뜻이어야 한다 */
class PtcSignalTest {
	private static @Nullable Burst read(String json) {
		return PtcSignal.read(JsonParser.parseString(json), UnaryOperator.identity());
	}

	private static Burst sub(String sub) {
		Burst burst = read("{\"id\":\"global:a\",\"pos\":[1,2,3],\"sub\":" + sub + "}");
		assertNotNull(burst);
		return burst;
	}

	@Test
	void readsEverything() {
		Burst b = sub("""
				{"amount":10,"spread":[1,2,3],"vel":[0,0.1,0],"vel_spread":[4,5,6],"seed":42,"color":[255,127.5,0,51],
				 "gravity":0.5,"lifetime":20.9,"physics":false,"power":2,"vars":{"big":2,"tint":"0.5","bad":"x"},"tag":"boom"}""");
		assertEquals("global:a", b.particle);
		assertArrayEquals(new double[] {1, 2, 3}, b.at);
		assertEquals(10, b.amount);
		assertArrayEquals(new double[] {1, 2, 3}, b.spread);
		assertArrayEquals(new double[] {0, 0.1, 0}, b.velocity);
		assertArrayEquals(new double[] {4, 5, 6}, b.velocitySpread);
		assertEquals(42.0, b.seed);
		assertArrayEquals(new float[] {1, 0.5F, 0, 0.2F}, b.color);
		assertEquals(0.5F, b.gravity);
		assertEquals(20, b.lifetime);
		assertEquals(false, b.physics);
		assertEquals(2F, b.power);
		assertEquals(Map.of("big", 2.0, "tint", 0.5), b.vars);
		assertEquals("boom", b.tag);
	}

	@Test
	void leavesOutWhatIsWrong() {
		// 빈 CH 배열은 [] 로 온다
		for (String wrong : new String[] {"[]", "null", "{\"amount\":\"many\",\"spread\":[1,2],\"vel\":[1,null,2],\"color\":5,\"physics\":1,"
				+ "\"vars\":[],\"seed\":true,\"gravity\":\"NaN\",\"lifetime\":{}}"}) {
			Burst b = sub(wrong);
			assertEquals(1, b.amount);
			assertNull(b.spread);
			assertArrayEquals(new double[3], b.velocity);
			assertNull(b.color);
			assertNull(b.physics);
			assertNull(b.seed);
			assertNull(b.gravity);
			assertNull(b.lifetime);
			assertEquals(Map.of(), b.vars);
		}
	}

	@Test
	void keepsWithinLimits() {
		assertEquals(Burst.MOST, sub("{\"amount\":99999999999}").amount);
		assertEquals(1, sub("{\"amount\":-3}").amount);
		assertArrayEquals(new float[] {0.5F, 1, 1, 1}, sub("{\"color\":[0.5]}").color);
	}

	@Test
	void needsAParticleAndAPlace() {
		assertNull(read("{\"pos\":[1,2,3]}"));
		assertNull(read("{\"id\":5,\"pos\":[1,2,3]}"));
		assertNull(read("{\"id\":\"global:a\",\"pos\":[1,2]}"));
		assertNull(read("[]"));
	}

	@Test
	void knowsTheRequestByItsKey() {
		assertEquals("17", PtcSignal.key(JsonParser.parseString("{\"key\":\"17\"}")));
		assertNull(PtcSignal.key(JsonParser.parseString("{\"id\":\"a\"}")));
		assertNull(PtcSignal.key(JsonParser.parseString("[]")));
	}
}
