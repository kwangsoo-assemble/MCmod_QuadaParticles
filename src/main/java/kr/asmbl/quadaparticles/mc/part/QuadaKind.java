/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.mc.draw.QuadaLayers;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * 이름 하나의 규격에 그림을 붙인 것. 팩을 다시 읽으면 새로 만든다.
 *
 * @param layers     그림마다의 층
 * @param complained 셈하다 난 오류를 이미 알렸나
 */
public record QuadaKind(ParticleSpec spec, List<TextureAtlasSprite> sprites, List<SingleQuadParticle.Layer> layers, AtomicBoolean complained) {
	public static QuadaKind of(ParticleSpec spec, List<TextureAtlasSprite> sprites) {
		return new QuadaKind(spec, List.copyOf(sprites),
				sprites.stream().map(sprite -> QuadaLayers.pick(spec.look(), sprite)).toList(), new AtomicBoolean());
	}

	/** 같은 파티클이 수백 개 떠 있어도 로그는 한 번만 */
	void complain(RuntimeException e) {
		if (this.complained.compareAndSet(false, true)) {
			QuadaParticles.LOGGER.error("{} 을 셈하다 오류가 나서 지웠다", this.spec.name(), e);
		}
	}
}
