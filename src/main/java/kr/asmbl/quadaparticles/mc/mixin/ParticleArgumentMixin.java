/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.brigadier.suggestion.Suggestions;
import java.util.concurrent.CompletableFuture;
import kr.asmbl.quadaparticles.mc.reg.PackParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.ParticleArgument;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 서버에 들어가 있으면 {@code /particle} 의 후보에서 우리 이름을 뺀다. 서버는 그 이름을 몰라 골라도 오류만 난다.
 * 싱글플레이는 등록부를 같이 쓰니 그대로 둔다.
 */
@Mixin(ParticleArgument.class)
abstract class ParticleArgumentMixin {
	@ModifyReturnValue(method = "listSuggestions", at = @At("RETURN"))
	private CompletableFuture<Suggestions> quadaparticles$hideOurs(CompletableFuture<Suggestions> vanilla) {
		if (Minecraft.getInstance().hasSingleplayerServer()) {
			return vanilla;
		}
		return vanilla.thenApply(all -> new Suggestions(all.getRange(),
				all.getList().stream().filter(one -> !PackParticles.registered(one.getText())).toList()));
	}
}
