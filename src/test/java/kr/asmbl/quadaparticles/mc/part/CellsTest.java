/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import kr.asmbl.quadaparticles.core.sim.OpenAir;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** 게임의 블록 전부로 — 묻지 않고 건너뛴 자리는 바닐라가 훑어도 아무것도 없어야 한다. */
class CellsTest {
	private static final int SIDE = 16;

	/** 한 변이 {@link #SIDE} 인 것이 끝없이 되풀이되는 곳 */
	private record Tiles(BlockState[] states) implements CollisionGetter {
		static Tiles of(BlockState state) {
			BlockState[] states = new BlockState[SIDE * SIDE * SIDE];
			Arrays.fill(states, state);
			return new Tiles(states);
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return this.states[((pos.getX() & SIDE - 1) * SIDE + (pos.getY() & SIDE - 1)) * SIDE + (pos.getZ() & SIDE - 1)];
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return getBlockState(pos).getFluidState();
		}

		@Override
		public @Nullable BlockEntity getBlockEntity(BlockPos pos) {
			return null;
		}

		@Override
		public BlockGetter getChunkForCollisions(int x, int z) {
			return this;
		}

		@Override
		public WorldBorder getWorldBorder() {
			return new WorldBorder();
		}

		@Override
		public List<VoxelShape> getEntityCollisions(@Nullable Entity source, AABB box) {
			return List.of();
		}

		@Override
		public int getHeight() {
			return SIDE;
		}

		@Override
		public int getMinY() {
			return 0;
		}
	}

	@BeforeAll
	static void wakeTheGame() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	private static boolean isEmpty(Block block) {
		return new LevelWorld.Cells(Tiles.of(block.defaultBlockState()), new BlockPos.MutableBlockPos()).isEmpty(0, 0, 0);
	}

	@Test
	void skipsOnlyWhereTheGameFindsNothing() {
		List<BlockState> all = new ArrayList<>();
		Block.BLOCK_STATE_REGISTRY.forEach(all::add);
		Random random = new Random(5);
		int skipped = 0;
		int found = 0;
		for (int round = 0; round < 60; round++) {
			BlockState[] states = new BlockState[SIDE * SIDE * SIDE];
			for (int i = 0; i < states.length; i++) {
				states[i] = random.nextInt(8) == 0 ? all.get(random.nextInt(all.size())) : Blocks.AIR.defaultBlockState();
			}
			Tiles tiles = new Tiles(states);
			OpenAir air = new OpenAir(new LevelWorld.Cells(tiles, new BlockPos.MutableBlockPos()));
			for (int i = 0; i < 4000; i++) {
				double x = random.nextDouble(-20, 20);
				double y = random.nextInt(4) == 0 ? random.nextInt(-20, 20) : random.nextDouble(-20, 20);
				double z = random.nextDouble(-20, 20);
				double half = random.nextDouble(0.01, 0.3);
				double height = random.nextDouble(0.01, 0.6);
				double[] move = {random.nextDouble(-0.4, 0.4), random.nextDouble(-0.4, 0.4), random.nextDouble(-0.4, 0.4)};
				AABB box = new AABB(x - half, y, z - half, x + half, y + height, z + half).expandTowards(move[0], move[1], move[2]);
				boolean blocked = new BlockCollisions<>(tiles, CollisionContext.positionContext(y), box, false, (pos, shape) -> shape).hasNext();
				found += blocked ? 1 : 0;
				if (air.isAlong(x, y, z, half, height, move)) {
					skipped++;
					assertFalse(blocked, () -> x + " " + y + " " + z);
				}
			}
		}
		assertTrue(skipped > 20_000 && found > 20_000, "시험이 한쪽으로 쏠렸다 " + skipped + " · " + found);
	}

	@Test
	void emptyBlocksNeverBlock() {
		List<BlockState> wrong = new ArrayList<>();
		for (BlockState state : Block.BLOCK_STATE_REGISTRY) {
			Tiles tiles = Tiles.of(state);
			if (!new LevelWorld.Cells(tiles, new BlockPos.MutableBlockPos()).isEmpty(0, 0, 0)) {
				continue;
			}
			for (double bottom : new double[] {-1, 0, 0.5, 1, 2}) {
				if (!state.getCollisionShape(tiles, BlockPos.ZERO, CollisionContext.positionContext(bottom)).isEmpty()) {
					wrong.add(state);
				}
			}
		}
		assertEquals(List.of(), wrong);
	}

	@Test
	void knowsTheUsualOnes() {
		assertTrue(isEmpty(Blocks.AIR));
		assertTrue(isEmpty(Blocks.WATER));
		assertTrue(isEmpty(Blocks.SHORT_GRASS));
		assertFalse(isEmpty(Blocks.STONE));
		assertFalse(isEmpty(Blocks.SCAFFOLDING));
		assertFalse(isEmpty(Blocks.POWDER_SNOW));
	}
}
