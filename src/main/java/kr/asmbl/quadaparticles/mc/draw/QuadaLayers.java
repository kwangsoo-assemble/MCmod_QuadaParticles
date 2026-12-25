/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.Look;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * 바닐라에 없는 층 — 빛 더하기 · 벽 너머 · 부드러운 경계.
 * 렌더러가 같은 물건인지로 묶기 때문에 켜질 때 한 번만 만든다.
 */
public final class QuadaLayers {
	private static final Identifier VANILLA_SHADER = Identifier.withDefaultNamespace("core/particle");
	private static final Identifier OUR_SHADER = Identifier.fromNamespaceAndPath(QuadaParticles.MOD_ID, "core/particle");

	/** 부드러운 경계가 읽는 깊이 사본 */
	static final String WORLD_DEPTH = "WorldDepth";
	private static final BindGroupLayout WORLD_DEPTH_LAYOUT = BindGroupLayout.builder().withUniform(WORLD_DEPTH, UniformType.COMBINED_IMAGE_SAMPLER).build();

	/** 대상 알파는 그대로 둔다 */
	private static final BlendFunction ADD_LIGHT = new BlendFunction(BlendFactor.SRC_ALPHA, BlendFactor.ONE, BlendFactor.ZERO, BlendFactor.ONE);
	/** 빛은 뒤를 가리지 않으니 깊이를 쓰지 않는다 */
	private static final DepthStencilState BEHIND_WALLS_HIDDEN = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
	private static final DepthStencilState BEHIND_WALLS_SHOWN = new DepthStencilState(CompareOp.ALWAYS_PASS, false);

	private static final List<RenderPipeline> WORLD_PIPELINES = new ArrayList<>();
	private static final List<Map<@Nullable OitStage, RenderPipeline>> ALL = new ArrayList<>();

	private static final SingleQuadParticle.Layer ADD = layer("add", OUR_SHADER, ADD_LIGHT, BEHIND_WALLS_HIDDEN);
	private static final SingleQuadParticle.Layer ADD_THROUGH = layer("add_through", OUR_SHADER, ADD_LIGHT, BEHIND_WALLS_SHOWN);
	/** 바닐라 반투명과 달리 깊이를 쓰지 않는다 — 눈앞에 당겨 놓은 것 · 옅어진 가장자리가 뒤를 가리지 않게 */
	private static final SingleQuadParticle.Layer TRANSLUCENT = layer("translucent", VANILLA_SHADER, BlendFunction.TRANSLUCENT, BEHIND_WALLS_HIDDEN);
	private static final SingleQuadParticle.Layer TRANSLUCENT_THROUGH =
			layer("translucent_through", VANILLA_SHADER, BlendFunction.TRANSLUCENT, BEHIND_WALLS_SHOWN);

	/** 셰이더팩이 없을 때의 부드러운 판 — 투명 단계가 없으면 null 자리다 */
	private static final Map<@Nullable OitStage, RenderPipeline> SOFT_ADD = soft("add", ADD_LIGHT);
	private static final Map<@Nullable OitStage, RenderPipeline> SOFT_TRANSLUCENT = soft("translucent", BlendFunction.TRANSLUCENT);

	private QuadaLayers() {
	}

	public static SingleQuadParticle.Layer pick(Look look, TextureAtlasSprite sprite) {
		if (look.layer() == Look.Layer.ADD) {
			return look.seeThrough() ? ADD_THROUGH : ADD;
		}
		if (look.seeThrough()) {
			return TRANSLUCENT_THROUGH;
		}
		if (look.soft() > 0) {
			return TRANSLUCENT;
		}
		return switch (look.layer()) {
			case OPAQUE -> SingleQuadParticle.Layer.OPAQUE;
			case TRANSLUCENT -> SingleQuadParticle.Layer.TRANSLUCENT;
			default -> SingleQuadParticle.Layer.bySprite(sprite);
		};
	}

	/** 벽 너머 층을 깊이 시험이 있는 짝으로 — 다른 층은 그대로 */
	static SingleQuadParticle.Layer beforeWorld(SingleQuadParticle.Layer layer) {
		return layer == ADD_THROUGH ? ADD : layer == TRANSLUCENT_THROUGH ? TRANSLUCENT : layer;
	}

	static RenderPipeline soft(SingleQuadParticle.Layer layer, @Nullable OitStage stage) {
		return (layer == ADD ? SOFT_ADD : SOFT_TRANSLUCENT).get(stage);
	}

	/** 셰이더팩에 맡겨야 할 것 전부 — 투명 단계 판은 셰이더팩 화면에서 안 쓰여 뺀다 */
	public static List<RenderPipeline> worldPipelines() {
		return List.copyOf(WORLD_PIPELINES);
	}

	/** 팩을 읽을 때 미리 짜 둘 것 — 투명 단계 판은 바닐라의 «향상된 투명도» 에서만 쓰인다 */
	public static List<PipelineCache.Key> toPrecompile(boolean improvedTransparency) {
		List<PipelineCache.Key> keys = new ArrayList<>();
		for (Map<@Nullable OitStage, RenderPipeline> stages : ALL) {
			stages.forEach((stage, pipeline) -> {
				if (stage == null) {
					keys.add(new PipelineCache.Key(pipeline, RenderPassLayouts.COLOR_DEPTH.subpass(0)));
				} else if (improvedTransparency) {
					keys.add(new PipelineCache.Key(pipeline, stage.subpass()));
				}
			});
		}
		return keys;
	}

	private static SingleQuadParticle.Layer layer(String name, Identifier shader, BlendFunction blend, DepthStencilState depth) {
		Map<@Nullable OitStage, RenderPipeline> stages = stages(name, () -> base(shader, blend), blend, depth);
		WORLD_PIPELINES.add(stages.get(null));
		return new SingleQuadParticle.Layer(true, TextureAtlas.LOCATION_PARTICLES, stages::get);
	}

	private static Map<@Nullable OitStage, RenderPipeline> soft(String name, BlendFunction blend) {
		return stages("soft_" + name, () -> base(OUR_SHADER, blend).withShaderDefine("SOFT").withBindGroupLayout(WORLD_DEPTH_LAYOUT),
				blend, BEHIND_WALLS_HIDDEN);
	}

	/** 보통 판(null)과 투명 단계마다의 판 */
	private static Map<@Nullable OitStage, RenderPipeline> stages(String name, Supplier<RenderPipeline.Builder> base, BlendFunction blend, DepthStencilState depth) {
		Map<@Nullable OitStage, RenderPipeline> out = new HashMap<>();
		out.put(null, base.get()
				.withLocation(location("particle_" + name))
				.withColorTargetState(new ColorTargetState(blend))
				.withDepthStencilState(depth)
				.build());
		for (OitStage stage : OitStage.values()) {
			out.put(stage, stage(name, base.get(), blend, depth, stage));
		}
		ALL.add(out);
		return out;
	}

	private static RenderPipeline stage(String name, RenderPipeline.Builder base, BlendFunction blend, DepthStencilState depth, OitStage stage) {
		RenderPipeline.Builder builder = base.withSnippet(switch (stage) {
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
	private static RenderPipeline.Builder base(Identifier shader, BlendFunction blend) {
		RenderPipeline.Builder builder = RenderPipeline.builder();
		if (blend == ADD_LIGHT) {
			builder.withShaderDefine("ADD");
		}
		return builder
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
