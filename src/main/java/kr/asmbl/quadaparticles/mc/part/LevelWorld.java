/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.ArrayList;
import java.util.List;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.core.sim.Limits;
import kr.asmbl.quadaparticles.core.sim.OpenAir;
import kr.asmbl.quadaparticles.core.sim.Passer;
import kr.asmbl.quadaparticles.core.sim.SimWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** 진짜 월드에 묻는다. 묶음에 하나뿐이고, 한 틱 동안 모두가 함께 쓰는 것을 간직한다. */
final class LevelWorld implements SimWorld {
	private static final double SOUND_REACH = 16;

	private final ClientLevel level;
	private final OpenAir openAir;
	/** 이번 틱의 엔티티 — 묻는 파티클이 없으면 모으지 않는다 */
	private @Nullable List<Passer> passers;
	private Air air = Air.CALM;
	private int children;
	private int sounds;

	LevelWorld(ClientLevel level) {
		this.level = level;
		this.openAir = new OpenAir(new Cells(level, new BlockPos.MutableBlockPos()));
	}

	void nextTick() {
		this.openAir.forget();
		this.passers = null;
		this.air = Shared.now().air();
		this.children = 0;
		this.sounds = 0;
	}

	ClientLevel level() {
		return this.level;
	}

	/** 이번 틱에 자식을 하나 더 낼 수 있으면 센다 */
	boolean takeChild() {
		return this.children++ < Limits.CHILDREN_PER_TICK;
	}

	void playSound(SoundEvent sound, double x, double y, double z, double volume, double pitch) {
		if (distance(x, y, z) < SOUND_REACH * Math.max(1, volume) && this.sounds++ < Limits.SOUNDS_PER_TICK) {
			this.level.playLocalSound(x, y, z, sound, SoundSource.BLOCKS, (float) volume, (float) pitch, false);
		}
	}

	@Override
	public void collide(double x, double y, double z, double half, double height, double[] move) {
		if (this.openAir.isAlong(x, y, z, half, height, move)) {
			return;
		}
		AABB box = new AABB(x - half, y, z - half, x + half, y + height, z + half);
		Vec3 went = Entity.collideBoundingBox(CollisionContext.positionContext(box.minY),
				new Vec3(move[0], move[1], move[2]), box, this.level, List.of());
		move[0] = went.x;
		move[1] = went.y;
		move[2] = went.z;
	}

	/** 바닐라가 블록을 훑는 기준(BlockCollisions)과 같게 본다 */
	record Cells(BlockGetter level, BlockPos.MutableBlockPos pos) implements OpenAir.Cells {
		/** 묻는 쪽에 따라 모양이 달라지는 블록(비계 · 가루눈)은 빈 것으로 치지 않는다 */
		@Override
		public boolean isEmpty(int x, int y, int z) {
			BlockState state = this.level.getBlockState(this.pos.set(x, y, z));
			return !state.getBlock().hasDynamicShape() && state.getCollisionShape(this.level, this.pos).isEmpty();
		}

		@Override
		public boolean reachesOut(int x, int y, int z) {
			return this.level.getBlockState(this.pos.set(x, y, z)).hasLargeCollisionShape();
		}
	}

	@Override
	public double waterTop(double x, double y, double z) {
		BlockPos pos = BlockPos.containing(x, y, z);
		double top = topOf(pos);
		if (!(y < top)) {
			return Double.NaN;
		}
		// 위 칸도 물이면 그 칸의 윗면까지 — 칸 사이에서 멈추지 않게
		double above = topOf(pos.above());
		return Double.isNaN(above) ? top : above;
	}

	private double topOf(BlockPos pos) {
		FluidState fluid = this.level.getFluidState(pos);
		return fluid.is(FluidTags.WATER) ? pos.getY() + fluid.getHeight(this.level, pos) : Double.NaN;
	}

	@Override
	public double[] waterFlow(double x, double y, double z) {
		BlockPos pos = BlockPos.containing(x, y, z);
		Vec3 flow = this.level.getFluidState(pos).getFlow(this.level, pos);
		return new double[] {flow.x, flow.z};
	}

	@Override
	public List<Passer> passers() {
		if (this.passers == null) {
			this.passers = new ArrayList<>();
			for (Entity entity : this.level.entitiesForRendering()) {
				// 갑옷 거치대는 연출용 자리표로 많이 쓴다 — 안 보이는 것에 부딪히면 이상하다
				if (entity instanceof LivingEntity && !(entity instanceof ArmorStand) && !entity.isSpectator()) {
					AABB box = entity.getBoundingBox();
					this.passers.add(new Passer(new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ},
							entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo));
				}
			}
		}
		return this.passers;
	}

	@Override
	public Air air() {
		return this.air;
	}

	@Override
	public double distance(double x, double y, double z) {
		return Minecraft.getInstance().gameRenderer.mainCamera().position().distanceTo(new Vec3(x, y, z));
	}

	@Override
	public double time() {
		return this.level.getGameTime();
	}

	@Override
	public double light(double x, double y, double z) {
		return this.level.getMaxLocalRawBrightness(BlockPos.containing(x, y, z));
	}
}
