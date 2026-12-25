/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

/**
 * 엔티티 하나의 몸.
 *
 * @param box {x0, y0, z0, x1, y1, z1}
 * @param xd  이번 틱에 움직인 만큼
 */
public record Passer(double[] box, double xd, double yd, double zd) {
}
