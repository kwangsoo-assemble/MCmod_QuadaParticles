/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.mixin;

import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 짝표를 쥔 물건은 Minecraft 생성자의 지역 변수라, 엔진이 간직한 것을 꺼낸다. */
@Mixin(ParticleEngine.class)
public interface ParticleEngineAccessor {
	@Accessor("resourceManager")
	ParticleResources quadaparticles$resources();
}
