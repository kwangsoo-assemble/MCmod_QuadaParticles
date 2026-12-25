/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import kr.asmbl.quadaparticles.addon.figura.PtcSignals;
import org.figuramc.figura.serverdata.ServerDataModel;
import org.figuramc.figura.serverdata.ServerDataStore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** 서버의 신호를 아바타에게 나누기 전에 `/ptc` 를 빼낸다 — Figura 에는 다른 모드가 신호를 듣는 길이 없다. */
@Pseudo
@Mixin(value = ServerDataStore.class, remap = false)
public abstract class ServerDataStoreMixin {
	@ModifyExpressionValue(method = "flushEvents", at = @At(value = "INVOKE",
			target = "Lorg/figuramc/figura/serverdata/ServerDataModel;drain()Lorg/figuramc/figura/serverdata/ServerDataModel$Drained;"))
	private static ServerDataModel.Drained quadaparticles$takePtc(ServerDataModel.Drained drained) {
		PtcSignals.take(drained.signals());
		return drained;
	}
}
