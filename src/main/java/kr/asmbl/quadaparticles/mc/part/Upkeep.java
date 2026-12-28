/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import kr.asmbl.quadaparticles.core.sim.WipeWatch;
import net.minecraft.client.Minecraft;

/** 서버가 정해 준 것을 틱마다 챙긴다 — 켜 둔 뿌리개와 «지워 달라». */
public final class Upkeep {
	private final Emitters emitters = new Emitters();
	private final WipeWatch wipes = new WipeWatch();

	/** 틱 앞에 — 같은 틱에 «지우고 새로 뿌려라» 가 와도 새것은 안 지워진다 */
	public void before(Minecraft client) {
		if (client.level == null) {
			this.wipes.leave();
			this.emitters.leave();
			return;
		}
		Shared shared = Shared.now();
		Shared.Wipe wipe = shared.wipe();
		if (this.wipes.hears(wipe == null ? null : wipe.number())) {
			Sweep.ask(wipe.tag(), null);
		}
		if (runs(client)) {
			this.emitters.tick(client.level, shared.emitters());
		}
	}

	/** 틱 뒤에 */
	public void after(Minecraft client) {
		if (runs(client)) {
			Sweep.tickDone();
		}
	}

	/** 이번 틱에 파티클이 도나 — 일시정지나 /tick freeze 면 안 돈다 */
	public static boolean runs(Minecraft client) {
		return !client.isPaused() && (client.level == null || client.level.tickRateManager().runsNormally());
	}
}
