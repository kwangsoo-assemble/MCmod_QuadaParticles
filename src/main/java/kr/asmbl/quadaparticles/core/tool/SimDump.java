/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.tool;

import com.google.gson.Gson;
import com.google.gson.annotations.SerializedName;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.core.spec.SpecBook;
import kr.asmbl.quadaparticles.core.spec.Var;

/**
 * 게임 없이 파티클을 돌려 틱마다의 값을 적는다 — 하네스 시뮬 도구가 부른다.
 * 표준 입력으로 {@link Request} 를, 표준 출력으로 {@link Answer} 를 JSON 으로 주고받는다.
 */
public final class SimDump {
	private SimDump() {
	}

	/** @param files 이름 → 파티클 파일의 글 · 이어받는 파일까지 */
	private record Request(Map<String, String> files, String name, int ticks, List<double[]> boxes, double[] eye, double light, List<Spawn> spawns) {
	}

	/** @param lifetime 안 주면 null — gravity 도 같다 */
	private record Spawn(long seed, double[] pos, double[] vel, Map<String, Double> vars, Integer lifetime, Double gravity, Boolean physics) {
	}

	/**
	 * @param problems 틀린 파일의 이름 → 틀린 곳. 부른 파일이 틀렸으면 나머지는 비어 있다
	 * @param tracks   파티클마다 · 틱마다 · columns 차례의 값
	 */
	private record Answer(Map<String, List<String>> problems, List<String> textures, Shown look, List<String> columns, List<List<double[]>> tracks) {
	}

	private record Shown(String layer, @SerializedName("see_through") boolean seeThrough, int light) {
		static Shown of(Look look) {
			return new Shown(look.layer().name().toLowerCase(Locale.ROOT), look.seeThrough(), look.light());
		}
	}

	public static void main(String[] args) throws IOException {
		Gson gson = new Gson();
		Request request = gson.fromJson(new String(System.in.readAllBytes(), StandardCharsets.UTF_8), Request.class);
		new PrintStream(System.out, true, StandardCharsets.UTF_8).println(gson.toJson(answer(request)));
	}

	private static Answer answer(Request request) {
		SpecBook book = SpecBook.read(request.files());
		ParticleSpec spec = book.specs().get(request.name());
		if (spec == null) {
			return new Answer(book.problems(), List.of(), null, List.of(), List.of());
		}
		List<List<double[]>> tracks = new ArrayList<>();
		for (Spawn spawn : request.spawns()) {
			tracks.add(track(spec, spawn, request));
		}
		return new Answer(book.problems(), spec.textures(), Shown.of(spec.look()), Arrays.stream(Var.values()).map(Var::word).toList(), tracks);
	}

	private static List<double[]> track(ParticleSpec spec, Spawn spawn, Request request) {
		SimParticle particle = new SimParticle(spec.program(), spawn.pos()[0], spawn.pos()[1], spawn.pos()[2],
				spawn.vel()[0], spawn.vel()[1], spawn.vel()[2]);
		if (spawn.lifetime() != null) {
			particle.giveLifetime(spawn.lifetime());
		}
		if (spawn.gravity() != null) {
			particle.giveGravity(spawn.gravity());
		}
		if (spawn.vars() != null) {
			spawn.vars().forEach(particle::setVar);
		}
		boolean collides = spawn.physics() == null || spawn.physics();

		List<double[]> track = new ArrayList<>();
		particle.birth(spawn.seed(), new BoxWorld(request.boxes(), request.eye(), 0, request.light()));
		while (!particle.isDead() && track.size() <= request.ticks()) {
			track.add(row(particle, spec.textures().size()));
			particle.tick(new BoxWorld(request.boxes(), request.eye(), track.size(), request.light()), collides);
		}
		return track;
	}

	private static double[] row(SimParticle particle, int frames) {
		double[] row = new double[Var.values().length];
		for (Var var : Var.values()) {
			row[var.ordinal()] = var == Var.FRAME ? particle.frame(frames) : particle.get(var);
		}
		return row;
	}
}
