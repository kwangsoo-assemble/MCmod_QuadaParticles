/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura;

import com.google.gson.JsonElement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.addon.flashback.ReplayJump;
import kr.asmbl.quadaparticles.api.Burst;
import org.figuramc.figura.compat.ParticleCompat;
import org.figuramc.figura.serverdata.ServerDataModel.Signal;

/**
 * 서버의 `/ptc` 를 아바타보다 먼저 받아 튼다. 아바타를 안 쓰거나 옛 아바타를 쓰는 사람의 화면에도 똑같이 나온다.
 * 이 모드가 없는 화면에서는 지금처럼 아바타가 튼다 — 그래서 서버와 템플릿은 그대로 둔다.
 */
public final class PtcSignals {
	/** 같은 요청이 둘로 온다 — 보는 사람의 아바타에게 하나, 화면의 모든 아바타에게 하나 */
	private static final Set<String> NAMES = Set.of("CUSTOM_PARTICLE", "CUSTOM_PARTICLE_PROXY");
	/** 짝이 되는 신호는 곧바로 뒤따른다 · 오래 쥐면 되감은 리플레이에서 안 나온다 */
	private static final int REMEMBERED_TICKS = 20;

	/** 요청 이름 → 더 기억할 틱 */
	private static final Map<String, Integer> PLAYED = new HashMap<>();

	private PtcSignals() {
	}

	/** 틱마다 — 우리가 튼 신호를 목록에서 뺀다. 아바타는 못 듣는다. 리플레이를 건너뛰어 밀려온 것은 틀지 않고 뺀다. */
	public static void take(List<Signal> signals) {
		PLAYED.values().removeIf(left -> left <= 0);
		PLAYED.replaceAll((key, left) -> left - 1);
		boolean late = ReplayJump.settling();
		if (signals.isEmpty()) {
			return;
		}
		signals.removeIf(signal -> {
			if (!NAMES.contains(signal.name())) {
				return false;
			}
			if (!late) {
				play(signal.data());
			}
			return true;
		});
	}

	/** ⚠ 바닐라 이름만 — Figura 는 이름에 flash 가 들었으면 무엇이든 바닐라의 번쩍임으로 보고 색을 붙인다 */
	private static String modern(String name) {
		return name.contains(":") && !name.startsWith("minecraft:") ? name
				: new ParticleCompat(name).normalizeOptions().convertLegacy().getId();
	}

	private static void play(JsonElement data) {
		String key = PtcSignal.key(data);
		if (key != null && PLAYED.put(key, REMEMBERED_TICKS) != null) {
			return;
		}
		try {
			Burst burst = PtcSignal.read(data, PtcSignals::modern);
			if (burst != null) {
				burst.play();
			}
		} catch (RuntimeException e) {
			QuadaParticles.LOGGER.error("/ptc 를 틀지 못했다 - {}", data, e);
		}
	}
}
