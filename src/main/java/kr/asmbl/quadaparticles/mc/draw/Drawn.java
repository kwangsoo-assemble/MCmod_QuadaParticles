/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.addon.iris.IrisHandover;
import kr.asmbl.quadaparticles.core.shape.Eye;
import kr.asmbl.quadaparticles.core.shape.Mesh;
import kr.asmbl.quadaparticles.core.shape.Pose;
import kr.asmbl.quadaparticles.core.shape.Shaper;
import net.fabricmc.fabric.api.client.rendering.v1.SubmitRenderPhases;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle.Layer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.ARGB;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 한 프레임에 그릴 것 전부.
 * 네모는 바닐라 파티클 렌더러가, 부드러운 경계가 있는 네모는 {@link SoftRenderer} 가, 모델은 바닐라 아이템 렌더러가 그린다.
 */
public final class Drawn extends QuadParticleRenderState {
	/**
	 * 벽 너머 파티클을 눈앞 이만큼까지 당긴다. 셰이더팩을 켜면 1인칭 팔이 0.09 ~ 0.23 칸 깊이에 그려져 있다.
	 * 그 뒤 · 월드 앞에 두면 깊이 시험을 켠 채로도 벽은 뚫고 팔은 안 덮는다.
	 */
	private static final float BEFORE_WORLD = 0.25F;

	private final Map<Layer, Quads> quads = new IdentityHashMap<>();
	/** 눈앞으로 당겨 그릴 것 — 같은 층의 {@link #quads} 다음에 그린다 */
	private final Map<Layer, Quads> pulled = new IdentityHashMap<>();
	private final Map<Soft, Quads> softQuads = new HashMap<>();
	private final List<Item> items = new ArrayList<>();
	private final Shaper shaper = new Shaper();
	private final Brush brush = new Brush();
	private Eye eye = new Eye(new double[3], new double[] {1, 0, 0}, new double[] {0, 1, 0}, new double[] {0, 0, 1});
	private boolean pulls;
	private Vector3f swayed = new Vector3f();

	private record Soft(Layer layer, double distance) {
	}

	private record Item(ItemStackRenderState model, Matrix4f place, int light) {
	}

	/** 프레임마다 처음 한 번 */
	public void look(Camera camera) {
		Quaternionf turn = camera.rotation();
		this.eye = new Eye(new double[] {camera.position().x, camera.position().y, camera.position().z},
				way(turn, 1, 0, 0), way(turn, 0, 1, 0), way(turn, 0, 0, 1));
		this.pulls = IrisHandover.packInUse();
	}

	private static double[] way(Quaternionf turn, float x, float y, float z) {
		Vector3f way = turn.transform(new Vector3f(x, y, z));
		return new double[] {way.x, way.y, way.z};
	}

	public Eye eye() {
		return this.eye;
	}

	public Shaper shaper() {
		return this.shaper;
	}

	/** @return 다음에 부를 때까지만 쓴다 */
	public Mesh brush(Layer layer, double soft, TextureAtlasSprite sprite, int color, int light) {
		Layer behind = this.pulls ? QuadaLayers.beforeWorld(layer) : layer;
		if (soft > 0) {
			this.brush.target = this.softQuads.computeIfAbsent(new Soft(layer, soft), key -> new Quads());
		} else {
			Quads plain = this.quads.computeIfAbsent(behind, key -> new Quads());
			this.brush.target = behind == layer ? plain : this.pulled.computeIfAbsent(behind, key -> new Quads());
		}
		this.brush.sprite = sprite;
		this.brush.color = color;
		this.brush.light = light;
		return this.brush;
	}

	public void item(ItemStackRenderState model, Pose pose, int light) {
		float wide = (float) Math.abs(pose.width) * 2;
		float high = (float) Math.abs(pose.height) * 2;
		this.items.add(new Item(model, new Matrix4f(
				(float) pose.right[0] * wide, (float) pose.right[1] * wide, (float) pose.right[2] * wide, 0,
				(float) pose.up[0] * high, (float) pose.up[1] * high, (float) pose.up[2] * high, 0,
				(float) pose.front[0] * wide, (float) pose.front[1] * wide, (float) pose.front[2] * wide, 0,
				(float) pose.at[0], (float) pose.at[1], (float) pose.at[2], 1), light));
	}

	/** 네모 한 장씩 받아 층에 넣는다 */
	private final class Brush implements Mesh {
		private Quads target;
		private TextureAtlasSprite sprite;
		private int color;
		private int light;

		@Override
		public void vertex(double x, double y, double z, double u, double v, double alpha, double shade) {
			int color = alpha == 1 && shade == 1 ? this.color : ARGB.color((int) (ARGB.alpha(this.color) * Math.min(alpha, 1)),
					(int) (ARGB.red(this.color) * shade), (int) (ARGB.green(this.color) * shade), (int) (ARGB.blue(this.color) * shade));
			this.target.add((float) x, (float) y, (float) z,
					this.sprite.getU0() + (this.sprite.getU1() - this.sprite.getU0()) * (float) u,
					this.sprite.getV0() + (this.sprite.getV1() - this.sprite.getV0()) * (float) v, color, this.light);
		}
	}

	// ── 바닐라에 내기 ──

	@Override
	public void submit(SubmitNodeCollector collector, CameraRenderState camera) {
		this.swayed = swayedEye(camera);
		if (!this.isEmpty()) {
			collector.submitQuadParticleGroup(this);
		}
		this.softQuads.forEach((soft, quads) -> {
			if (!quads.isEmpty()) {
				collector.submitCustom(SubmitRenderPhases.AFTER_TERRAIN, new SoftRenderer.Submit(quads, soft.layer(), (float) soft.distance()));
			}
		});
		PoseStack stack = new PoseStack();
		for (Item item : this.items) {
			stack.pushPose();
			stack.last().mulPose(item.place());
			item.model().submit(stack, collector, item.light(), OverlayTexture.NO_OVERLAY, 0);
			stack.popPose();
		}
	}

	/**
	 * 걸을 때의 화면 흔들림은 눈도 조금 옮긴다. 셰이더팩을 켜면 Iris 가 그것을 시점 행렬에 넣어 둔다.
	 * 카메라 자리를 보고 당기면 가까이 당긴 만큼 흔들림이 몇 배로 커져 엉뚱한 곳에 그려진다.
	 */
	private static Vector3f swayedEye(CameraRenderState camera) {
		return camera.viewRotationMatrix.invert(new Matrix4f()).getTranslation(new Vector3f());
	}

	@Override
	public Set<Layer> layers() {
		return this.quads.keySet();
	}

	@Override
	public void buildLayer(Layer layer, VertexConsumer out) {
		this.quads.get(layer).write(out);
		Quads near = this.pulled.get(layer);
		if (near != null) {
			near.writePulled(out, this.swayed, this.eye.back(), BEFORE_WORLD);
		}
	}

	@Override
	public boolean isEmpty() {
		return this.quads.values().stream().allMatch(Quads::isEmpty) && this.pulled.values().stream().allMatch(Quads::isEmpty);
	}

	@Override
	public void clear() {
		this.quads.values().forEach(Quads::clear);
		this.pulled.values().forEach(Quads::clear);
		this.softQuads.values().forEach(Quads::clear);
		this.items.clear();
	}
}
