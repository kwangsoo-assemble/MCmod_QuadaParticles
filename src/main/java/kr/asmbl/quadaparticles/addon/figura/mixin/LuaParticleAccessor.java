/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura.mixin;

import net.minecraft.client.particle.Particle;
import org.figuramc.figura.lua.api.particle.LuaParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lua 가 쥔 파티클은 안의 진짜 파티클을 내주지 않는다 — 씨앗값과 값을 넣으려면 꺼내야 한다. */
@Pseudo
@Mixin(value = LuaParticle.class, remap = false)
public interface LuaParticleAccessor {
	@Accessor("particle")
	Particle quadaparticles$particle();
}
