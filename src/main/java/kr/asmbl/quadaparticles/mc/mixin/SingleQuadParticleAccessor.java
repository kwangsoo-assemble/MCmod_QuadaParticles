/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.mixin;

import net.minecraft.client.particle.SingleQuadParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 투명도는 밖에서 바꾸는 길이 없다 — `/ptc` 의 color 는 넷째 값이 투명도다. */
@Mixin(SingleQuadParticle.class)
public interface SingleQuadParticleAccessor {
	@Accessor("alpha")
	void quadaparticles$setAlpha(float alpha);
}
