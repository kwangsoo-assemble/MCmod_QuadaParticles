/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.QuadaParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** 켜 둔 뿌리개를 하나씩만 살려 둔다. 수명이 다하면 이어서 새로 낸다. */
final class Emitters {
	private static final double REACH = 128;
	/** 이만큼 안 움직이면 잃어버린 것이다 — 팩을 다시 읽거나 다른 모드가 버리면 죽었다는 말 없이 사라진다 */
	private static final int LOST_TICKS = 10;
	/** 이어서 내는 것마다 다른 난수 — 모든 화면에서 같은 차례다 */
	private static final long NEXT_SEED = 0x9E3779B97F4A7C15L;

	private static final Set<String> TOLD = new HashSet<>();

	private final Map<String, Lit> lit = new HashMap<>();
	private @Nullable ClientLevel level;

	/** 월드를 나갔다 — 놓지 않으면 나간 월드가 메모리에 남는다 */
	void leave() {
		this.level = null;
		this.lit.clear();
	}

	void tick(ClientLevel level, Map<String, Emitter> wanted) {
		if (level != this.level) {
			// 떠 있던 것은 월드와 함께 사라졌다
			this.level = level;
			this.lit.clear();
		}
		this.lit.entrySet().removeIf(each -> {
			Lit old = each.getValue();
			boolean stays = old.wish.equals(wanted.get(each.getKey())) && isNear(old.wish, level);
			if (!stays) {
				old.stop();
			}
			return !stays;
		});
		wanted.forEach((tag, wish) -> {
			if (isNear(wish, level)) {
				this.lit.computeIfAbsent(tag, key -> new Lit(key, wish)).tick(level);
			}
		});
	}

	private static boolean isNear(Emitter wish, ClientLevel level) {
		return (wish.dimension().isEmpty() || wish.dimension().equals(level.dimension().identifier().toString()))
				&& Minecraft.getInstance().gameRenderer.mainCamera().position().closerThan(new Vec3(wish.x(), wish.y(), wish.z()), REACH);
	}

	private static final class Lit {
		private final String tag;
		private final Emitter wish;
		private @Nullable QuadaParticle particle;
		private long seed;
		private int age;
		private int still = LOST_TICKS;

		Lit(String tag, Emitter wish) {
			this.tag = tag;
			this.wish = wish;
			this.seed = wish.seed();
		}

		void tick(ClientLevel level) {
			QuadaParticle now = this.particle;
			if (now != null && now.isAlive() && now.age() != this.age) {
				this.age = now.age();
				this.still = 0;
			} else {
				this.still++;
			}
			if (this.still >= LOST_TICKS) {
				stop();
				start(level);
			} else if (now != null && (!now.isAlive() || now.isLastTick())) {
				start(level);
			}
		}

		private void start(ClientLevel level) {
			this.particle = make(level);
			this.seed += NEXT_SEED;
			this.age = -1;
			this.still = 0;
		}

		private @Nullable QuadaParticle make(ClientLevel level) {
			ParticleOptions options;
			try {
				options = QuadaKind.parse(this.wish.particle(), level);
			} catch (CommandSyntaxException e) {
				tell("켜 둘 수 없는 파티클이다 - " + this.wish.particle() + ": " + e.getMessage());
				return null;
			}
			Particle made = Minecraft.getInstance().particleEngine.createParticle(options, this.wish.x(), this.wish.y(), this.wish.z(), 0, 0, 0);
			if (!(made instanceof QuadaParticle ours)) {
				if (made != null) {
					made.remove();
				}
				tell("켜 둘 수 있는 것은 quada 칸이 있는 파티클뿐이다 - " + this.wish.particle());
				return null;
			}
			ours.setSeed(this.seed);
			ours.addTag(this.tag);
			this.wish.vars().forEach(ours::setVar);
			if (this.wish.color().size() == 3) {
				ours.setColor(this.wish.color().get(0).floatValue(), this.wish.color().get(1).floatValue(), this.wish.color().get(2).floatValue());
			}
			return ours;
		}

		void stop() {
			if (this.particle != null) {
				this.particle.remove();
			}
		}

		private static void tell(String problem) {
			if (TOLD.add(problem)) {
				QuadaParticles.LOGGER.warn(problem);
			}
		}
	}
}
