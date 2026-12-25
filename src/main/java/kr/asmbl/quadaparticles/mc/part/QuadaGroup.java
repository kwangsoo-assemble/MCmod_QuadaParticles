/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.Objects;
import kr.asmbl.quadaparticles.core.sim.Limits;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;

/**
 * 우리 파티클만 담는 묶음. 월드가 바뀌면 게임이 새로 만든다.
 * QuadParticleGroup 을 물려받지 않는다 — AsyncParticles 가 그 갈래를 다른 스레드에서 돌린다.
 */
public final class QuadaGroup extends ParticleGroup<QuadaParticle> {
	public static final ParticleRenderType TYPE = new ParticleRenderType("quadaparticles:quads", "QP");

	private final QuadParticleRenderState state = new QuadParticleRenderState();
	private final LevelWorld world = new LevelWorld(Objects.requireNonNull(Minecraft.getInstance().level));

	public QuadaGroup(ParticleEngine engine) {
		super(engine);
		this.world.nextTick();
	}

	@Override
	public boolean add(Particle particle) {
		QuadaParticle ours = (QuadaParticle) particle;
		if (Limits.hasRoom(this.size(), ours.kind().spec().priority()) && super.add(particle)) {
			ours.birth(this.world);
			return true;
		}
		// 만든 쪽(Figura)이 아직 쥐고 있다 — 끝난 것임을 알린다
		particle.remove();
		return false;
	}

	@Override
	public void tickParticles() {
		this.world.nextTick();
		super.tickParticles();
	}

	@Override
	public ParticleGroupRenderState extractRenderState(Frustum frustum, Camera camera, float partialTick) {
		for (QuadaParticle particle : this.particles) {
			if (particle.isIn(frustum)) {
				particle.extract(this.state, camera, partialTick);
			}
		}
		return this.state;
	}
}
