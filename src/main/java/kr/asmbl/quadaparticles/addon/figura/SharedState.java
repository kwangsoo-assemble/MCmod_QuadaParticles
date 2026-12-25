/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.addon.figura;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.mc.part.Emitter;
import kr.asmbl.quadaparticles.mc.part.Shared;
import net.fabricmc.loader.api.FabricLoader;
import org.figuramc.figura.serverdata.ServerDataStore;
import org.jspecify.annotations.Nullable;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.Varargs;

/**
 * 서버가 정한 것을 Figura 의 전역 상태에서 읽는다.
 * <pre>{@code
 * {wind = {x, y, z}, forces = {이름 = {x, y, z, power, radius}},
 *  emitters = {이름 = {id, world, x, y, z, seed, vars = {이름 = 수}, color = {r, g, b}}}, clear = {n, tag}}
 * }</pre>
 */
public final class SharedState {
	private static final String STATE = "quadaParticles";

	private SharedState() {
	}

	/** Figura 가 없으면 {@link Reader} 를 열지 않는다 */
	public static void connect() {
		if (FabricLoader.getInstance().isModLoaded("figura")) {
			Shared.listen(new Reader()::read);
		}
	}

	private static final class Reader {
		private @Nullable LuaValue seen;
		private Shared shared = Shared.NOTHING;
		private boolean broken;

		Shared read() {
			if (this.broken) {
				return Shared.NOTHING;
			}
			try {
				LuaValue now = ServerDataStore.getGlobal(STATE);
				// 값이 바뀌어야 새 물건이 온다
				if (now != this.seen) {
					this.seen = now;
					this.shared = new Shared(air(now), emitters(part(now, "emitters")), wipe(part(now, "clear")));
				}
			} catch (RuntimeException | LinkageError e) {
				this.broken = true;
				this.shared = Shared.NOTHING;
				QuadaParticles.LOGGER.error("서버가 정한 것(바람 · 힘 지점 · 켜 둔 뿌리개 · 지우기)을 읽지 못한다 - 게임을 다시 켤 때까지 없는 것으로 친다", e);
			}
			return this.shared;
		}

		private static Air air(LuaValue state) {
			LuaValue wind = part(state, "wind");
			List<Air.Pull> pulls = new ArrayList<>();
			each(part(state, "forces"), (name, force) -> pulls.add(new Air.Pull(
					number(force, "x"), number(force, "y"), number(force, "z"), number(force, "power"), number(force, "radius"))));
			return new Air(number(wind, "x"), number(wind, "y"), number(wind, "z"), pulls);
		}

		private static Map<String, Emitter> emitters(LuaValue all) {
			Map<String, Emitter> out = new HashMap<>();
			each(all, (tag, one) -> {
				Map<String, Double> vars = new HashMap<>();
				each(part(one, "vars"), (name, value) -> vars.put(name, value.optdouble(0)));
				List<Double> color = new ArrayList<>();
				LuaValue given = part(one, "color");
				for (int i = 1; given.istable() && i <= 3; i++) {
					color.add(given.get(i).optdouble(1));
				}
				// 0 ~ 255 로 적은 색도 받는다 — 템플릿과 같다
				if (color.stream().anyMatch(channel -> channel > 1)) {
					color.replaceAll(channel -> channel / 255);
				}
				out.put(tag, new Emitter(part(one, "id").optjstring(""), part(one, "world").optjstring(""),
						number(one, "x"), number(one, "y"), number(one, "z"), (long) number(one, "seed"), vars, color));
			});
			return out;
		}

		private static Shared.@Nullable Wipe wipe(LuaValue clear) {
			return clear.istable() ? new Shared.Wipe((long) number(clear, "n"), part(clear, "tag").optjstring("")) : null;
		}

		private static void each(LuaValue table, BiConsumer<String, LuaValue> use) {
			if (table.istable()) {
				for (Varargs each = table.next(LuaValue.NIL); !each.arg1().isnil(); each = table.next(each.arg1())) {
					use.accept(each.arg1().tojstring(), each.arg(2));
				}
			}
		}

		private static LuaValue part(LuaValue table, String key) {
			return table.istable() ? table.get(key) : LuaValue.NIL;
		}

		private static double number(LuaValue table, String key) {
			return part(table, key).optdouble(0);
		}
	}
}
