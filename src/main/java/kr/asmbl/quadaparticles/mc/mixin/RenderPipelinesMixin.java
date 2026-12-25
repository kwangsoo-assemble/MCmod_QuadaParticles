/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.pipeline.PipelineCache;
import java.util.stream.Stream;
import kr.asmbl.quadaparticles.mc.draw.QuadaLayers;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 팩을 읽을 때 우리 파이프라인도 미리 짜 둔다. 안 그러면 처음 쓰는 순간 화면이 멈칫한다. */
@Mixin(RenderPipelines.class)
abstract class RenderPipelinesMixin {
	@ModifyReturnValue(method = "dynamicPipelinesToPrecompile", at = @At("RETURN"))
	private static Stream<PipelineCache.Key> quadaparticles$addOurs(Stream<PipelineCache.Key> vanilla, ShaderManager.PipelineCompilationContext context) {
		return Stream.concat(vanilla, QuadaLayers.toPrecompile(context.options().improvedTransparency).stream());
	}
}
