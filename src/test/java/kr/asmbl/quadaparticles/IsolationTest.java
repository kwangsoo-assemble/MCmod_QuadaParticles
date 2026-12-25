/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 폴더 사이의 선 — 넘으면 게임 없이 못 돌거나(core) Iris 없이 못 켜진다(addon/iris). */
class IsolationTest {
	private static final Path ROOT = Path.of("src/main/java/kr/asmbl/quadaparticles");

	@Test
	void coreDoesNotTouchTheGame() throws IOException {
		assertEquals(List.of(), sources(ROOT.resolve("core"))
				.filter(f -> mentions(f, "net.minecraft", "com.mojang", "net.fabricmc", "quadaparticles.mc", "quadaparticles.addon")).toList());
	}

	@Test
	void onlyTheIrisFolderNamesIris() throws IOException {
		Path iris = ROOT.resolve("addon/iris");
		assertEquals(List.of(), sources(ROOT).filter(f -> !f.startsWith(iris) && mentions(f, "net.irisshaders")).toList());
	}

	private static Stream<Path> sources(Path folder) throws IOException {
		try (Stream<Path> files = Files.walk(folder)) {
			List<Path> found = files.filter(f -> f.toString().endsWith(".java")).toList();
			assertFalse(found.isEmpty());
			return found.stream();
		}
	}

	private static boolean mentions(Path file, String... words) {
		try {
			String text = Files.readString(file);
			return Stream.of(words).anyMatch(text::contains);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
