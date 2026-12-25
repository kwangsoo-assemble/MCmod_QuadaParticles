/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.Map;
import java.util.function.Supplier;
import kr.asmbl.quadaparticles.core.sim.Air;
import org.jspecify.annotations.Nullable;

/**
 * 서버가 모두에게 정해 준 것. 아무도 안 이으면 아무것도 없다.
 *
 * @param emitters 켜 둔 뿌리개 — 이름표 → 무엇을 어디에
 * @param wipe     마지막으로 «지워 달라» 고 한 말
 */
public record Shared(Air air, Map<String, Emitter> emitters, @Nullable Wipe wipe) {
	public static final Shared NOTHING = new Shared(Air.CALM, Map.of(), null);

	/** @param tag 빈 글이면 모두 */
	public record Wipe(long number, String tag) {
	}

	private static Supplier<Shared> source = () -> NOTHING;

	/** @param source 메인 스레드에서 틱마다 묻는다 */
	public static void listen(Supplier<Shared> source) {
		Shared.source = source;
	}

	static Shared now() {
		return source.get();
	}
}
