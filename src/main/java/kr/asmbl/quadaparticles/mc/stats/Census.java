/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.stats;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/** 1초 동안 이름마다 몇 개가 얼마나 걸리나 센다. 부를 때만 센다. */
public final class Census {
	private static final int TICKS = 20;
	private static final double NANOS_PER_MS = 1.0E6;

	private static @Nullable Census running;

	private final Consumer<List<String>> tell;
	/** 이름 → {한 틱마다의 개수를 더한 것, 걸린 나노초} */
	private final Map<String, long[]> found = new TreeMap<>();
	/** 명령을 친 틱은 이미 돌았을 수 있어 안 센다 — 그다음 틱부터 0 */
	private int ticks = -1;

	private Census(Consumer<List<String>> tell) {
		this.tell = tell;
	}

	/** @param tell 다 세면 한 번 불린다 */
	static void start(Consumer<List<String>> tell) {
		running = new Census(tell);
	}

	/** 한 파티클의 한 틱을 하고, 세는 중이면 걸린 시간을 적는다 */
	public static void count(String name, Runnable tick) {
		run(name, 1, tick);
	}

	/** 파티클이 아닌 일 하나 — 걸린 시간만 적는다 */
	public static void time(String name, Runnable work) {
		run(name, 0, work);
	}

	private static void run(String name, int particles, Runnable work) {
		Census census = running;
		if (census == null) {
			work.run();
			return;
		}
		long before = System.nanoTime();
		work.run();
		long[] sum = census.found.computeIfAbsent(name, key -> new long[2]);
		sum[0] += particles;
		sum[1] += System.nanoTime() - before;
	}

	/** 클라 틱마다 */
	public static void tickDone() {
		Census census = running;
		if (census == null) {
			return;
		}
		census.ticks++;
		if (census.ticks == 0) {
			census.found.clear();
		} else if (census.ticks == TICKS) {
			running = null;
			census.tell.accept(census.report());
		}
	}

	private List<String> report() {
		List<String> lines = new ArrayList<>();
		long[] all = new long[2];
		this.found.values().forEach(sum -> {
			all[0] += sum[0];
			all[1] += sum[1];
		});
		lines.add(line("QuadaParticles", all));
		this.found.entrySet().stream()
				.sorted(Comparator.comparingLong(entry -> -entry.getValue()[1]))
				.forEach(entry -> lines.add(line("  " + entry.getKey(), entry.getValue())));
		return lines;
	}

	private static String line(String name, long[] sum) {
		return String.format(Locale.ROOT, "%s: %d개, 한 틱 %.3fms", name, Math.round(sum[0] / (double) TICKS), sum[1] / NANOS_PER_MS / TICKS);
	}
}
