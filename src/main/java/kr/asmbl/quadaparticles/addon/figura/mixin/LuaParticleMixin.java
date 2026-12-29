/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura.mixin;

import kr.asmbl.quadaparticles.mc.part.QuadaParticle;
import net.minecraft.client.particle.Particle;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.lua.api.particle.LuaParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 어느 아바타가 불렀는지 적어 둔다 — 아바타는 자기가 부른 것만 지울 수 있다. newParticle 에 준 속도도 여기서 알린다. */
@Pseudo
@Mixin(value = LuaParticle.class, remap = false)
public abstract class LuaParticleMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void quadaparticles$rememberCaller(String name, Particle particle, Avatar owner, CallbackInfo ci) {
		if (particle instanceof QuadaParticle ours) {
			ours.setCaller(owner.owner);
			ours.keepSpeed();
		}
	}
}
