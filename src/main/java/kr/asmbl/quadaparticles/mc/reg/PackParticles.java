/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.reg;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.mc.mixin.HolderReferenceAccessor;
import kr.asmbl.quadaparticles.mc.mixin.MappedRegistryAccessor;
import kr.asmbl.quadaparticles.mc.mixin.ParticleEngineAccessor;
import kr.asmbl.quadaparticles.mc.mixin.ParticleResourcesAccessor;
import kr.asmbl.quadaparticles.mc.part.QuadaKind;
import kr.asmbl.quadaparticles.mc.part.QuadaProvider;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.texture.SpriteLoader.Preparations;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/**
 * 팩의 파티클을 게임의 등록부와 짝표(타입 → 공급자)에 맞춘다. 메인 스레드에서만 부른다.
 *
 * <p>등록부에서는 뺄 수 없다. 팩에서 빠진 우리 이름은 아무것도 안 만드는 이름으로 남고,
 * 바꿔 끼운 바닐라 이름은 원래 공급자로 돌아간다.
 */
public final class PackParticles {
	private static Set<Identifier> names = Set.of();
	/** 등록부에 우리가 넣은 이름 — 팩에서 빠져도 남는다 · 바꿔 끼운 바닐라 이름은 없다 */
	private static final Set<Identifier> REGISTERED = ConcurrentHashMap.newKeySet();

	/** 지금 도는 것 — 새로 읽은 파일이 틀리면 여기 것을 이어 쓴다 */
	private Map<Identifier, ParticleSpec> active = Map.of();
	private final Map<Identifier, QuadaProvider> providers = new HashMap<>();
	/** 우리가 등록부에 넣지 않은 이름(바닐라 · 다른 모드)의 원래 공급자 */
	private final Map<Identifier, ParticleProvider<?>> originals = new HashMap<>();

	/** 지금 켜진 팩에 있는 우리 파티클인가 · 이름공간을 안 적으면 minecraft 다 */
	public static boolean has(String name) {
		Identifier id = Identifier.tryParse(name);
		return id != null && names.contains(id);
	}

	/** 우리가 등록부에 넣은 이름인가 — 서버는 모르는 이름이다 */
	public static boolean registered(String name) {
		Identifier id = Identifier.tryParse(name);
		return id != null && REGISTERED.contains(id);
	}

	void apply(PackParticleListener.Loaded loaded, Preparations sprites) {
		Map<Identifier, ParticleSpec> next = new TreeMap<>(loaded.specs());
		for (Identifier id : loaded.broken()) {
			ParticleSpec old = this.active.get(id);
			if (old != null) {
				next.put(id, old);
			}
		}

		Map<ParticleType<?>, ParticleProvider<?>> table = providerTable();
		TreeSet<String> missing = new TreeSet<>();
		int added = 0;
		for (Map.Entry<Identifier, ParticleSpec> entry : next.entrySet()) {
			Identifier id = entry.getKey();
			ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.getOptional(id).orElse(null);
			if (type == null) {
				type = register(id);
				added++;
			} else if (!this.providers.containsKey(id)) {
				this.originals.put(id, table.get(type));
			}
			QuadaProvider provider = this.providers.computeIfAbsent(id, key -> new QuadaProvider());
			provider.bind(new QuadaKind(entry.getValue(), sprites(entry.getValue(), sprites, missing), sprites.missing()));
			table.put(type, provider);
		}

		for (Identifier id : this.active.keySet()) {
			if (!next.containsKey(id)) {
				retire(id, table);
			}
		}
		this.active = next;
		names = Set.copyOf(next.keySet());

		if (!missing.isEmpty()) {
			QuadaParticles.LOGGER.warn("없는 그림: {}", String.join(", ", missing));
		}
		QuadaParticles.LOGGER.info("파티클 {}개 - 새로 등록 {}, 바꿔 끼움 {}, 틀린 파일 {}",
				next.size(), added, next.keySet().stream().filter(this.originals::containsKey).count(), loaded.broken().size());
	}

	private void retire(Identifier id, Map<ParticleType<?>, ParticleProvider<?>> table) {
		if (this.originals.containsKey(id)) {
			table.put(BuiltInRegistries.PARTICLE_TYPE.getValue(id), this.originals.remove(id));
			this.providers.remove(id);
		} else {
			this.providers.get(id).turnOff();
		}
	}

	private static Map<ParticleType<?>, ParticleProvider<?>> providerTable() {
		ParticleEngineAccessor engine = (ParticleEngineAccessor) Minecraft.getInstance().particleEngine;
		return ((ParticleResourcesAccessor) engine.quadaparticles$resources()).quadaparticles$providers();
	}

	/**
	 * 잠긴 등록부에 이름 하나를 넣는다.
	 * freeze() 를 다시 부르면 태그가 이미 묶여 있어 예외가 난다. 그래서 잠금 칸만 풀었다 되돌리고,
	 * freeze() 가 새 이름에 해 주었을 일(값 · 태그 · 부품 묶기)을 직접 한다.
	 */
	private static ParticleType<?> register(Identifier id) {
		ParticleType<?> type = FabricParticleTypes.simple();
		MappedRegistryAccessor lock = (MappedRegistryAccessor) BuiltInRegistries.PARTICLE_TYPE;
		boolean wasFrozen = lock.quadaparticles$isFrozen();
		lock.quadaparticles$setFrozen(false);
		try {
			Registry.register(BuiltInRegistries.PARTICLE_TYPE, id, type);
		} finally {
			lock.quadaparticles$setFrozen(wasFrozen);
		}
		REGISTERED.add(id);

		Holder.Reference<ParticleType<?>> holder = BuiltInRegistries.PARTICLE_TYPE.get(id).orElseThrow();
		HolderReferenceAccessor binder = (HolderReferenceAccessor) holder;
		binder.quadaparticles$bindValue(type);
		binder.quadaparticles$bindTags(List.of());
		if (!holder.areComponentsBound()) {
			holder.bindComponents(DataComponentMap.EMPTY);
		}
		return type;
	}

	private static List<TextureAtlasSprite> sprites(ParticleSpec spec, Preparations atlas, TreeSet<String> missing) {
		List<TextureAtlasSprite> out = new ArrayList<>(spec.textures().size());
		for (String name : spec.textures()) {
			Identifier id = Identifier.tryParse(name);
			TextureAtlasSprite sprite = id == null ? null : atlas.getSprite(id);
			if (sprite == null) {
				missing.add(name + " (" + spec.name() + ")");
				sprite = atlas.missing();
			}
			out.add(sprite);
		}
		return out;
	}
}
