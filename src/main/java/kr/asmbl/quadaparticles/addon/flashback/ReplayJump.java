/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.flashback;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import kr.asmbl.quadaparticles.QuadaParticles;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;

/**
 * 리플레이에서 앞뒤로 건너뛰었나.
 * 앞으로 건너뛰면 그 사이의 신호가 한꺼번에 온다 — 그대로 틀면 지나온 폭발이 한자리에서 모두 터진다.
 */
public final class ReplayJump {
	/** 이보다 많이 움직였으면 건너뛴 것이다 · 빨리 감기로는 한 틱에 이만큼 못 간다 */
	private static final int LEAP = 10;
	/** 건너뛴 뒤 밀린 신호가 다 올 때까지 */
	private static final int SETTLE_TICKS = 2;

	private static @Nullable MethodHandle server;
	private static @Nullable MethodHandle tick;
	private static int last = -1;
	private static int settling;

	static {
		if (FabricLoader.getInstance().isModLoaded("flashback")) {
			try {
				MethodHandles.Lookup lookup = MethodHandles.publicLookup();
				Class<?> replay = Class.forName("com.moulberry.flashback.playback.ReplayServer");
				tick = lookup.findVirtual(replay, "getReplayTick", MethodType.methodType(int.class))
						.asType(MethodType.methodType(int.class, Object.class));
				server = lookup.findStatic(Class.forName("com.moulberry.flashback.Flashback"), "getReplayServer",
						MethodType.methodType(replay)).asType(MethodType.methodType(Object.class));
			} catch (ReflectiveOperationException | LinkageError e) {
				QuadaParticles.LOGGER.warn("Flashback 의 지금 틱을 못 읽는다 - 리플레이를 건너뛰면 지나온 /ptc 가 한꺼번에 나온다", e);
			}
		}
	}

	private ReplayJump() {
	}

	/** 클라 틱마다 한 번 묻는다 */
	public static boolean settling() {
		int now = now();
		if (last >= 0 && now >= 0 && (now < last || now - last > LEAP)) {
			settling = SETTLE_TICKS;
		} else if (settling > 0) {
			settling--;
		}
		last = now;
		return settling > 0;
	}

	/** 리플레이가 아니면 -1 */
	private static int now() {
		if (server == null || tick == null) {
			return -1;
		}
		try {
			Object replay = (Object) server.invokeExact();
			return replay == null ? -1 : (int) tick.invokeExact(replay);
		} catch (Throwable e) {
			QuadaParticles.LOGGER.warn("리플레이의 지금 틱을 못 읽었다", e);
			server = null;
			return -1;
		}
	}
}
