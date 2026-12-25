/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import java.util.Arrays;

/**
 * 막을 것이 없는 칸을 기억한다. 그런 곳만 지나는 파티클은 블록에 묻지 않아도 된다.
 * 파티클은 몰려 있어서 같은 칸을 되풀이해 묻는다 — 한 번 본 칸은 {@link #forget} 할 때까지 다시 안 본다.
 */
public final class OpenAir {
	/** 그 칸의 블록에 묻는다 */
	public interface Cells {
		/** 아무것도 안 막나 */
		boolean isEmpty(int x, int y, int z);

		/** 울타리처럼 제 칸 밖까지 막을 수 있나 */
		boolean reachesOut(int x, int y, int z);
	}

	/** 바닐라가 블록을 훑을 때 더 보는 폭 */
	private static final double EDGE = 1.0E-7;
	/** 이보다 많은 칸에 걸치면 따지지 않는다 */
	private static final int MOST = 8;
	private static final int SLOTS = 1 << 12;

	private final Cells cells;
	// 자리마다 마지막에 본 칸 하나 — 겹치면 덮어쓴다
	private final int[] xs = new int[SLOTS];
	private final int[] ys = new int[SLOTS];
	private final int[] zs = new int[SLOTS];
	private final int[] when = new int[SLOTS];
	private final boolean[] open = new boolean[SLOTS];
	private int now = 1;

	public OpenAir(Cells cells) {
		this.cells = cells;
	}

	/** 블록이 바뀌었을 수 있다 */
	public void forget() {
		if (++this.now == 0) {
			Arrays.fill(this.when, 0);
			this.now = 1;
		}
	}

	/** 옮기려는 상자가 지나는 곳에 막을 것이 하나도 없나 — 모르면 false · 인수는 {@link SimWorld#collide} 와 같다 */
	public boolean isAlong(double x, double y, double z, double half, double height, double[] move) {
		int x0 = floor(x - half + Math.min(move[0], 0) - EDGE);
		int y0 = floor(y + Math.min(move[1], 0) - EDGE);
		int z0 = floor(z - half + Math.min(move[2], 0) - EDGE);
		int x1 = floor(x + half + Math.max(move[0], 0) + EDGE);
		int y1 = floor(y + height + Math.max(move[1], 0) + EDGE);
		int z1 = floor(z + half + Math.max(move[2], 0) + EDGE);
		if ((x1 - x0 + 1L) * (y1 - y0 + 1L) * (z1 - z0 + 1L) > MOST) {
			return false;
		}
		for (int cx = x0; cx <= x1; cx++) {
			for (int cy = y0; cy <= y1; cy++) {
				for (int cz = z0; cz <= z1; cz++) {
					if (!isOpen(cx, cy, cz)) {
						return false;
					}
				}
			}
		}
		return true;
	}

	private boolean isOpen(int x, int y, int z) {
		int hash = (x * 31 + y) * 31 + z;
		int slot = (hash ^ hash >>> 12) & SLOTS - 1;
		if (this.when[slot] != this.now || this.xs[slot] != x || this.ys[slot] != y || this.zs[slot] != z) {
			this.xs[slot] = x;
			this.ys[slot] = y;
			this.zs[slot] = z;
			this.when[slot] = this.now;
			this.open[slot] = this.cells.isEmpty(x, y, z) && !isReached(x, y, z);
		}
		return this.open[slot];
	}

	/** 이웃 칸의 블록이 이 칸까지 넘어올 수 있나 */
	private boolean isReached(int x, int y, int z) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (this.cells.reachesOut(x + dx, y + dy, z + dz)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static int floor(double value) {
		return (int) Math.floor(value);
	}
}
