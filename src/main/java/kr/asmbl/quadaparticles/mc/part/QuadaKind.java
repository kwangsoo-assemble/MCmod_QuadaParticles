/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.mc.draw.QuadaLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.commands.ParseContext;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.commands.arguments.ValidationWrapper;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.sounds.SoundEvent;

/** 이름 하나의 규격에 그림을 붙인 것. 팩을 다시 읽으면 새로 만든다. */
public final class QuadaKind {
	private final ParticleSpec spec;
	/** 비었으면 안 보이는 파티클이다 */
	private final List<TextureAtlasSprite> sprites;
	private final TextureAtlasSprite anySprite;
	/** 단계마다 · 그림마다의 층 */
	private final List<List<SingleQuadParticle.Layer>> layers;

	private final Map<String, Optional<ParticleOptions>> children = new HashMap<>();
	private final Map<String, Optional<SoundEvent>> sounds = new HashMap<>();
	/** 이미 알린 문제 — 같은 파티클이 수백 개 떠 있어도 로그는 한 번만 */
	private final Set<String> told = new HashSet<>();

	/** @param missing 안 보이는 파티클도 바닐라에는 그림을 하나 줘야 한다 */
	public QuadaKind(ParticleSpec spec, List<TextureAtlasSprite> sprites, TextureAtlasSprite missing) {
		this.spec = spec;
		this.sprites = List.copyOf(sprites);
		this.anySprite = sprites.isEmpty() ? missing : sprites.getFirst();
		this.layers = spec.program().phases().stream()
				.map(phase -> sprites.stream().map(sprite -> QuadaLayers.pick(phase.look(), sprite)).toList()).toList();
	}

	public ParticleSpec spec() {
		return this.spec;
	}

	List<TextureAtlasSprite> sprites() {
		return this.sprites;
	}

	TextureAtlasSprite anySprite() {
		return this.anySprite;
	}

	SingleQuadParticle.Layer layer(int phase, int frame) {
		return this.layers.get(phase).get(frame);
	}

	/** @return 게임이 모르는 이름이면 빈 것 */
	Optional<ParticleOptions> child(String name, ClientLevel level) {
		return this.children.computeIfAbsent(name, key -> {
			try {
				return Optional.of(ParticleArgument.INSTANCE.parse(new StringReader(key), new ParseContext.Simple(
						PermissionSet.NO_PERMISSIONS, level.registryAccess(), level.enabledFeatures(), ValidationWrapper.Provider.LAZY)));
			} catch (CommandSyntaxException e) {
				QuadaParticles.LOGGER.warn("{} 이 낼 수 없는 파티클이다 - {}: {}", this.spec.name(), key, e.getMessage());
				return Optional.empty();
			}
		});
	}

	Optional<SoundEvent> sound(String name) {
		return this.sounds.computeIfAbsent(name, key -> {
			Identifier id = Identifier.tryParse(key);
			if (id == null) {
				QuadaParticles.LOGGER.warn("{} 의 소리 이름이 틀렸다 - {}", this.spec.name(), key);
			}
			return Optional.ofNullable(id).map(SoundEvent::createVariableRangeEvent);
		});
	}

	void complain(RuntimeException e) {
		if (this.told.add(e.getClass().getName())) {
			QuadaParticles.LOGGER.error("{} 을 셈하다 오류가 나서 지웠다", this.spec.name(), e);
		}
	}
}
