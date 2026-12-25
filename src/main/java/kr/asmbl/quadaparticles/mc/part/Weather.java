/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.function.Supplier;
import kr.asmbl.quadaparticles.core.sim.Air;

/** 바람 · 힘 지점을 어디서 듣나. 아무도 안 이으면 잔잔하다. */
public final class Weather {
	private static Supplier<Air> source = () -> Air.CALM;

	private Weather() {
	}

	/** @param source 메인 스레드에서 틱마다 한 번 묻는다 */
	public static void listen(Supplier<Air> source) {
		Weather.source = source;
	}

	static Air now() {
		return source.get();
	}
}
