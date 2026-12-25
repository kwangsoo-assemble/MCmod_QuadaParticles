/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura;

import java.util.ArrayList;
import java.util.List;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.mc.part.Weather;
import net.fabricmc.loader.api.FabricLoader;
import org.figuramc.figura.serverdata.ServerDataStore;
import org.jspecify.annotations.Nullable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;

/**
 * 서버가 정한 바람 · 힘 지점을 Figura 의 전역 상태에서 읽는다.
 * {@code {wind = {x, y, z}, forces = {이름 = {x, y, z, power, radius}}}}
 */
public final class SharedAir {
	private static final String STATE = "quadaParticles";

	private SharedAir() {
	}

	/** Figura 가 없으면 {@link Reader} 를 열지 않는다 */
	public static void connect() {
		if (FabricLoader.getInstance().isModLoaded("figura")) {
			Weather.listen(new Reader()::read);
		}
	}

	private static final class Reader {
		private @Nullable LuaValue seen;
		private Air air = Air.CALM;
		private boolean broken;

		Air read() {
			if (this.broken) {
				return Air.CALM;
			}
			try {
				LuaValue now = ServerDataStore.getGlobal(STATE);
				// 값이 바뀌어야 새 물건이 온다
				if (now != this.seen) {
					this.seen = now;
					this.air = air(now);
				}
			} catch (RuntimeException | LinkageError e) {
				this.broken = true;
				this.air = Air.CALM;
				QuadaParticles.LOGGER.error("바람 · 힘 지점을 읽지 못한다 - 게임을 다시 켤 때까지 잔잔하다", e);
			}
			return this.air;
		}

		private static Air air(LuaValue state) {
			LuaValue wind = part(state, "wind");
			LuaValue forces = part(state, "forces");
			List<Air.Pull> pulls = new ArrayList<>();
			if (forces.istable()) {
				for (Varargs each = forces.next(LuaValue.NIL); !each.arg1().isnil(); each = forces.next(each.arg1())) {
					LuaValue force = each.arg(2);
					pulls.add(new Air.Pull(number(force, "x"), number(force, "y"), number(force, "z"),
							number(force, "power"), number(force, "radius")));
				}
			}
			return new Air(number(wind, "x"), number(wind, "y"), number(wind, "z"), pulls);
		}

		private static LuaValue part(LuaValue table, String key) {
			return table.istable() ? table.get(key) : LuaValue.NIL;
		}

		private static double number(LuaValue table, String key) {
			return part(table, key).optdouble(0);
		}
	}
}
