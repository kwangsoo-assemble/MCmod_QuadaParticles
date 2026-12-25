/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import kr.asmbl.quadaparticles.core.shape.Eye;
import kr.asmbl.quadaparticles.core.shape.Shaper;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.junit.jupiter.api.Test;

/** 눈은 (0, 5, 10) 에서 북쪽을 본다 — 꼭짓점은 월드 자리로 되돌려 견준다. */
class ShaperTest {
	private static final Eye EYE = new Eye(new double[] {0, 5, 10}, new double[] {1, 0, 0}, new double[] {0, 1, 0}, new double[] {0, 0, 1});
	private final TestWorld world = new TestWorld();

	/** @return 꼭짓점마다 {x, y, z, u, v, alpha, shade} */
	private static List<double[]> draw(SimParticle p, double part) {
		List<double[]> out = new ArrayList<>();
		Shaper shaper = new Shaper();
		double[] at = {p.between(Var.X, part), p.between(Var.Y, part), p.between(Var.Z, part)};
		shaper.pose(p, part, 1, EYE, at[0], at[1] - 5, at[2] - 10);
		shaper.draw(p, part, EYE, (x, y, z, u, v, alpha, shade) -> out.add(new double[] {x, y + 5, z + 10, u, v, alpha, shade}));
		return out;
	}

	private static void near(double[] want, double[] got) {
		assertArrayEquals(want, got, 1.0E-9);
	}

	private static double[] place(double[] vertex) {
		return new double[] {vertex[0], vertex[1], vertex[2]};
	}

	/** 앞면이 향하는 쪽 — 꼭짓점이 도는 쪽으로 정해진다 */
	private static double[] normal(List<double[]> quads, int quad) {
		double[] a = quads.get(quad * 4);
		double[] b = quads.get(quad * 4 + 1);
		double[] c = quads.get(quad * 4 + 2);
		double[] p = {b[0] - a[0], b[1] - a[1], b[2] - a[2]};
		double[] q = {c[0] - b[0], c[1] - b[1], c[2] - b[2]};
		double[] n = {p[1] * q[2] - p[2] * q[1], p[2] * q[0] - p[0] * q[2], p[0] * q[1] - p[1] * q[0]};
		double length = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
		return new double[] {n[0] / length, n[1] / length, n[2] / length};
	}

	@Test
	void drawsLikeVanillaWhenNothingIsWritten() {
		List<double[]> quad = draw(this.world.born("\"tick\":{\"size\":0.5}"), 1);
		assertEquals(4, quad.size());
		near(new double[] {0.5, 4.5, 0, 1, 1, 1, 1}, quad.get(0));
		near(new double[] {0.5, 5.5, 0, 1, 0, 1, 1}, quad.get(1));
		near(new double[] {-0.5, 5.5, 0, 0, 0, 1, 1}, quad.get(2));
		near(new double[] {-0.5, 4.5, 0, 0, 1, 1, 1}, quad.get(3));
		near(new double[] {0, 0, 1}, normal(quad, 0));
	}

	@Test
	void stretchesMovesAndFlipsThePicture() {
		List<double[]> quad = draw(this.world.born("\"tick\":{\"size\":0.5},\"look\":{\"width\":-2,\"height\":3,\"pivot\":[0,-1]}"), 1);
		near(new double[] {1, 5, 0, 0, 1, 1, 1}, quad.get(0));
		near(new double[] {-1, 8, 0, 1, 0, 1, 1}, quad.get(2));
		near(new double[] {0, 0, 1}, normal(quad, 0));
	}

	@Test
	void anglesMeanWhatMinecraftMeans() {
		near(new double[] {0, 0, 1}, normal(draw(this.world.born("\"look\":{\"facing\":\"fixed\"}"), 1), 0));
		near(new double[] {0, 1, 0}, normal(draw(this.world.born("\"tick\":{\"pitch\":\"rad(-90)\"},\"look\":{\"facing\":\"fixed\"}"), 1), 0));
		near(new double[] {-1, 0, 0}, normal(draw(this.world.born("\"tick\":{\"yaw\":\"rad(90)\"},\"look\":{\"facing\":\"fixed\"}"), 1), 0));
	}

	@Test
	void uprightAndEyeFacing() {
		Eye above = new Eye(new double[] {0, 10, 10}, new double[] {1, 0, 0}, new double[] {0, 0.8, -0.6}, new double[] {0, 0.6, 0.8});
		SimParticle p = this.world.born("\"look\":{\"facing\":\"camera_y\"}", 0, 0, 0, 0);
		Shaper shaper = new Shaper();
		near(new double[] {0, 0, 1}, shaper.pose(p, 1, 1, above, 0, -10, -10).front);
		p = this.world.born("\"look\":{\"facing\":\"camera_point\"}", 0, 0, 0, 0);
		near(new double[] {0, Math.sqrt(0.5), Math.sqrt(0.5)}, shaper.pose(p, 1, 1, above, 0, -10, -10).front);
	}

	@Test
	void pointsWhereItFlies() {
		SimParticle p = this.world.born("\"birth\":{\"friction\":1},\"look\":{\"facing\":\"velocity\",\"stretch\":2}", 0, 5, 0.5, 0);
		this.world.ticks(p, 2);
		List<double[]> quad = draw(p, 1);
		// 머리가 오른쪽 · 반 길이는 크기 0.1 에 한 틱 거리 0.5 의 두 배의 절반
		near(new double[] {1.6, 4.9, 0}, place(quad.get(1)));
		near(new double[] {0.4, 5.1, 0}, place(quad.get(3)));
		near(new double[] {0, 0, 1}, normal(quad, 0));
	}

	@Test
	void survivesFlyingStraightAtTheEye() {
		SimParticle p = TestWorld.particle("\"look\":{\"facing\":\"velocity\"}", 0, 5, 0, 0);
		p.set(Var.ZD, 1);
		p.birth(1, this.world, true);
		for (double[] vertex : draw(p, 1)) {
			assertTrue(Double.isFinite(vertex[0] + vertex[1] + vertex[2]));
		}
		near(new double[] {0, -1, 0}, normal(draw(p, 1), 0));
	}

	@Test
	void liesOnTheSurfaceItTouched() {
		String quada = "\"birth\":{\"gravity\":1},\"body\":{\"width\":0.4,\"height\":0.4},\"touch\":{\"block\":\"stick\"},\"look\":{\"facing\":\"surface\"}";
		SimParticle p = this.world.born(quada, 0, 1, 0, 0);
		this.world.ticks(p, 30);
		List<double[]> floor = draw(p, 1);
		near(new double[] {0, 1, 0}, normal(floor, 0));
		assertEquals(0.02, floor.getFirst()[1], 1.0E-6);

		this.world.boxes.add(new double[] {2, 0, -5, 3, 5, 5});
		p = this.world.born(quada, 0, 4, 0.5, 0);
		this.world.ticks(p, 10);
		List<double[]> wall = draw(p, 1);
		near(new double[] {-1, 0, 0}, normal(wall, 0));
		assertEquals(1.98, wall.getFirst()[0], 1.0E-6);
	}

	@Test
	void countsSheets() {
		assertEquals(8, draw(this.world.born("\"look\":{\"double_sided\":true}"), 1).size());
		List<double[]> cross = draw(this.world.born("\"look\":{\"facing\":\"fixed\",\"planes\":2}"), 1);
		assertEquals(8, cross.size());
		near(new double[] {-1, 0, 0}, normal(cross, 1));
	}

	@Test
	void boxFacesOutward() {
		List<double[]> box = draw(this.world.born("\"tick\":{\"size\":0.5},\"look\":{\"shape\":\"box\",\"facing\":\"fixed\"}"), 1);
		assertEquals(24, box.size());
		double[][] want = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
		for (int i = 0; i < 6; i++) {
			near(want[i], normal(box, i));
			double[] middle = box.get(i * 4);
			double out = middle[0] * want[i][0] + (middle[1] - 5) * want[i][1] + middle[2] * want[i][2];
			assertEquals(0.5, out, 1.0E-9);
			assertEquals(new double[] {0.8, 0.8, 0.6, 0.6, 1, 0.5}[i], middle[6], 1.0E-9);
		}
		for (double[] vertex : draw(this.world.born("\"look\":{\"shape\":\"box\",\"light\":15}"), 1)) {
			assertEquals(1, vertex[6]);
		}
	}

	@Test
	void ribbonFollowsThePath() {
		SimParticle p = this.world.born("\"birth\":{\"friction\":1,\"size\":0.2},\"look\":{\"shape\":\"ribbon\",\"tail\":4,\"tail_alpha\":0.5}", 0, 5, 1, 0);
		assertEquals(0, draw(p, 0).size());
		this.world.ticks(p, 2);
		// 태어난 자리까지만 — 끝은 늘 가늘다
		List<double[]> young = draw(p, 1);
		assertEquals(8, young.size());
		near(new double[] {0, 5, 0, 1, 1, 0.5, 1}, young.get(4));

		this.world.ticks(p, 8);
		List<double[]> ribbon = draw(p, 0.5);
		assertEquals(20, ribbon.size());
		near(new double[] {9.5, 5.2, 0, 0, 0, 1}, new double[] {ribbon.get(2)[0], Math.max(ribbon.get(1)[1], ribbon.get(2)[1]), 0, ribbon.get(2)[3], ribbon.get(2)[4], ribbon.get(2)[5]});
		// 끝은 네 틱 전 자리 — 틱 사이에서는 그만큼 미끄러진다
		near(new double[] {5.5, 5, 0}, place(ribbon.get(16)));
		for (int i = 0; i < 4; i++) {
			// 끝 마디는 폭이 0 으로 모여 빼고 본다
			near(new double[] {0, 0, 1}, normal(ribbon, i));
		}
	}

	@Test
	void reachCoversEveryCorner() {
		for (String look : List.of("\"width\":4", "\"height\":3,\"pivot\":[1,-1]", "\"stretch\":5,\"facing\":\"velocity\"", "\"shape\":\"box\",\"width\":2",
				"\"shape\":\"ribbon\",\"tail\":20,\"width\":3")) {
			SimParticle p = this.world.born("\"birth\":{\"friction\":0.95},\"tick\":{\"size\":0.3,\"roll\":0.7,\"yaw\":0.4},\"look\":{" + look + "}", 0, 5, 0.8, 0.3);
			this.world.ticks(p, 12);
			double reach = Shaper.reach(p, 1);
			for (double[] vertex : draw(p, 1)) {
				double far = Math.sqrt(Math.pow(vertex[0] - p.get(Var.X), 2) + Math.pow(vertex[1] - p.get(Var.Y), 2) + Math.pow(vertex[2] - p.get(Var.Z), 2));
				assertTrue(far <= reach + 1.0E-9, look + " " + far + " > " + reach);
			}
		}
	}

	@Test
	void phasesFallBackToTheDefaultShape() {
		SimParticle p = this.world.born("\"phases\":{\"wide\":{\"look\":{\"width\":3},\"rules\":[{\"when\":\"age == 2\",\"do\":[{\"phase\":\"plain\"}]}]},\"plain\":{}},\"start\":\"wide\"");
		assertEquals(0.3, draw(p, 1).getFirst()[0], 1.0E-9);
		this.world.ticks(p, 4);
		assertEquals(0.1, draw(p, 1).getFirst()[0], 1.0E-9);
	}
}
