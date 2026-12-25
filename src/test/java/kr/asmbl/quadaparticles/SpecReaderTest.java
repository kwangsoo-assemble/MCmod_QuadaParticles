/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.List;
import java.util.Optional;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.core.spec.SpecException;
import kr.asmbl.quadaparticles.core.spec.SpecReader;
import org.junit.jupiter.api.Test;

class SpecReaderTest {
	private static Optional<ParticleSpec> read(String json) throws SpecException {
		return SpecReader.read("test:a", new StringReader(json));
	}

	private static void fails(String part, String json) {
		String message = assertThrows(SpecException.class, () -> read(json)).getMessage();
		assertTrue(message.contains(part), message);
	}

	@Test
	void readsOurFile() throws SpecException {
		ParticleSpec spec = read("{\"textures\":[\"test:a\",\"test:b\"],\"quada\":{\"format\":1}}").orElseThrow();
		assertEquals(new ParticleSpec("test:a", List.of("test:a", "test:b")), spec);
	}

	@Test
	void leavesVanillaFilesAlone() throws SpecException {
		assertTrue(read("{\"textures\":[\"minecraft:flame\"]}").isEmpty());
		assertTrue(read("{}").isEmpty());
		assertTrue(read("[]").isEmpty());
	}

	@Test
	void namesTheWrongField() {
		fails("JSON", "{\"quada\":");
		fails("quada:", "{\"quada\":1}");
		fails("quada.format", "{\"textures\":[\"test:a\"],\"quada\":{}}");
		fails("quada.format", "{\"textures\":[\"test:a\"],\"quada\":{\"format\":2}}");
		fails("textures", "{\"quada\":{\"format\":1}}");
		fails("textures", "{\"textures\":[],\"quada\":{\"format\":1}}");
		fails("textures[1]", "{\"textures\":[\"test:a\",3],\"quada\":{\"format\":1}}");
	}
}
