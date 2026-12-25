/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.List;
import java.util.Map;

/**
 * 켜 둔 뿌리개 하나.
 *
 * @param dimension 있는 차원 · 빈 글이면 어디서나
 * @param color     {r, g, b}
 */
public record Emitter(String particle, String dimension, double x, double y, double z, long seed, Map<String, Double> vars, List<Double> color) {
}
