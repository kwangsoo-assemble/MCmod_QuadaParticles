/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.mixin;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 중력과 블록 충돌은 밖에서 바꾸는 길이 없다 — `/ptc` 는 바닐라 파티클에도 준다. */
@Mixin(Particle.class)
public interface ParticleAccessor {
	@Accessor("gravity")
	void quadaparticles$setGravity(float gravity);

	@Accessor("hasPhysics")
	void quadaparticles$setHasPhysics(boolean hasPhysics);
}
