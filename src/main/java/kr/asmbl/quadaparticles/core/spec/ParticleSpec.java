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
 * @param textures 그림 이름들 — 적힌 차례 그대로 · 비었으면 안 보이는 파티클이다
 * @param priority 0 ~ 3 · 많이 떠 있으면 낮은 것부터 안 받는다
 * @param tag      지울 때 부르는 이름표 · 없으면 빈 글
 */
public record ParticleSpec(String name, List<String> textures, int priority, String tag, Program program) {
	public static final int MAX_PRIORITY = 3;

	public ParticleSpec {
		textures = List.copyOf(textures);
	}
}
