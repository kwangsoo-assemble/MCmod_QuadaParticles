/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

/** 규칙이 밖으로 내는 것. */
public interface Out {
	/** @return 더 받을 수 없으면 false */
	boolean emit(Child child);

	void sound(String id, double x, double y, double z, double volume, double pitch);
}
