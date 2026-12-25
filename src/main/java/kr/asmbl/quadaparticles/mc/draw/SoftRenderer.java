/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import kr.asmbl.quadaparticles.addon.iris.IrisHandover;
import net.fabricmc.fabric.api.client.rendering.v1.FeatureRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.SingleQuadParticle.Layer;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.FeatureRenderer;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.texture.TextureHandle;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * 블록에 가까워질수록 옅어지는 네모. 뒤에 있는 것의 깊이를 알아야 해서 화면 갈래마다 길이 다르다.
 *
 * <ul>
 * <li>셰이더팩 — 옅어지는 거리만 그림 행렬 칸에 실어 보내면 팩이 옅게 한다
 * <li>바닐라 — 월드를 그리는 중에는 깊이를 읽을 수 없다. 다 그린 뒤 깊이를 베끼고 따로 그린다
 * <li>바닐라의 «향상된 투명도» — 불투명한 것이 끝난 뒤 깊이를 베끼고, 제 차례에 그린다
 * </ul>
 */
public final class SoftRenderer implements FeatureRenderer<SoftRenderer.Submit> {
	private static final FeatureRendererType<Submit> TYPE = FeatureRendererType.create("QuadaParticles soft");

	/** 이번 프레임에 그릴 것이 있는 것 — 월드가 끝났다는 소식은 렌더러를 가리지 않고 온다 */
	private static @Nullable SoftRenderer waiting;
	private static @Nullable RenderTarget depthCopy;

	private final List<List<Batch>> groups = new ArrayList<>();
	private @Nullable FeatureFrameContext context;

	/** @param distance 옅어지기 시작하는 거리(블록) */
	record Submit(Quads quads, Layer layer, float distance) implements SubmitNode {
		@Override
		public FeatureRendererType<Submit> featureType() {
			return TYPE;
		}
	}

	private record Batch(StagedVertexBuffer.Draw draw, Layer layer, GpuBufferSlice transforms) {
	}

	public static void register() {
		// 게임이 월드 · 손 · 화면마다 렌더러를 따로 두고 따로 비운다 — 하나를 나눠 쓰면 그리기 전에 비워진다
		FeatureRendererRegistry.register(TYPE, SoftRenderer::new);
		LevelRenderEvents.AFTER_RENDER_PASS.register(context -> {
			if (waiting != null) {
				waiting.afterWorld();
			}
		});
	}

	@Override
	public void prepareGroup(FeatureFrameContext context, List<Submit> submits, boolean strictlyOrdered) {
		waiting = this;
		this.context = context;
		StagedVertexBuffer buffer = context.stagedVertexBuffer();
		List<Batch> batches = new ArrayList<>();
		for (Submit submit : submits) {
			StagedVertexBuffer.Draw draw = buffer.appendDraw(DefaultVertexFormat.PARTICLE, PrimitiveTopology.QUADS);
			submit.quads().write(buffer.getVertexBuilder(draw));
			buffer.requestIndexCount(draw);
			// 셰이더팩과의 약속 — 음수면 색은 두고 투명도만 옅게 한다
			batches.add(new Batch(draw, submit.layer(), RenderSystem.getDynamicUniforms().writeTransform(
					RenderSystem.getModelViewMatrixCopy(), new Matrix4f().m32(-submit.distance()))));
		}
		this.groups.add(batches);
	}

	@Override
	public void executeGroup(FeatureFrameContext context, @Nullable OitStage stage, RenderPass pass, int groupIndex, List<Submit> submits, boolean strictlyOrdered) {
		if (IrisHandover.packInUse()) {
			draw(this.groups.get(groupIndex), context, pass, stage, false);
		} else if (stage != null) {
			draw(this.groups.get(groupIndex), context, pass, stage, true);
		}
	}

	/** 월드의 첫 그리기가 끝났다 — «향상된 투명도» 면 반투명한 것은 아직이다 */
	private void afterWorld() {
		FeatureFrameContext context = this.context;
		if (context == null || IrisHandover.packInUse()) {
			return;
		}
		RenderTarget world = Minecraft.getInstance().gameRenderer.mainRenderTarget();
		copyDepth(world);
		if (Minecraft.getInstance().gameRenderer.useImprovedTransparency()) {
			return;
		}
		try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(() -> "QuadaParticles soft", RenderPassLayouts.COLOR_DEPTH,
				world.getColorTextureView(), Optional.empty(), world.getDepthTextureView(), OptionalDouble.empty())) {
			this.groups.forEach(group -> draw(group, context, pass, null, true));
		}
	}

	private static void copyDepth(RenderTarget world) {
		RenderTarget copy = depthCopy;
		if (copy == null || copy.width != world.width || copy.height != world.height
				|| copy.getDepthTexture().getFormat() != world.getDepthTexture().getFormat()) {
			if (copy != null) {
				copy.destroyBuffers();
			}
			copy = new TextureTarget("QuadaParticles depth", world.width, world.height, null, world.getDepthTexture().getFormat());
			depthCopy = copy;
		}
		copy.copyDepthFrom(world);
	}

	/** @param ours 우리 셰이더가 옅게 하나 — 아니면 셰이더팩이 한다 */
	private void draw(List<Batch> batches, FeatureFrameContext context, RenderPass pass, @Nullable OitStage stage, boolean ours) {
		RenderSystem.bindDefaultUniforms(pass);
		pass.setUniform("Sampler2", context.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
		for (Batch batch : batches) {
			StagedVertexBuffer.ExecuteInfo info = context.stagedVertexBuffer().getExecuteInfo(batch.draw());
			if (info == null) {
				continue;
			}
			RenderPipeline pipeline = ours ? QuadaLayers.soft(batch.layer(), stage) : batch.layer().pipelineProvider().apply(stage);
			pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline, pass.activeSubpass()));
			pass.setVertexBuffer(0, info.vertexBuffer().slice());
			pass.setIndexBuffer(info.indexBuffer(), info.indexType());
			pass.setUniform("DynamicTransforms", batch.transforms());
			TextureHandle texture = context.textureManager().getTexture(batch.layer().textureAtlasLocation());
			pass.setUniform("Sampler0", texture.textureView(), texture.sampler());
			if (ours) {
				pass.setUniform(QuadaLayers.WORLD_DEPTH, depthCopy.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
			}
			pass.drawIndexed(info.indexCount(), 1, info.firstIndex(), info.baseVertex(), 0);
		}
	}

	@Override
	public void finishExecute(FeatureFrameContext context) {
		this.groups.clear();
		this.context = null;
		if (waiting == this) {
			waiting = null;
		}
	}
}
