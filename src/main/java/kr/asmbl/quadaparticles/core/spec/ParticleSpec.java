/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.List;

/**
 * 파티클 파일 한 장을 읽은 것 — 이어받기까지 풀렸다.
 *
 * @param name     «이름공간:이름»
 * @param textures 그림 이름들 — 적힌 차례 그대로 · 비지 않는다
 */
public record ParticleSpec(String name, List<String> textures, Look look, Program program) {
	public ParticleSpec {
		textures = List.copyOf(textures);
	}
}
