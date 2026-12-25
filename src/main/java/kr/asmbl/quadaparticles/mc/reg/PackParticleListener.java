/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.reg;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.core.spec.SpecBook;
import net.minecraft.client.renderer.texture.SpriteLoader.Preparations;
import net.minecraft.client.resources.model.sprite.AtlasManager;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/** 팩을 읽을 때마다(켤 때 · F3+T) 파티클 파일을 읽어 {@link PackParticles} 에 넘긴다. */
public final class PackParticleListener implements PreparableReloadListener {
	private static final FileToIdConverter FILES = FileToIdConverter.json("particles");

	private final PackParticles particles = new PackParticles();

	/**
	 * @param specs  잘 읽힌 것
	 * @param broken 우리 것이지만 틀린 파일의 이름
	 */
	record Loaded(Map<Identifier, ParticleSpec> specs, Set<Identifier> broken) {
	}

	@Override
	public CompletableFuture<Void> reload(SharedState shared, Executor prepare, PreparationBarrier barrier, Executor apply) {
		ResourceManager manager = shared.resourceManager();
		CompletableFuture<Loaded> loaded = CompletableFuture.supplyAsync(() -> read(manager), prepare);
		CompletableFuture<Preparations> sprites = shared.get(AtlasManager.PENDING_STITCH).get(AtlasIds.PARTICLES);
		return CompletableFuture.allOf(loaded, sprites)
				.<Void>thenCompose(barrier::wait)
				.thenAcceptAsync(done -> {
					try {
						this.particles.apply(loaded.join(), sprites.join());
					} catch (RuntimeException | LinkageError e) {
						// 게임 판이 올라 등록부 꼴이 바뀌어도 팩 읽기는 끝까지 간다
						QuadaParticles.LOGGER.error("파티클을 등록하지 못했다", e);
					}
				}, apply);
	}

	private static Loaded read(ResourceManager manager) {
		Map<String, String> texts = new HashMap<>();
		Map<String, String> places = new HashMap<>();
		Set<Identifier> broken = new HashSet<>();
		for (Map.Entry<Identifier, Resource> file : FILES.listMatchingResources(manager).entrySet()) {
			Identifier id = FILES.fileToId(file.getKey());
			String place = file.getKey() + " (" + file.getValue().sourcePackId() + ")";
			places.put(id.toString(), place);
			try (Reader reader = file.getValue().openAsReader()) {
				texts.put(id.toString(), reader.readAllAsString());
			} catch (IOException e) {
				broken.add(id);
				QuadaParticles.LOGGER.error("{}: 파일을 읽지 못했다", place, e);
			}
		}

		SpecBook book = SpecBook.read(texts);
		book.problems().forEach((name, problems) -> {
			broken.add(Identifier.parse(name));
			QuadaParticles.LOGGER.error("{} 이 틀렸다 - 앞서 읽은 것이 있으면 그것을 이어 쓴다\n  {}", places.get(name), String.join("\n  ", problems));
		});
		book.doubts().forEach((name, doubts) ->
				QuadaParticles.LOGGER.warn("{} 은 읽었지만 어긋난 곳이 있다\n  {}", places.get(name), String.join("\n  ", doubts)));
		Map<Identifier, ParticleSpec> specs = new TreeMap<>();
		book.specs().forEach((name, spec) -> specs.put(Identifier.parse(name), spec));
		return new Loaded(specs, broken);
	}
}
