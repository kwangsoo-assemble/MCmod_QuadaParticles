/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import org.jspecify.annotations.Nullable;

/**
 * 부르지 않아도 저절로 나오는 자리 하나.
 *
 * @param what     from 의 이름 · # 으로 시작하면 태그 · 구역만 적었으면 빈 글
 * @param area     이 안에서만 {x0, y0, z0, x1, y1, z1} · 안 적었으면 어디든
 * @param particle «이름공간:이름»
 * @param chance   한 번 뽑힐 때 나올 확률
 * @param count    나올 때 몇 개씩
 */
public record AutoRule(From from, String what, double @Nullable [] area, String particle, double chance, int count, At at) {
	static final int MAX_COUNT = 64;

	public enum From {
		BLOCK, ITEM, ENTITY,
		/** 막히지 않은 자리 어디서나 */
		BIOME
	}

	/** 나오는 쪽 상자의 어디에서 */
	public enum At {
		SURFACE, INSIDE, TOP, BOTTOM
	}

	public boolean covers(double x, double y, double z) {
		double[] a = this.area;
		return a == null || x >= a[0] && x < a[3] && y >= a[1] && y < a[4] && z >= a[2] && z < a[5];
	}
}
