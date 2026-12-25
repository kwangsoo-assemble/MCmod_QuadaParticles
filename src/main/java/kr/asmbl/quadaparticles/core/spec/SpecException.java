/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.List;

/** 파티클 파일이 틀렸다. */
final class SpecException extends Exception {
	private final List<String> problems;

	/** @param problems 틀린 곳 전부 — 줄마다 «칸: 까닭» */
	SpecException(List<String> problems) {
		super(String.join("\n", problems));
		this.problems = List.copyOf(problems);
	}

	SpecException(String problem) {
		this(List.of(problem));
	}

	List<String> problems() {
		return this.problems;
	}
}
