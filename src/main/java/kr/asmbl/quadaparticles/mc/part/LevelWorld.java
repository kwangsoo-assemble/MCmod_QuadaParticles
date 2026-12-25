/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.List;
import kr.asmbl.quadaparticles.core.sim.SimWorld;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** 진짜 월드에 묻는다. */
record LevelWorld(ClientLevel level) implements SimWorld {
	@Override
	public void collide(double x, double y, double z, double half, double[] move) {
		AABB box = new AABB(x - half, y - half, z - half, x + half, y + half, z + half);
		Vec3 went = Entity.collideBoundingBox(CollisionContext.positionContext(box.minY),
				new Vec3(move[0], move[1], move[2]), box, this.level, List.of());
		move[0] = went.x;
		move[1] = went.y;
		move[2] = went.z;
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
