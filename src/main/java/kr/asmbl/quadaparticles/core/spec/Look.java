/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

/**
 * 모습 칸 — {@code quada.look}.
 *
 * @param light 0 ~ 15 · {@link #WORLD_LIGHT} 면 놓인 자리의 밝기
 */
public record Look(Layer layer, boolean seeThrough, int light) {
	public static final int WORLD_LIGHT = -1;
	public static final int MAX_LIGHT = 15;
	public static final Look DEFAULT = new Look(Layer.BY_PICTURE, false, WORLD_LIGHT);

	public enum Layer {
		/** 안 적었을 때 — 그림에 반투명한 점이 있나로 고른다(바닐라와 같다) */
		BY_PICTURE,
		OPAQUE,
		TRANSLUCENT,
		ADD
	}
}
