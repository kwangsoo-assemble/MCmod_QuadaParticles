/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * 움직이는 것에 매여 제자리에서 옮겨진 만큼.
 * 파티클의 수식과 셈은 제자리에 있는 줄 안다 — 월드에 묻고 내놓는 것만 옮긴다.
 */
public record Shift(double x, double y, double z) {
	public static final Shift NONE = new Shift(0, 0, 0);

	/** 옮겨진 자리에서 본 월드 */
	SimWorld in(SimWorld world) {
		return this.equals(NONE) ? world : new Seen(world);
	}

	/** 옮겨진 자리에서 내놓는 것 */
	Out from(Out out) {
		return this.equals(NONE) ? out : new Given(out);
	}

	private final class Seen implements SimWorld {
		private final SimWorld world;

		Seen(SimWorld world) {
			this.world = world;
		}

		@Override
		public void collide(double px, double py, double pz, double half, double height, double[] move) {
			this.world.collide(px + x(), py + y(), pz + z(), half, height, move);
		}

		@Override
		public double waterTop(double px, double py, double pz) {
			return this.world.waterTop(px + x(), py + y(), pz + z()) - y();
		}

		@Override
		public double[] waterFlow(double px, double py, double pz) {
			return this.world.waterFlow(px + x(), py + y(), pz + z());
		}

		@Override
		public List<Passer> passers() {
			return this.world.passers().stream().map(passer -> {
				double[] box = passer.box();
				return new Passer(new double[] {box[0] - x(), box[1] - y(), box[2] - z(), box[3] - x(), box[4] - y(), box[5] - z()},
						passer.xd(), passer.yd(), passer.zd());
			}).toList();
		}

		@Override
		public Air air() {
			Air air = this.world.air();
			return air.pulls().isEmpty() ? air : new Air(air.xd(), air.yd(), air.zd(), air.pulls().stream()
					.map(pull -> new Air.Pull(pull.x() - x(), pull.y() - y(), pull.z() - z(), pull.power(), pull.radius())).toList());
		}

		@Override
		public double distance(double px, double py, double pz) {
			return this.world.distance(px + x(), py + y(), pz + z());
		}

		@Override
		public double time() {
			return this.world.time();
		}

		@Override
		public double light(double px, double py, double pz) {
			return this.world.light(px + x(), py + y(), pz + z());
		}
	}

	private final class Given implements Out {
		private final Out out;

		Given(Out out) {
			this.out = out;
		}

		@Override
		public boolean emit(Child child) {
			return this.out.emit(new Child(child.particle(), child.x() + x(), child.y() + y(), child.z() + z(),
					child.xd(), child.yd(), child.zd(), child.seed(), child.vars(), child.color()));
		}

		@Override
		public void sound(String id, double px, double py, double pz, double volume, double pitch) {
			this.out.sound(id, px + x(), py + y(), pz + z(), volume, pitch);
		}

		@Override
		public void happen(String what, @Nullable String name) {
			this.out.happen(what, name);
		}
	}
}
