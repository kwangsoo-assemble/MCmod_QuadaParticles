/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

/** 파티클 파일이 틀렸다 — 글에 틀린 칸을 적는다. */
public final class SpecException extends Exception {
	public SpecException(String message) {
		super(message);
	}
}
