/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * 파티클이 낸 파티클.
 *
 * @param particle 우리 것이거나 바닐라 것의 이름
 * @param color    물려받은 색 {r, g, b} · 안 물려받으면 null
 */
public record Child(String particle, double x, double y, double z, double xd, double yd, double zd, long seed,
		Map<String, Double> vars, double @Nullable [] color) {
}
