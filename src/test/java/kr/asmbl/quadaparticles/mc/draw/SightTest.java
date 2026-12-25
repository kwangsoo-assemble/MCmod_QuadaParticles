/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class SightTest {
	private static final class Dot implements Sight.Seen {
		private @Nullable AABB box;
		private boolean wanders;
		private Sight.Bunch bunch;
		private int asked;

		Dot(@Nullable AABB box) {
			this.box = box;
		}

		void change(@Nullable AABB box) {
			this.box = box;
			this.bunch.doubt();
		}

		@Override
		public @Nullable AABB box() {
			this.asked++;
			return this.box;
		}

		@Override
		public boolean wanders() {
			return this.wanders;
		}

		@Override
		public void join(Sight.Bunch bunch) {
			this.bunch = bunch;
		}
	}

	private final Random random = new Random(11);

	private AABB somewhere(double spread) {
		double x = 100 + this.random.nextGaussian() * spread;
		double y = 64 + this.random.nextGaussian() * spread;
		double z = -300 + this.random.nextGaussian() * spread;
		return new AABB(x, y, z, x, y, z).inflate(this.random.nextDouble(0.01, 0.6));
	}

	private Frustum looking() {
		Matrix4f view = new Matrix4f().rotateXYZ(this.random.nextFloat() * 3 - 1.5F, this.random.nextFloat() * 6.3F, 0);
		Frustum frustum = new Frustum(view, new Matrix4f().perspective(1.2F, 1.78F, 0.05F, 300));
		frustum.prepare(100 + this.random.nextGaussian() * 8, 64 + this.random.nextGaussian() * 3, -300 + this.random.nextGaussian() * 8);
		return frustum;
	}

	/** 하나하나 물은 답 */
	private static List<Dot> plain(List<Dot> all, Frustum frustum) {
		return all.stream().filter(dot -> dot.box != null && frustum.isVisible(dot.box)).toList();
	}

	private static List<Dot> seen(Sight<Dot> sight, Frustum frustum) {
		List<Dot> drawn = new ArrayList<>();
		sight.see(frustum, drawn::add);
		return drawn;
	}

	@Test
	void picksTheSameOnesInTheSameOrder() {
		int drawn = 0;
		int all = 0;
		for (int round = 0; round < 300; round++) {
			double spread = this.random.nextDouble(0.5, 12);
			Sight<Dot> sight = new Sight<>();
			List<Dot> dots = new ArrayList<>();
			for (int i = 0; i < 500; i++) {
				Dot dot = new Dot(this.random.nextInt(20) == 0 ? null : somewhere(spread));
				dot.wanders = this.random.nextInt(200) == 0;
				dots.add(dot);
			}
			sight.gather(dots);
			for (int i = 0; i < 3; i++) {
				dots.get(this.random.nextInt(dots.size())).change(this.random.nextBoolean() ? null : somewhere(spread));
			}
			for (int i = 0; i < 10; i++) {
				Dot late = new Dot(somewhere(spread));
				dots.add(late);
				sight.add(late);
			}
			for (int look = 0; look < 20; look++) {
				Frustum frustum = looking();
				List<Dot> expected = plain(dots, frustum);
				assertEquals(expected, seen(sight, frustum));
				drawn += expected.size();
				all += dots.size();
			}
		}
		assertTrue(drawn > all / 10 && drawn < all * 9 / 10, "한쪽으로만 쏠린 시험 " + drawn + " / " + all);
	}

	@Test
	void asksEachOnlyOnceATick() {
		List<Dot> dots = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			dots.add(new Dot(somewhere(2)));
		}
		Sight<Dot> sight = new Sight<>();
		sight.gather(dots);
		for (int i = 0; i < 10; i++) {
			seen(sight, looking());
		}
		assertTrue(dots.stream().allMatch(dot -> dot.asked == 1));
	}

	@Test
	void oneThatFlewAwayDoesNotHideTheOthers() {
		for (double far : new double[] {1.0E12, Double.POSITIVE_INFINITY, Double.NaN}) {
			List<Dot> dots = new ArrayList<>(List.of(new Dot(new AABB(far, 0, 0, far, 1, 1))));
			for (int i = 0; i < 20; i++) {
				dots.add(new Dot(somewhere(3)));
			}
			Sight<Dot> sight = new Sight<>();
			sight.gather(dots);
			for (int i = 0; i < 50; i++) {
				Frustum frustum = looking();
				assertEquals(plain(dots, frustum), seen(sight, frustum));
			}
		}
	}

	@Test
	void forgetsThoseThatAreGone() {
		Sight<Dot> sight = new Sight<>();
		sight.gather(List.of(new Dot(somewhere(1))));
		sight.add(new Dot(somewhere(1)));
		sight.gather(List.of());
		for (int i = 0; i < 50; i++) {
			assertEquals(List.of(), seen(sight, looking()));
		}
	}
}
