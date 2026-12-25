/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.expr;

/** 수식을 읽지 못했다 — 글 끝에 몇 번째 글자인지 적는다. */
public final class ExprException extends Exception {
	/** @param at 0부터 센 자리 */
	ExprException(String message, int at) {
		super(message + " (" + (at + 1) + "번째 글자)");
	}
}
