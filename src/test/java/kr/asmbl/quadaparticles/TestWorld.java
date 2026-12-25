/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.core.sim.Boxes;
import kr.asmbl.quadaparticles.core.sim.Child;
import kr.asmbl.quadaparticles.core.sim.Out;
import kr.asmbl.quadaparticles.core.sim.Passer;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.sim.SimWorld;
import kr.asmbl.quadaparticles.core.spec.SpecBook;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.jspecify.annotations.Nullable;

/** 시험용 월드 — 윗면이 y = 0 인 땅에서 시작한다. 카메라는 원점이다. */
final class TestWorld implements SimWorld, Out {
	final List<double[]> boxes = new ArrayList<>(List.of(new double[] {-100, -1, -100, 100, 0, 100}));
	final List<Passer> passers = new ArrayList<>();
	Air air = Air.CALM;
	double waterTop = Double.NaN;
	double[] flow = {0, 0};
	/** 블록에 물은 횟수 */
	int asked;

	final List<Child> children = new ArrayList<>();
	final List<String> sounds = new ArrayList<>();
	/** 일어난 일 — «일 이름» */
	final List<String> happened = new ArrayList<>();
	int room = Integer.MAX_VALUE;

	/** @param quada quada 칸 안에 적을 것 */
	static SimParticle particle(String quada, double x, double y, double xd, double yd) {
		SpecBook book = SpecBook.read(Map.of("test:a", "{\"textures\":[\"a\",\"b\",\"c\"],\"quada\":{\"format\":1,\"birth\":{\"lifetime\":400}," + quada + "}}"));
		assertEquals(Map.of(), book.problems());
		return new SimParticle(book.specs().get("test:a").program(), x, y, 0, xd, yd, 0);
	}

	SimParticle born(String quada, double x, double y, double xd, double yd) {
		SimParticle p = particle(quada, x, y, xd, yd);
		p.birth(1, this, true);
		return p;
	}

	SimParticle born(String quada) {
		return born(quada, 0, 5, 0, 0);
	}

	void ticks(SimParticle p, int count) {
		for (int i = 0; i < count && !p.isDead(); i++) {
			p.tick(this, this, true);
		}
	}

	@Override
	public void collide(double x, double y, double z, double half, double height, double[] move) {
		this.asked++;
		Boxes.collide(this.boxes, box -> box, x, y, z, half, height, move);
	}

	@Override
	public double waterTop(double x, double y, double z) {
		return y < this.waterTop ? this.waterTop : Double.NaN;
	}

	@Override
	public double[] waterFlow(double x, double y, double z) {
		return this.flow;
	}

	@Override
	public List<Passer> passers() {
		return this.passers;
	}

	@Override
	public Air air() {
		return this.air;
	}

	@Override
	public double distance(double x, double y, double z) {
		return Math.sqrt(x * x + y * y + z * z);
	}

	@Override
	public double time() {
		return 100;
	}

	@Override
	public double light(double x, double y, double z) {
		return 9;
	}

	@Override
	public boolean emit(Child child) {
		if (this.children.size() >= this.room) {
			return false;
		}
		this.children.add(child);
		return true;
	}

	@Override
	public void sound(String id, double x, double y, double z, double volume, double pitch) {
		this.sounds.add(id + " " + volume + " " + pitch);
	}

	@Override
	public void happen(String what, @Nullable String name) {
		this.happened.add(name == null ? what : what + " " + name);
	}

	static double speed(Child child) {
		return Math.sqrt(child.xd() * child.xd() + child.yd() * child.yd() + child.zd() * child.zd());
	}

	static double[] at(SimParticle p) {
		return new double[] {p.get(Var.X), p.get(Var.Y), p.get(Var.Z)};
	}
}
