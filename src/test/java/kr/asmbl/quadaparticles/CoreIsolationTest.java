/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** core 는 게임 없이 돌아야 한다 — 시뮬 도구가 이 폴더만 쓴다. */
class CoreIsolationTest {
	@Test
	void coreDoesNotTouchTheGame() throws IOException {
		Path core = Path.of("src/main/java/kr/asmbl/quadaparticles/core");
		try (Stream<Path> files = Files.walk(core)) {
			List<Path> sources = files.filter(f -> f.toString().endsWith(".java")).toList();
			assertFalse(sources.isEmpty());
			assertEquals(List.of(), sources.stream().filter(CoreIsolationTest::touchesGame).toList());
		}
	}

	private static boolean touchesGame(Path file) {
		try {
			String text = Files.readString(file);
			return Stream.of("net.minecraft", "com.mojang", "net.fabricmc", "quadaparticles.mc").anyMatch(text::contains);
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
