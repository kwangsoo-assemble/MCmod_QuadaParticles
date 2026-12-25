/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import org.jspecify.annotations.Nullable;

/** 규칙이 밖으로 내는 것. */
public interface Out {
	/** @return 더 받을 수 없으면 false */
	boolean emit(Child child);

	void sound(String id, double x, double y, double z, double volume, double pitch);

	/**
	 * 파티클에 일이 생겼다.
	 *
	 * @param what touch(새 면에 닿음) · phase(단계가 바뀜) · notify(규칙이 알림)
	 * @param name 단계나 알림의 이름 · 없으면 null
	 */
	void happen(String what, @Nullable String name);
}
