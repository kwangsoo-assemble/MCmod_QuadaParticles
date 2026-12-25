/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.Look;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;

/**
 * 바닐라에 없는 층 셋 — 빛 더하기 · 벽 너머.
 * 렌더러가 같은 물건인지로 묶기 때문에 켜질 때 한 번만 만든다.
 */
public final class QuadaLayers {
	private static final Identifier VANILLA_SHADER = Identifier.withDefaultNamespace("core/particle");
	private static final Identifier ADD_SHADER = Identifier.fromNamespaceAndPath(QuadaParticles.MOD_ID, "core/particle_add");

	/** 대상 알파는 그대로 둔다 */
	private static final BlendFunction ADD_LIGHT = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO, BlendFactor.ONE);
	/** 빛은 뒤를 가리지 않으니 깊이를 쓰지 않는다 */
	private static final DepthStencilState BEHIND_WALLS_HIDDEN = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
	private static final DepthStencilState BEHIND_WALLS_SHOWN = new DepthStencilState(CompareOp.ALWAYS_PASS, false);

	private static final List<RenderPipeline> WORLD_PIPELINES = new ArrayList<>();

	private static final SingleQuadParticle.Layer ADD = layer("add", ADD_SHADER, ADD_LIGHT, BEHIND_WALLS_HIDDEN);
	private static final SingleQuadParticle.Layer ADD_THROUGH = layer("add_through", ADD_SHADER, ADD_LIGHT, BEHIND_WALLS_SHOWN);
	private static final SingleQuadParticle.Layer TRANSLUCENT_THROUGH =
			layer("translucent_through", VANILLA_SHADER, BlendFunction.TRANSLUCENT, BEHIND_WALLS_SHOWN);

	private QuadaLayers() {
	}

	public static SingleQuadParticle.Layer pick(Look look, TextureAtlasSprite sprite) {
		if (look.layer() == Look.Layer.ADD) {
			return look.seeThrough() ? ADD_THROUGH : ADD;
		}
		if (look.seeThrough()) {
			return TRANSLUCENT_THROUGH;
		}
		return switch (look.layer()) {
			case OPAQUE -> SingleQuadParticle.Layer.OPAQUE;
			case TRANSLUCENT -> SingleQuadParticle.Layer.TRANSLUCENT;
			default -> SingleQuadParticle.Layer.bySprite(sprite);
		};
	}

	/** 셰이더팩에 맡겨야 할 것 전부 — 투명 단계 판은 셰이더팩 화면에서 안 쓰여 뺀다 */
	public static List<RenderPipeline> worldPipelines() {
		return List.copyOf(WORLD_PIPELINES);
	}

	private static SingleQuadParticle.Layer layer(String name, Identifier shader, BlendFunction blend, DepthStencilState depth) {
		RenderPipeline world = base(shader)
				.withLocation(location("particle_" + name))
				.withColorTargetState(new ColorTargetState(blend))
				.withDepthStencilState(depth)
				.build();
		WORLD_PIPELINES.add(world);

		Map<OitStage, RenderPipeline> stages = new EnumMap<>(OitStage.class);
		for (OitStage stage : OitStage.values()) {
			stages.put(stage, stage(name, shader, blend, depth, stage));
		}
		return new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, stage -> stage == null ? world : stages.get(stage));
	}

	private static RenderPipeline stage(String name, Identifier shader, BlendFunction blend, DepthStencilState depth, OitStage stage) {
		RenderPipeline.Builder builder = base(shader).withSnippet(switch (stage) {
			case DEPTH_BOUNDS -> RenderPipelines.OIT_DEPTH_BOUNDS_SNIPPET;
			case TRANSMITTANCE -> RenderPipelines.OIT_TRANSMITTANCE_SNIPPET;
			case ACCUMULATE -> RenderPipelines.OIT_ACCUMULATE_SNIPPET;
		});
		if (blend == ADD_LIGHT) {
			builder.withShaderDefine("OIT_ADDITIVE");
		}
		// 조각이 깊이 시험을 되돌려 놓으므로 그 뒤에 적는다
		return builder.withDepthStencilState(depth)
				.withLocation(location("oit_" + stage.name().toLowerCase(Locale.ROOT) + "_particle_" + name))
				.build();
	}

	/** 바닐라 파티클 파이프라인과 같은 묶음 · 정점 — 층마다 다른 것만 위에서 얹는다 */
	private static RenderPipeline.Builder base(Identifier shader) {
		return RenderPipeline.builder()
				.withVertexShader(VANILLA_SHADER)
				.withFragmentShader(shader)
				.withBindGroupLayout(BindGroupLayouts.GLOBALS)
				.withBindGroupLayout(BindGroupLayouts.PROJECTION)
				.withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
				.withBindGroupLayout(BindGroupLayouts.FOG)
				.withBindGroupLayout(BindGroupLayouts.SAMPLER0)
				.withBindGroupLayout(BindGroupLayouts.SAMPLER2)
				.withVertexBinding(0, DefaultVertexFormat.PARTICLE)
				.withPrimitiveTopology(PrimitiveTopology.QUADS);
	}

	private static Identifier location(String name) {
		return Identifier.fromNamespaceAndPath(QuadaParticles.MOD_ID, "pipeline/" + name);
	}
}
