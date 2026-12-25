/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.Arrays;
import kr.asmbl.quadaparticles.core.expr.Rng;
import kr.asmbl.quadaparticles.core.spec.Var;

/**
 * 서로 미는 파티클들. 틱마다 모두의 자리를 먼저 떠 놓고 셈한다 — 누가 먼저 움직이든 같은 모습이다.
 *
 * <p>둘의 거리가 두 «밀기 거리» 의 평균보다 가까우면 저마다 반씩 비켜난다.
 * 비켜나는 것은 자리만이고 속도로 남지 않는다 — 남기면 다 떨어진 뒤에도 날아간다.
 */
public final class Crowd {
	/** 이보다 많으면 나중 것은 안 낀다 — 한 틱을 다 써 버리지 않게 */
	public static final int ROOM = 2000;
	/** 칸 하나에서 이만큼만 견준다 — 한 점에 뭉쳐도 값이 정해져 있게 */
	private static final int PER_CELL = 16;
	private static final int BUCKETS = 4096;
	/** 한 틱에 겹친 것의 이만큼을 푼다 */
	private static final double EASE = 0.5;
	/** 이만큼 겹친 것은 닿은 것으로 친다 — 쌓인 것이 떨지 않게 */
	private static final double SLOP = 0.05;
	private static final double SAME = 1.0E-6;

	private final SimParticle[] members = new SimParticle[ROOM];
	private final double[][] at = new double[ROOM][3];
	private final double[][] speed = new double[ROOM][3];
	private final double[] apart = new double[ROOM];
	private final int[][] cell = new int[ROOM][3];
	/** 같은 통에 든 다음 것 · 없으면 -1 */
	private final int[] next = new int[ROOM];
	private final int[] first = new int[BUCKETS];
	private int count;
	private double widest;

	/** 밀기 거리가 있는 것만 낀다 */
	public void join(SimParticle each) {
		if (each.apart() > 0 && this.count < ROOM && each.whereabouts(this.at[this.count], this.speed[this.count])) {
			this.members[this.count] = each;
			this.apart[this.count] = each.apart();
			this.widest = Math.max(this.widest, each.apart());
			this.count++;
		}
	}

	/** 모두가 틱을 돌기 앞에 한 번 — 낀 것들에게 얼마나 밀렸는지 일러 주고 비운다 */
	public void meet() {
		if (this.count > 1) {
			sort();
			for (int i = 0; i < this.count; i++) {
				press(i);
			}
		}
		Arrays.fill(this.members, 0, this.count, null);
		this.count = 0;
		this.widest = 0;
	}

	/** 가장 긴 밀기 거리를 한 칸으로 — 그러면 닿을 만한 것은 모두 옆 칸 안에 있다 */
	private void sort() {
		Arrays.fill(this.first, -1);
		for (int i = 0; i < this.count; i++) {
			int[] cell = this.cell[i];
			for (int axis = 0; axis < 3; axis++) {
				cell[axis] = (int) Math.floor(this.at[i][axis] / this.widest);
			}
			int bucket = bucket(cell[0], cell[1], cell[2]);
			this.next[i] = this.first[bucket];
			this.first[bucket] = i;
		}
	}

	private static int bucket(int x, int y, int z) {
		return (x * 73856093 ^ y * 19349663 ^ z * 83492791) & BUCKETS - 1;
	}

	private void press(int me) {
		double[] push = new double[3];
		double[] brake = new double[3];
		int touching = 0;
		int[] mine = this.cell[me];
		for (int side = 0; side < 27; side++) {
			int x = mine[0] + side % 3 - 1;
			int y = mine[1] + side / 3 % 3 - 1;
			int z = mine[2] + side / 9 - 1;
			int seen = 0;
			for (int other = this.first[bucket(x, y, z)]; other >= 0 && seen < PER_CELL; other = this.next[other]) {
				int[] theirs = this.cell[other];
				// 먼 칸이 같은 통에 들어 있을 수 있다
				if (theirs[0] == x && theirs[1] == y && theirs[2] == z) {
					seen++;
					if (other != me && touch(me, other, push, brake)) {
						touching++;
					}
				}
			}
		}
		if (touching > 0) {
			double ease = EASE / Math.sqrt(touching);
			for (int axis = 0; axis < 3; axis++) {
				push[axis] *= ease;
				brake[axis] /= touching;
			}
			this.members[me].press(push, brake);
		}
	}

	/** @return 닿아 있나 — 그러면 비켜날 만큼과, 다가가던 빠르기를 줄일 만큼을 더한다 */
	private boolean touch(int me, int other, double[] push, double[] brake) {
		double[] a = this.at[me];
		double[] b = this.at[other];
		double wanted = (this.apart[me] + this.apart[other]) / 2 * (1 - SLOP);
		double dx = a[0] - b[0];
		double dy = a[1] - b[1];
		double dz = a[2] - b[2];
		double far = dx * dx + dy * dy + dz * dz;
		if (far >= wanted * wanted) {
			return false;
		}
		double[] away = {dx, dy, dz};
		double length = Math.sqrt(far);
		if (length < SAME) {
			away = scattered(me, other);
			length = Math.sqrt(away[0] * away[0] + away[1] * away[1] + away[2] * away[2]);
			far = 0;
		}
		double closing = 0;
		for (int axis = 0; axis < 3; axis++) {
			away[axis] /= length;
			closing += (this.speed[me][axis] - this.speed[other][axis]) * away[axis];
		}
		double half = (wanted - Math.sqrt(far)) / 2;
		for (int axis = 0; axis < 3; axis++) {
			push[axis] += away[axis] * half;
			brake[axis] -= away[axis] * Math.min(closing, 0) / 2;
		}
		return true;
	}

	/** 한 점에 겹친 둘은 저마다의 씨앗값으로 갈라선다 — 서로 반대쪽이다 */
	private double[] scattered(int me, int other) {
		Rng mine = new Rng(this.members[me].seed());
		Rng theirs = new Rng(this.members[other].seed());
		double[] out = new double[3];
		for (int axis = 0; axis < 3; axis++) {
			out[axis] = mine.next() - theirs.next();
		}
		if (Math.abs(out[0]) + Math.abs(out[1]) + Math.abs(out[2]) < SAME) {
			// 씨앗값까지 같다 — 이번 틱의 차례로 가른다
			out[1] = me > other ? 1 : -1;
		}
		return out;
	}
}
