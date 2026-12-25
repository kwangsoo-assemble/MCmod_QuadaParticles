/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.auto;

import java.util.Map;
import java.util.function.IntPredicate;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.sim.Limits;
import kr.asmbl.quadaparticles.core.sim.Spot;
import kr.asmbl.quadaparticles.core.spec.AutoRule;
import kr.asmbl.quadaparticles.mc.auto.Sources.Source;
import kr.asmbl.quadaparticles.mc.part.QuadaGroup;
import kr.asmbl.quadaparticles.mc.part.Upkeep;
import kr.asmbl.quadaparticles.mc.stats.Census;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * 부르지 않아도 블록 · 아이템 · 엔티티 · 공기에서 파티클을 낸다.
 * 바닐라의 블록 뽑기에 얹지 않고 따로 뽑는다 — AsyncParticles 가 그것을 다른 스레드에서 돌린다.
 */
public final class AutoSpawner {
	/** 바닐라와 같다 — 가까운 곳과 먼 곳에서 이만큼씩 뽑아, 가까울수록 자주 나온다 */
	private static final int DRAWS = 667;
	private static final int NEAR = 16;
	private static final int FAR = 32;
	/** 엔티티는 이 안의 것을 틱마다 모두 본다 */
	private static final double SIGHT = 48;

	/** {@link Spot} 의 면 번호 차례 */
	private static final Direction[] FACES = {Direction.WEST, Direction.EAST, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH};
	private static final IntPredicate ALL_OPEN = face -> true;

	private static final double SHOWN_ITEM = 0.5;
	private static final double HELD_ITEM = 0.3;

	private final Rng rng = new Rng(System.nanoTime());
	private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
	private Map<String, AutoRule> rules = Map.of();
	private @Nullable Sources sources;
	/** 이번 틱에 더 낼 수 있는 수 */
	private int left;
	/** 게임의 «파티클» 설정을 줄였으면 1 보다 작다 */
	private double much;

	void use(Map<String, AutoRule> rules) {
		this.rules = rules;
		forget();
	}

	/** 이름을 다시 잇는다 — 태그가 바뀌었을 때도 부른다 */
	public void forget() {
		this.sources = null;
	}

	/** 클라 틱 앞에 */
	public void tick(Minecraft client) {
		if (client.level == null) {
			forget();
			return;
		}
		this.much = switch (client.options.particles().get()) {
			case ALL -> 1;
			case DECREASED -> 2 / 3.0;
			case MINIMAL -> 0;
		};
		if (this.rules.isEmpty() || this.much == 0 || !Upkeep.runs(client) || !Limits.hasRoomForAuto(QuadaGroup.alive())) {
			return;
		}
		this.left = Limits.AUTO_PER_TICK;
		Census.time("저절로 나오기", () -> {
			try {
				spawn(client, client.level);
			} catch (RuntimeException e) {
				// 늘 도는 일이라 한 번 어긋나면 틱마다 어긋난다 — 게임을 끄지 않고 이것만 쉰다
				QuadaParticles.LOGGER.error("저절로 나오기가 어긋나 멈췄다 - 팩을 다시 읽으면 다시 한다", e);
				this.rules = Map.of();
			}
		});
	}

	private void spawn(Minecraft client, ClientLevel level) {
		Sources sources = this.sources;
		if (sources == null || sources.level() != level) {
			sources = new Sources(level, this.rules);
			this.sources = sources;
		}
		Camera camera = client.gameRenderer.mainCamera();
		if (sources.hasBodies()) {
			for (Entity entity : level.entitiesForRendering()) {
				if (!entity.isSpectator() && entity.position().closerThan(camera.position(), SIGHT)) {
					fromEntity(sources, entity);
					fromItem(sources, entity, camera);
				}
			}
		}
		if (sources.hasPlaces()) {
			BlockPos eye = BlockPos.containing(camera.position());
			for (int i = 0; i < DRAWS && this.left > 0; i++) {
				fromPlace(sources, level, eye, NEAR);
				fromPlace(sources, level, eye, FAR);
			}
		}
	}

	private boolean wins(AutoRule rule) {
		return this.rng.next() < rule.chance() * this.much;
	}

	private void emit(Source<?> source, AABB box, IntPredicate open) {
		Vec3 middle = box.getCenter();
		if (!source.rule().covers(middle.x, middle.y, middle.z)) {
			return;
		}
		double[] corners = {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ};
		for (int i = 0; i < source.rule().count(); i++) {
			double[] spot = Spot.pick(corners, source.rule().at(), open, this.rng);
			if (spot != null) {
				emit(source, spot[0], spot[1], spot[2]);
			}
		}
	}

	private void emit(Source<?> source, double x, double y, double z) {
		if (this.left-- > 0) {
			Minecraft.getInstance().particleEngine.createParticle(source.particle(), x, y, z, 0, 0, 0);
		}
	}

	// ── 블록 · 공기 ──

	private void fromPlace(Sources sources, ClientLevel level, BlockPos eye, int reach) {
		BlockPos at = this.pos.set(eye.getX() + aside(reach), eye.getY() + aside(reach), eye.getZ() + aside(reach));
		BlockState state = level.getBlockState(at);
		for (Source<BlockInWorld> source : sources.of(state, at)) {
			if (wins(source.rule())) {
				VoxelShape shape = state.getShape(level, at);
				// 물이나 용암은 모양이 없다 — 칸을 통째로 본다
				AABB box = shape.isEmpty() ? new AABB(at) : shape.bounds().move(at);
				emit(source, box, face -> isOpen(level, state, at, box, face));
			}
		}
		if (sources.airs.isEmpty() || state.isCollisionShapeFullBlock(level, at)) {
			return;
		}
		for (var source : sources.airs) {
			if (wins(source.rule()) && source.rule().covers(at.getX(), at.getY(), at.getZ()) && source.fits().test(level.getBiome(at))) {
				for (int i = 0; i < source.rule().count(); i++) {
					emit(source, at.getX() + this.rng.next(), at.getY() + this.rng.next(), at.getZ() + this.rng.next());
				}
			}
		}
	}

	/** 바닐라처럼 가운데가 잦다 */
	private int aside(int reach) {
		return (int) (this.rng.next() * reach) - (int) (this.rng.next() * reach);
	}

	/** 그 면이 보이나 — 칸의 끝에 닿은 면만 옆 블록에 가려진다 */
	private static boolean isOpen(ClientLevel level, BlockState state, BlockPos at, AABB box, int face) {
		Direction toward = FACES[face];
		Direction.Axis axis = toward.getAxis();
		boolean flush = Spot.isUpper(face) ? box.max(axis) >= at.get(axis) + 1 : box.min(axis) <= at.get(axis);
		return !flush || Block.shouldRenderFace(state, level.getBlockState(at.relative(toward)), toward);
	}

	// ── 엔티티 · 아이템 ──

	private void fromEntity(Sources sources, Entity entity) {
		if (entity.isInvisible()) {
			return;
		}
		for (var source : sources.entities) {
			if (source.fits().test(entity.typeHolder()) && wins(source.rule())) {
				emit(source, entity.getBoundingBox(), ALL_OPEN);
			}
		}
	}

	/** 그 아이템이 보이는 곳 모두 — 손 · 떨어진 것 · 액자 · 아이템 디스플레이 */
	private void fromItem(Sources sources, Entity entity, Camera camera) {
		if (sources.items.isEmpty()) {
			return;
		}
		switch (entity) {
			case LivingEntity holder -> {
				for (HumanoidArm arm : HumanoidArm.values()) {
					ItemStack held = holder.getItemHeldByArm(arm);
					if (!held.isEmpty()) {
						fromItem(sources, held, hand(holder, arm, camera), HELD_ITEM);
					}
				}
			}
			case ItemEntity dropped -> fromItem(sources, dropped.getItem(), dropped.getBoundingBox().getCenter().add(0, 0.15, 0), SHOWN_ITEM);
			case ItemFrame frame -> fromItem(sources, frame.getItem(), frame.getBoundingBox().getCenter(), SHOWN_ITEM);
			case Display.ItemDisplay display when display.itemRenderState() != null ->
					fromItem(sources, display.itemRenderState().itemStack(), display.position(), SHOWN_ITEM);
			default -> {
			}
		}
	}

	private void fromItem(Sources sources, ItemStack stack, Vec3 at, double size) {
		for (Source<ItemStack> source : sources.items) {
			if (source.fits().test(stack) && wins(source.rule())) {
				emit(source, AABB.ofSize(at, size, size, size), ALL_OPEN);
			}
		}
	}

	/** 손에 든 것이 있을 만한 자리 — 팔의 진짜 각도는 그릴 때만 안다 */
	private static Vec3 hand(LivingEntity holder, HumanoidArm arm, Camera camera) {
		int right = arm == HumanoidArm.RIGHT ? 1 : -1;
		if (holder == camera.entity() && !camera.isDetached()) {
			Vector3f away = new Vector3f(camera.forwardVector())
					.add(new Vector3f(camera.leftVector()).mul(-0.9F * right))
					.add(new Vector3f(camera.upVector()).mul(-0.3F));
			return camera.position().add(away.x, away.y, away.z);
		}
		double turn = Math.toRadians(holder.yBodyRot);
		double aside = holder.getBbWidth() * 0.6 * right;
		double ahead = holder.getBbWidth() * 0.7;
		return holder.position().add(
				-Math.cos(turn) * aside - Math.sin(turn) * ahead,
				holder.getBbHeight() * 0.42,
				-Math.sin(turn) * aside + Math.cos(turn) * ahead);
	}
}
