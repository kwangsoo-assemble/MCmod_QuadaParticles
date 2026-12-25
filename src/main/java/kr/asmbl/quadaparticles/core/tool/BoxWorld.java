/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.tool;

import java.util.List;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.core.sim.Boxes;
import kr.asmbl.quadaparticles.core.sim.Passer;
import kr.asmbl.quadaparticles.core.sim.SimWorld;
import org.jspecify.annotations.Nullable;

/**
 * 게임 없이 돌릴 때의 월드 — 상자 몇 개와 물 한 판이다.
 *
 * @param boxes 상자마다 {x0, y0, z0, x1, y1, z1}
 * @param eye   카메라 자리
 */
record BoxWorld(List<double[]> boxes, double[] eye, double light, @Nullable Water water, List<Passer> passers, Air air, double time) implements SimWorld {
	/** @param flow 흐르는 쪽 {x, z} */
	record Water(double top, double[] flow) {
	}

	@Override
	public void collide(double x, double y, double z, double half, double height, double[] move) {
		Boxes.collide(this.boxes, box -> box, x, y, z, half, height, move);
	}

	@Override
	public double waterTop(double x, double y, double z) {
		return this.water != null && y < this.water.top() ? this.water.top() : Double.NaN;
	}

	@Override
	public double[] waterFlow(double x, double y, double z) {
		return this.water == null ? new double[2] : this.water.flow();
	}

	@Override
	public double distance(double x, double y, double z) {
		return Math.sqrt((x - this.eye[0]) * (x - this.eye[0]) + (y - this.eye[1]) * (y - this.eye[1]) + (z - this.eye[2]) * (z - this.eye[2]));
	}

	@Override
	public double light(double x, double y, double z) {
		return this.light;
	}
}
