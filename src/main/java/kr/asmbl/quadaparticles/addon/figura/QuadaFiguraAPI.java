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
import net.minecraft.client.particle.Particle;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.entries.FiguraAPI;
import org.figuramc.figura.lua.LuaNotNil;
import org.figuramc.figura.lua.LuaWhitelist;
import org.figuramc.figura.lua.api.particle.LuaParticle;
import org.jspecify.annotations.Nullable;

/**
 * 아바타 전역 {@code quadaParticles}.
 * 우리 것이 아닌 파티클 · 없는 이름을 받으면 아무 일도 하지 않고 로그에 한 번만 남긴다 — 아바타를 멈추지 않는다.
 * 씨앗값만은 조용히 넘긴다 — 템플릿이 바닐라 파티클에도 준다.
 */
@LuaWhitelist
public final class QuadaFiguraAPI implements FiguraAPI {
	private static final Set<String> TOLD = ConcurrentHashMap.newKeySet();

	@Override
	public FiguraAPI build(Avatar avatar) {
		return new QuadaFiguraAPI();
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
