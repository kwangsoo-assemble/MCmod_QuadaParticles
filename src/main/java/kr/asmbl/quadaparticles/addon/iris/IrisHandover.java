/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.iris;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.List;
import kr.asmbl.quadaparticles.QuadaParticles;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.api.v0.IrisApi;
import net.irisshaders.iris.api.v0.IrisProgram;

/**
 * 우리 파이프라인을 셰이더팩의 반투명 파티클 프로그램에 맡긴다.
 * 안 맡긴 것은 셰이더팩 화면에서 그리기를 통째로 건너뛴다. 맡겨도 섞기와 깊이 시험은 우리 것이 그대로 쓰인다.
 * Iris 클래스는 이 파일에만 둔다 — Iris 가 없으면 {@link Api} 를 열지 않는다.
 */
public final class IrisHandover {
	private static final boolean HAS_IRIS = FabricLoader.getInstance().isModLoaded("iris");

	private IrisHandover() {
	}

	/** 지금 셰이더팩으로 그리나 */
	public static boolean packInUse() {
		return HAS_IRIS && Api.packInUse();
	}

	/** 켤 때 한 번만 — 같은 것을 두 번 맡기면 Iris 가 예외를 낸다 */
	public static void run(List<RenderPipeline> pipelines) {
		if (!HAS_IRIS) {
			return;
		}
		for (RenderPipeline pipeline : pipelines) {
			try {
				Api.assign(pipeline);
			} catch (RuntimeException | LinkageError e) {
				QuadaParticles.LOGGER.error("Iris 에 맡기지 못했다 - 셰이더팩을 켜면 이 층이 안 보인다: {}", pipeline.getLocation(), e);
			}
		}
	}

	private static final class Api {
		static boolean packInUse() {
			return IrisApi.getInstance().isShaderPackInUse();
		}

		static void assign(RenderPipeline pipeline) {
			IrisApi.getInstance().assignPipeline(pipeline, IrisProgram.PARTICLES_TRANSLUCENT);
		}
	}
}
