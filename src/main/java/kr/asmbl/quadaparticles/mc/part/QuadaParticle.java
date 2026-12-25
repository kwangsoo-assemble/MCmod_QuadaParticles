/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.mc.draw.QuadaLayers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;

/** 팩이 정한 파티클 하나 — 지금은 그림 한 장이 떠 있다 사라진다. */
public final class QuadaParticle extends SingleQuadParticle {
	private static final int LIFETIME = 40;

	private final Look look;
	private final Layer layer;

	QuadaParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, TextureAtlasSprite sprite, Look look) {
		super(level, x, y, z, sprite);
		// 속도를 받는 생성자는 바닐라가 멋대로 흩는다 — 준 값을 그대로 쓴다
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.lifetime = LIFETIME;
		this.look = look;
		this.layer = QuadaLayers.pick(look, sprite);
	}

	boolean isIn(Frustum frustum) {
		return frustum.pointInFrustum(this.x, this.y, this.z);
	}

	@Override
	public ParticleRenderType getGroup() {
		return QuadaGroup.TYPE;
	}

	@Override
	protected Layer getLayer() {
		return this.layer;
	}

	@Override
	protected int getLightCoords(float partialTick) {
		int light = this.look.light();
		return light == Look.WORLD_LIGHT ? super.getLightCoords(partialTick) : LightCoordsUtil.pack(light, light);
	}
}
