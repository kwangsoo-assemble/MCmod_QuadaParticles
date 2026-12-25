/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.addon.figura.mixin.LuaParticleAccessor;
import kr.asmbl.quadaparticles.mc.part.QuadaParticle;
import kr.asmbl.quadaparticles.mc.part.Sweep;
import kr.asmbl.quadaparticles.mc.reg.PackParticles;
import net.minecraft.client.particle.Particle;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.entries.FiguraAPI;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.api.particle.LuaParticle;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.model.FiguraModelPart;
import org.jspecify.annotations.Nullable;
import org.luaj.vm2.LuaFunction;

/**
 * 아바타 전역 {@code quadaParticles}.
 * 우리 것이 아닌 파티클 · 없는 이름을 받으면 아무 일도 하지 않고 로그에 한 번만 남긴다 — 아바타를 멈추지 않는다.
 * 씨앗값 · 이름표 · 놓아 주기만은 조용히 넘긴다 — 템플릿이 바닐라 파티클에도 부른다.
 */
@LuaWhitelist
public final class QuadaFiguraAPI implements FiguraAPI {
	private static final Set<String> TOLD = ConcurrentHashMap.newKeySet();

	/** 게임이 켜질 때 만드는 첫 하나에만 없다 — 아바타마다 {@link #build} 로 새로 만든다 */
	private final @Nullable Avatar avatar;

	public QuadaFiguraAPI() {
		this(null);
	}

	private QuadaFiguraAPI(@Nullable Avatar avatar) {
		this.avatar = avatar;
	}

	@Override
	public FiguraAPI build(Avatar avatar) {
		return new QuadaFiguraAPI(avatar);
	}

	@Override
	public String getName() {
		return "quadaParticles";
	}

	@Override
	public Collection<Class<?>> getWhitelistedClasses() {
		return List.of(QuadaFiguraAPI.class);
	}

	@Override
	public Collection<Class<?>> getDocsClasses() {
		return List.of();
	}

	/** 씨앗값 — 부른 그 틱 안에서만 통한다. 같은 값이면 누구 화면에서나 같은 모습이다. */
	@LuaWhitelist
	public QuadaFiguraAPI setSeed(@LuaNotNil LuaParticle particle, @LuaNotNil Double seed) {
		if (inside(particle) instanceof QuadaParticle ours && !ours.setSeed(seed.longValue())) {
			tell("setSeed 는 newParticle 을 부른 그 틱 안에서만 통한다 - " + particle);
		}
		return this;
	}

	/** 파티클 파일의 vars 를 바꾼다 */
	@LuaWhitelist
	public QuadaFiguraAPI setVar(@LuaNotNil LuaParticle particle, @LuaNotNil String name, @LuaNotNil Double value) {
		QuadaParticle ours = ours(particle);
		if (ours != null && !ours.setVar(name, value)) {
			tell("vars 에 없는 이름 " + name + " - " + particle);
		}
		return this;
	}

	/** @return 우리 파티클이 아니거나 없는 이름이면 nil */
	@LuaWhitelist
	public @Nullable Double getVar(@LuaNotNil LuaParticle particle, @LuaNotNil String name) {
		QuadaParticle ours = ours(particle);
		double value = ours == null ? Double.NaN : ours.getVar(name);
		return Double.isNaN(value) ? null : value;
	}

	/** 지울 때 부르는 이름표를 하나 더 붙인다 */
	@LuaWhitelist
	public QuadaFiguraAPI setTag(@LuaNotNil LuaParticle particle, @LuaNotNil String tag) {
		if (inside(particle) instanceof QuadaParticle ours) {
			ours.addTag(tag);
		}
		return this;
	}

	/** 이 아바타의 것이 아니게 한다 — {@link #clear} 가 안 지운다. 서버의 부탁으로 대신 낸 파티클에 쓴다. */
	@LuaWhitelist
	public QuadaFiguraAPI release(@LuaNotNil LuaParticle particle) {
		if (inside(particle) instanceof QuadaParticle ours) {
			ours.setCaller(null);
		}
		return this;
	}

	/** 파티클을 모델 파츠의 피벗으로 옮기고 함께 움직인다. 파츠가 숨겨지거나 안 그려지면 마지막 자리에 머문다. */
	@LuaWhitelist
	public QuadaFiguraAPI follow(@LuaNotNil LuaParticle particle, @LuaNotNil FiguraModelPart part) {
		QuadaParticle ours = ours(particle);
		if (ours != null) {
			ours.follow(out -> pivotOf(part, out));
		}
		return this;
	}

	@LuaWhitelist
	public QuadaFiguraAPI unfollow(@LuaNotNil LuaParticle particle) {
		QuadaParticle ours = ours(particle);
		if (ours != null) {
			ours.unfollow();
		}
		return this;
	}

	/** @param function 함수(일, 파티클, 이름) · nil 이면 그만 듣는다 */
	@LuaWhitelist
	public QuadaFiguraAPI onEvent(@LuaNotNil LuaParticle particle, @Nullable LuaFunction function) {
		QuadaParticle ours = ours(particle);
		Avatar avatar = this.avatar;
		if (ours != null && avatar != null) {
			ours.listen(function == null ? null : (what, name) -> avatar.queueLuaCall(lua -> function, what, particle, name));
		}
		return this;
	}

	/**
	 * 이 아바타가 부른 것만 바로 지운다.
	 *
	 * @param tag nil 이면 모두
	 */
	@LuaWhitelist
	public QuadaFiguraAPI clear(@Nullable String tag) {
		if (this.avatar != null) {
			Sweep.ask(tag == null ? "" : tag, this.avatar.owner);
		}
		return this;
	}

	/** 지금 켜진 리소스팩에 있는 QuadaParticles 파티클인가 */
	@LuaWhitelist
	public boolean isCustom(@LuaNotNil String name) {
		return PackParticles.has(name);
	}

	/** 한 번도 안 그려진 파츠는 원점에 있다고 나온다 — 그 값은 안 쓴다 */
	private static boolean pivotOf(FiguraModelPart part, double[] out) {
		FiguraMat4 world = part.savedPartToWorldMat;
		if (world.v14 == 0 && world.v24 == 0 && world.v34 == 0) {
			return false;
		}
		out[0] = world.v14;
		out[1] = world.v24;
		out[2] = world.v34;
		return true;
	}

	private static @Nullable QuadaParticle ours(LuaParticle particle) {
		if (inside(particle) instanceof QuadaParticle ours) {
			return ours;
		}
		tell("QuadaParticles 의 파티클이 아니다 - " + particle);
		return null;
	}

	private static Particle inside(LuaParticle particle) {
		return ((LuaParticleAccessor) (Object) particle).quadaparticles$particle();
	}

	private static void tell(String problem) {
		if (TOLD.add(problem)) {
			QuadaParticles.LOGGER.warn("quadaParticles: {}", problem);
		}
	}

	@Override
	public String toString() {
		return "QuadaParticlesAPI";
	}
}
