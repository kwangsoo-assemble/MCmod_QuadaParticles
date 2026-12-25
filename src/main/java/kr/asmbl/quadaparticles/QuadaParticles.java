/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import kr.asmbl.quadaparticles.addon.figura.SharedState;
import kr.asmbl.quadaparticles.addon.iris.IrisHandover;
import kr.asmbl.quadaparticles.mc.auto.AutoListener;
import kr.asmbl.quadaparticles.mc.auto.AutoSpawner;
import kr.asmbl.quadaparticles.mc.draw.QuadaLayers;
import kr.asmbl.quadaparticles.mc.draw.SoftRenderer;
import kr.asmbl.quadaparticles.mc.part.QuadaGroup;
import kr.asmbl.quadaparticles.mc.part.Upkeep;
import kr.asmbl.quadaparticles.mc.reg.PackParticleListener;
import kr.asmbl.quadaparticles.mc.stats.Census;
import kr.asmbl.quadaparticles.mc.stats.StatsCommand;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleGroupRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.reloader.ResourceReloaderKeys;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 리소스팩의 particles/*.json 가운데 quada 칸이 있는 것을 진짜 파티클로 등록한다. */
public final class QuadaParticles implements ClientModInitializer {
	public static final String MOD_ID = "quadaparticles";
	public static final Logger LOGGER = LoggerFactory.getLogger("QuadaParticles");

	@Override
	public void onInitializeClient() {
		ParticleGroupRegistry.register(QuadaGroup.TYPE, QuadaGroup::new);
		SoftRenderer.register();
		IrisHandover.run(QuadaLayers.worldPipelines());
		SharedState.connect();
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> StatsCommand.register(dispatcher));
		ClientTickEvents.END_CLIENT_TICK.register(client -> Census.tickDone());
		Upkeep upkeep = new Upkeep();
		ClientTickEvents.START_CLIENT_TICK.register(upkeep::before);
		ClientTickEvents.END_CLIENT_TICK.register(upkeep::after);
		AutoSpawner spawner = new AutoSpawner();
		ClientTickEvents.START_CLIENT_TICK.register(spawner::tick);
		CommonLifecycleEvents.TAGS_LOADED.register((registries, client) -> {
			if (client) {
				spawner.forget();
			}
		});

		Identifier id = Identifier.fromNamespaceAndPath(MOD_ID, "particles");
		ResourceLoader loader = ResourceLoader.get(PackType.CLIENT_RESOURCES);
		loader.registerReloadListener(id, new PackParticleListener());
		// 바닐라가 떠 있는 파티클을 지운 뒤에 그림을 갈아 끼운다
		loader.addListenerOrdering(ResourceReloaderKeys.Client.PARTICLES, id);
		Identifier auto = Identifier.fromNamespaceAndPath(MOD_ID, "auto");
		loader.registerReloadListener(auto, new AutoListener(spawner));
		// 규칙이 부르는 이름이 등록된 뒤에 규칙을 바꾼다
		loader.addListenerOrdering(id, auto);
	}
}
