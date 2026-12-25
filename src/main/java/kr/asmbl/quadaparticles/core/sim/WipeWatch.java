/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.sim;

import org.jspecify.annotations.Nullable;

/** 서버의 «지워 달라» 는 번호로 온다 — 바뀌었을 때만 새로 한 말이다. */
public final class WipeWatch {
	/** 접속한 뒤 이 틱 안에 처음 온 번호는 옛말이다 — 서버의 상태는 조금 늦게 도착한다 */
	private static final int ARRIVING = 100;

	private @Nullable Long seen;
	private int here;

	/** 서버를 떠났다 */
	public void leave() {
		this.seen = null;
		this.here = 0;
	}

	/**
	 * 틱마다 한 번.
	 *
	 * @param number 아직 그런 말이 없으면 null
	 * @return 이번 틱에 지워야 하나
	 */
	public boolean hears(@Nullable Long number) {
		this.here = Math.min(this.here + 1, ARRIVING + 1);
		if (number == null || number.equals(this.seen)) {
			return false;
		}
		boolean fresh = this.seen != null || this.here > ARRIVING;
		this.seen = number;
		return fresh;
	}
}
