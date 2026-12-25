/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

/**
 * 이름 하나의 파티클을 만든다. 이름마다 하나이고, 팩을 다시 읽으면 속만 갈아 끼운다.
 * 어느 스레드에서 불려도 된다.
 */
public final class QuadaProvider implements ParticleProvider<ParticleOptions> {
	/** null 이면 팩에서 빠진 이름이다 — 등록부에서는 뺄 수 없어 아무것도 안 만든다 */
	private volatile @Nullable List<TextureAtlasSprite> sprites;

	public void bind(List<TextureAtlasSprite> sprites) {
		this.sprites = List.copyOf(sprites);
	}

	public void turnOff() {
		this.sprites = null;
	}

	@Override
	public @Nullable Particle createParticle(ParticleOptions options, ClientLevel level, double x, double y, double z,
			double xd, double yd, double zd, RandomSource random) {
		List<TextureAtlasSprite> now = this.sprites;
		return now == null ? null : new QuadaParticle(level, x, y, z, xd, yd, zd, now.getFirst());
	}
}
