/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

/** 지나온 길 — 날아가는 쪽과, 리본이 잇는 앞 자리들. 그리는 데만 쓴다. */
public final class Trace {
	/** 이만큼도 안 갔으면 쪽을 안 바꾼다 — 멈춘 것이 빙글 돌지 않게 */
	private static final double MOVED = 1.0E-4;

	private final double[] way = {0, 1, 0};
	private final double[] wayBefore = {0, 1, 0};
	private double step;
	private double stepBefore;

	/** 틱마다의 자리 — 고리로 돌려 쓴다 */
	private final double[] ring;
	private int newest = -1;
	private int count;

	/** @param ticks 몇 틱 전까지 간직하나 — 틱 사이를 잇느라 하나를 더 둔다 · 0 이면 자리를 안 적는다 */
	Trace(int ticks) {
		this.ring = new double[ticks == 0 ? 0 : (ticks + 2) * 3];
	}

	void start(double x, double y, double z, double xd, double yd, double zd) {
		turn(xd, yd, zd);
		System.arraycopy(this.way, 0, this.wayBefore, 0, 3);
		this.stepBefore = this.step;
		write(x, y, z);
	}

	void move(double fromX, double fromY, double fromZ, double x, double y, double z) {
		System.arraycopy(this.way, 0, this.wayBefore, 0, 3);
		this.stepBefore = this.step;
		turn(x - fromX, y - fromY, z - fromZ);
		write(x, y, z);
	}

	/** 지나온 길을 잊는다 — 멀리 옮겨져 이을 수 없다 */
	void forget() {
		this.newest = -1;
		this.count = 0;
	}

	private void turn(double x, double y, double z) {
		this.step = Math.sqrt(x * x + y * y + z * z);
		if (this.step > MOVED) {
			this.way[0] = x / this.step;
			this.way[1] = y / this.step;
			this.way[2] = z / this.step;
		}
	}

	private void write(double x, double y, double z) {
		if (this.ring.length == 0) {
			return;
		}
		int size = this.ring.length / 3;
		this.newest = (this.newest + 1) % size;
		this.count = Math.min(this.count + 1, size);
		this.ring[this.newest * 3] = x;
		this.ring[this.newest * 3 + 1] = y;
		this.ring[this.newest * 3 + 2] = z;
	}

	/**
	 * 두 틱 사이의 날아가는 쪽.
	 *
	 * @param out 길이 1 로 채운다
	 */
	public void heading(double part, double[] out) {
		double length = 0;
		for (int axis = 0; axis < 3; axis++) {
			out[axis] = this.wayBefore[axis] + (this.way[axis] - this.wayBefore[axis]) * part;
			length += out[axis] * out[axis];
		}
		length = Math.sqrt(length);
		for (int axis = 0; axis < 3; axis++) {
			// 되튀어 정반대가 되면 가운데가 없다 — 새 쪽으로 바로 넘어간다
			out[axis] = length > MOVED ? out[axis] / length : this.way[axis];
		}
	}

	/** 한 틱에 간 거리 */
	public double step(double part) {
		return this.stepBefore + (this.step - this.stepBefore) * part;
	}

	/** 지금 자리 말고 간직한 앞 자리의 수 */
	public int past() {
		return Math.max(0, this.count - 1);
	}

	/** back 틱 앞의 자리 */
	public void at(int back, double[] out) {
		int size = this.ring.length / 3;
		System.arraycopy(this.ring, Math.floorMod(this.newest - back, size) * 3, out, 0, 3);
	}

	/** 지금 자리에서 가장 먼 앞 자리까지 */
	double spread(double x, double y, double z) {
		double far = 0;
		for (int i = 0; i < this.count; i++) {
			double dx = this.ring[i * 3] - x;
			double dy = this.ring[i * 3 + 1] - y;
			double dz = this.ring[i * 3 + 2] - z;
			far = Math.max(far, dx * dx + dy * dy + dz * dz);
		}
		return Math.sqrt(far);
	}
}
