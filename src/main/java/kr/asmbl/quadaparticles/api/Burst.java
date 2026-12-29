/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.api;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.sim.Scatter;
import kr.asmbl.quadaparticles.mc.mixin.ParticleAccessor;
import kr.asmbl.quadaparticles.mc.mixin.SingleQuadParticleAccessor;
import kr.asmbl.quadaparticles.mc.part.QuadaKind;
import kr.asmbl.quadaparticles.mc.part.QuadaParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.WakeParticle;
import net.minecraft.core.particles.ParticleOptions;
import org.jspecify.annotations.Nullable;

/**
 * 파티클을 한 번 튼다 — `/ptc` 도 다른 모드도 이 창구로 부른다. 안 적은 것은 파티클이 정한 대로다.
 * <pre>{@code
 * Burst.of("global:fire/explosion", x, y, z).seed(7).var("big", 2).color(1, 0.4F, 0.2F, 1).play();
 * }</pre>
 * 바닐라 파티클도 되지만 {@link #var} 와 {@link #tag} 는 quada 칸이 있는 것만 안다.
 */
public final class Burst {
	/** 한 번에 이보다 많이는 안 낸다 */
	public static final int MOST = 256;
	/** 물결 파티클은 이보다 오래 살면 그림이 모자라 게임이 꺼진다 */
	private static final int WAKE_LIFETIME = 60;

	private static final Set<String> TOLD = new HashSet<>();

	final String particle;
	final double[] at;
	int amount = 1;
	final double[] velocity = new double[3];
	double @Nullable [] spread;
	double @Nullable [] velocitySpread;
	@Nullable Double seed;
	float @Nullable [] color;
	@Nullable Float gravity;
	@Nullable Integer lifetime;
	@Nullable Boolean physics;
	@Nullable Float power;
	@Nullable String tag;
	final Map<String, Double> vars = new HashMap<>();

	private Burst(String particle, double x, double y, double z) {
		this.particle = particle;
		this.at = new double[] {x, y, z};
	}

	/** @param particle «이름공간:이름» · 바닐라 것은 뒤에 {…} 를 붙일 수 있다 */
	public static Burst of(String particle, double x, double y, double z) {
		return new Burst(particle, x, y, z);
	}

	/** 몇 개 · 1 ~ {@link #MOST} */
	public Burst amount(int amount) {
		this.amount = Math.clamp(amount, 1, MOST);
		return this;
	}

	/** 자리를 하나하나 흩는 폭 — 축마다 양쪽으로 */
	public Burst spread(double x, double y, double z) {
		this.spread = new double[] {x, y, z};
		return this;
	}

	/** 한 틱에 가는 만큼 · 0 이 아니면 파티클 파일의 birth 속도를 이긴다 */
	public Burst velocity(double x, double y, double z) {
		this.velocity[0] = x;
		this.velocity[1] = y;
		this.velocity[2] = z;
		return this;
	}

	/** 속도를 하나하나 흩는 폭 — 축마다 양쪽으로 */
	public Burst velocitySpread(double x, double y, double z) {
		this.velocitySpread = new double[] {x, y, z};
		return this;
	}

	/** 같은 값이면 늘 같은 모습이다 · 안 주면 부를 때마다 다르다 */
	public Burst seed(double seed) {
		this.seed = seed;
		return this;
	}

	/** 0 ~ 1 */
	public Burst color(float r, float g, float b, float a) {
		this.color = new float[] {r, g, b, a};
		return this;
	}

	public Burst gravity(float gravity) {
		this.gravity = gravity;
		return this;
	}

	/** @param ticks 몇 틱 사나 */
	public Burst lifetime(int ticks) {
		this.lifetime = Math.max(ticks, 0);
		return this;
	}

	/** 블록에 부딪히나 */
	public Burst physics(boolean physics) {
		this.physics = physics;
		return this;
	}

	/** 속도 배율 */
	public Burst power(float power) {
		this.power = power;
		return this;
	}

	/** 파티클 파일의 vars 하나를 바꾼다 */
	public Burst var(String name, double value) {
		this.vars.put(name, value);
		return this;
	}

	/** 지울 때 부르는 이름표 */
	public Burst tag(String tag) {
		this.tag = tag;
		return this;
	}

	/**
	 * 튼다. ⚠ 메인 스레드에서만 부른다.
	 *
	 * @return 나온 개수 · 게임이 모르는 이름이면 0
	 */
	public int play() {
		Minecraft client = Minecraft.getInstance();
		ClientLevel level = client.level;
		if (level == null) {
			return 0;
		}
		ParticleOptions options;
		try {
			options = QuadaKind.parse(this.particle, level);
		} catch (CommandSyntaxException e) {
			tell("틀 수 없는 파티클이다 - " + this.particle + ": " + e.getMessage());
			return 0;
		}
		Scatter scatter = new Scatter(this.seed);
		int made = 0;
		for (int i = 0; i < this.amount; i++) {
			Scatter.One one = scatter.next(this.spread, this.velocitySpread);
			Particle particle = client.particleEngine.createParticle(options,
					this.at[0] + one.offset()[0], this.at[1] + one.offset()[1], this.at[2] + one.offset()[2],
					this.velocity[0] + one.push()[0], this.velocity[1] + one.push()[1], this.velocity[2] + one.push()[2]);
			if (particle != null) {
				dress(particle, one.seed());
				made++;
			}
		}
		return made;
	}

	private void dress(Particle particle, long seed) {
		if (this.color != null && particle instanceof SingleQuadParticle quad) {
			quad.setColor(this.color[0], this.color[1], this.color[2]);
			((SingleQuadParticleAccessor) quad).quadaparticles$setAlpha(this.color[3]);
		}
		if (this.gravity != null) {
			((ParticleAccessor) particle).quadaparticles$setGravity(this.gravity);
		}
		if (this.lifetime != null) {
			particle.setLifetime(particle instanceof WakeParticle ? Math.min(this.lifetime, WAKE_LIFETIME) : this.lifetime);
		}
		if (this.physics != null) {
			((ParticleAccessor) particle).quadaparticles$setHasPhysics(this.physics);
		}
		if (this.power != null) {
			particle.setPower(this.power);
		}
		if (particle instanceof QuadaParticle ours) {
			ours.keepSpeed();
			ours.setSeed(seed);
			this.vars.forEach((name, value) -> {
				if (!ours.setVar(name, value)) {
					tell("vars 에 없는 이름 " + name + " - " + this.particle);
				}
			});
			if (this.tag != null) {
				ours.addTag(this.tag);
			}
		}
	}

	private static void tell(String problem) {
		if (TOLD.add(problem)) {
			QuadaParticles.LOGGER.warn(problem);
		}
	}
}
