/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import org.jspecify.annotations.Nullable;

/**
 * 파티클을 움직이는 것에 매는 끈. 처음 닿는 틱에 파티클의 제자리를 그것의 자리로 옮기고, 그 뒤로 함께 움직인다.
 * 그것의 자리를 아직 모르면 그대로 있고, 더는 안 움직이면 마지막 자리에 머문다.
 */
public final class Tether {
	/** 매인 것이 어디 있나 */
	public interface Anchor {
		/** @return 아직 모르면 false — out 을 안 건드린다 */
		boolean at(double[] out);
	}

	/** 한 틱에 이보다 멀리 가면 순간이동이다 — 사이를 잇지 않는다 */
	private static final double JUMP = 8;
	/** 이만큼 꼼짝 않던 것은 안 그려지던 것이다 — 그려지면 그동안 간 만큼 한꺼번에 뛴다 */
	private static final int ASLEEP = 5;
	private static final double WAKE_JUMP = 1;

	private @Nullable Anchor anchor;
	private final double[] home;
	private final double[] spot = new double[3];
	private boolean met;
	private Shift before;
	private Shift now;
	private boolean jumped;
	/** 꼼짝 않은 틱 수 */
	private int still;

	/**
	 * @param home 파티클의 제자리 {x, y, z} — 여기가 매인 것의 자리로 간다
	 * @param from 지금까지 옮겨진 만큼
	 */
	public Tether(Anchor anchor, double[] home, Shift from) {
		this.anchor = anchor;
		this.home = home;
		this.before = from;
		this.now = from;
	}

	/** 끈을 놓는다 — 지금 자리에서 제 움직임만 이어 간다 */
	public void letGo() {
		this.anchor = null;
	}

	/** 틱마다 한 번 */
	public void tick() {
		this.before = this.now;
		this.jumped = false;
		if (!look()) {
			return;
		}
		this.now = there();
		double moved = far(this.before, this.now);
		this.jumped = !this.met || moved > (this.still >= ASLEEP ? WAKE_JUMP : JUMP);
		this.still = moved == 0 ? this.still + 1 : 0;
		this.met = true;
		if (this.jumped) {
			this.before = this.now;
		}
	}

	/** 이번 틱에 옮겨진 만큼 */
	public Shift now() {
		return this.now;
	}

	/** 이번 틱에 사이를 이을 수 없게 멀리 갔나 */
	public boolean jumped() {
		return this.jumped;
	}

	/**
	 * 틱 사이를 이은 자리보다 매인 것이 지금 얼마나 더 가 있나 — 그릴 때 더하면 딱 붙어 보인다.
	 *
	 * @param part 두 틱 사이의 어디쯤
	 */
	public Shift ahead(double part) {
		if (!this.met || !look()) {
			return Shift.NONE;
		}
		Shift live = there();
		return new Shift(
				live.x() - this.before.x() - (this.now.x() - this.before.x()) * part,
				live.y() - this.before.y() - (this.now.y() - this.before.y()) * part,
				live.z() - this.before.z() - (this.now.z() - this.before.z()) * part);
	}

	private boolean look() {
		return this.anchor != null && this.anchor.at(this.spot) && Double.isFinite(this.spot[0] + this.spot[1] + this.spot[2]);
	}

	private Shift there() {
		return new Shift(this.spot[0] - this.home[0], this.spot[1] - this.home[1], this.spot[2] - this.home[2]);
	}

	private static double far(Shift a, Shift b) {
		double x = a.x() - b.x();
		double y = a.y() - b.y();
		double z = a.z() - b.z();
		return Math.sqrt(x * x + y * y + z * z);
	}
}
