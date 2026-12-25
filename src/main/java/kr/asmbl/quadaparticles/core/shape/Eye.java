/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.shape;

/**
 * 보는 이.
 *
 * @param at    눈의 자리
 * @param right 화면의 오른쪽 · up 은 위 · back 은 화면에서 나를 향하는 쪽 — 모두 길이 1
 */
public record Eye(double[] at, double[] right, double[] up, double[] back) {
}
