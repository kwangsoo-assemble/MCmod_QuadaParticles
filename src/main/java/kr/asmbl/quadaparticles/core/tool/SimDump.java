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
import java.util.TreeMap;
import java.util.stream.Stream;
import kr.asmbl.quadaparticles.core.shape.Eye;
import kr.asmbl.quadaparticles.core.shape.Shaper;
import kr.asmbl.quadaparticles.core.sim.Air;
import kr.asmbl.quadaparticles.core.sim.Child;
import kr.asmbl.quadaparticles.core.sim.Crowd;
import kr.asmbl.quadaparticles.core.sim.Limits;
import kr.asmbl.quadaparticles.core.sim.Out;
import kr.asmbl.quadaparticles.core.sim.Passer;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.AutoBook;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.ParticleSpec;
import kr.asmbl.quadaparticles.core.spec.SpecBook;
import kr.asmbl.quadaparticles.core.spec.Var;
import org.jspecify.annotations.Nullable;

/**
 * 게임 없이 파티클을 돌려 틱마다의 값을 적는다 — 하네스 시뮬 도구가 부른다.
 * 표준 입력으로 {@link Request} 를, 표준 출력으로 {@link Answer} 를 JSON 으로 주고받는다.
 */
public final class SimDump {
	private static final double[] PERSON = {0.6, 1.8};
	/** 이만큼 멀면 나란히 보는 것과 같다 */
	private static final double FAR_EYE = 10_000;

	private final Request request;
	private final Map<String, ParticleSpec> specs;
	private final List<Track> tracks = new ArrayList<>();
	private final List<Event> events = new ArrayList<>();
	private List<Living> alive = new ArrayList<>();
	private final List<Living> newborn = new ArrayList<>();
	private final Shaper shaper = new Shaper();
	private final Crowd crowd = new Crowd();
	private int tick;
	private int children;

	private SimDump(Request request, Map<String, ParticleSpec> specs) {
		this.request = request;
		this.specs = specs;
	}

	/**
	 * @param files 이름 → 파티클 파일의 글 · 이어받는 파일까지
	 * @param water 없으면 null — air 도 같다
	 * @param view  네모까지 받으려면 — 안 주면 null
	 * @param autos 이름 → 저절로 나오기 파일의 글 · 읽어 보기만 한다
	 */
	private record Request(Map<String, String> files, String name, int ticks, List<double[]> boxes, double[] eye, double light,
			BoxWorld.@Nullable Water water, @Nullable Air air, List<Walker> walkers, List<Spawn> spawns, @Nullable View view,
			@Nullable Map<String, String> autos) {
	}

	/** 나란히 보는 카메라 — every 틱마다 네모를 적는다. 방향 셋은 {@link Eye} 와 같다 */
	private record View(int every, double[] right, double[] up, double[] back) {
		Eye eye() {
			return new Eye(new double[] {this.back[0] * FAR_EYE, this.back[1] * FAR_EYE, this.back[2] * FAR_EYE}, this.right, this.up, this.back);
		}
	}

	/** 곧게 걷는 사람 하나 — from 은 발 자리, vel 은 한 틱에 가는 만큼 */
	private record Walker(double[] from, double[] vel) {
		Passer at(int tick) {
			double x = this.from[0] + this.vel[0] * tick;
			double y = this.from[1] + this.vel[1] * tick;
			double z = this.from[2] + this.vel[2] * tick;
			double half = PERSON[0] / 2;
			return new Passer(new double[] {x - half, y, z - half, x + half, y + PERSON[1], z + half}, this.vel[0], this.vel[1], this.vel[2]);
		}
	}

	/**
	 * @param color    부른 쪽이 준 색 {r, g, b}
	 * @param lifetime 안 주면 null — gravity 도 같다
	 */
	private record Spawn(long seed, double[] pos, double[] vel, double[] color, @Nullable Map<String, Double> vars,
			@Nullable Integer lifetime, @Nullable Double gravity, @Nullable Boolean physics) {
	}

	/**
	 * @param problems 틀린 파일의 이름 → 틀린 곳. 부른 파일이 틀렸으면 나머지는 비어 있다
	 * @param doubts   읽히기는 했지만 게임에서 어긋날 곳
	 * @param autos    저절로 나오기 파일의 problems · doubts
	 */
	private record Answer(Map<String, List<String>> problems, Map<String, List<String>> doubts, Map<String, Kind> kinds,
			List<String> columns, List<Track> tracks, List<Event> events, Checked autos) {
	}

	private record Checked(Map<String, List<String>> problems, Map<String, List<String>> doubts) {
	}

	/** @param looks 단계마다의 모습 */
	private record Kind(List<String> textures, List<Shown> looks) {
	}

	private record Shown(String shape, String item, String layer, @SerializedName("see_through") boolean seeThrough, double soft, int light) {
		static Shown of(Look look) {
			return new Shown(look.shape().name().toLowerCase(Locale.ROOT), look.item(), look.layer().name().toLowerCase(Locale.ROOT),
					look.seeThrough(), look.soft(), look.light());
		}
	}

	/**
	 * 파티클 하나.
	 *
	 * @param from 태어난 틱
	 * @param rows   틱마다 · columns 차례의 값
	 * @param meshes 부른 틱에만 — 틱 → 꼭짓점마다 {x, y, z, u, v, alpha, shade} 를 이어 붙인 것
	 */
	private record Track(String kind, int from, List<double[]> rows, Map<Integer, double[]> meshes) {
	}

	/** 소리이거나, 알림이거나, 우리가 돌릴 수 없는(바닐라) 파티클을 낸 일 */
	private record Event(int tick, String what, String id, double[] pos, double[] values) {
	}

	public static void main(String[] args) throws IOException {
		Gson gson = new Gson();
		Request request = gson.fromJson(new String(System.in.readAllBytes(), StandardCharsets.UTF_8), Request.class);
		new PrintStream(System.out, true, StandardCharsets.UTF_8).println(gson.toJson(answer(request)));
	}

	private static Answer answer(Request request) {
		SpecBook book = SpecBook.read(request.files());
		SimDump dump = new SimDump(request, book.specs());
		if (book.specs().containsKey(request.name())) {
			dump.run();
		}
		Map<String, Kind> kinds = new TreeMap<>();
		for (Track track : dump.tracks) {
			ParticleSpec spec = book.specs().get(track.kind());
			kinds.computeIfAbsent(track.kind(), name -> new Kind(spec.textures(),
					spec.program().phases().stream().map(phase -> Shown.of(phase.look())).toList()));
		}
		List<String> columns = Stream.concat(Arrays.stream(Var.values()).map(Var::word), Stream.of("phase")).toList();
		return new Answer(book.problems(), book.doubts(), kinds, columns, dump.tracks, dump.events,
				request.autos() == null ? null : check(AutoBook.read(request.autos()), book.specs()));
	}

	private static Checked check(AutoBook book, Map<String, ParticleSpec> specs) {
		Map<String, List<String>> doubts = new TreeMap<>();
		book.rules().forEach((name, rule) -> {
			if (!specs.containsKey(rule.particle()) && !rule.particle().startsWith("minecraft:")) {
				doubts.put(name, List.of("잘 읽힌 파일이 없는 파티클이다 - " + rule.particle()));
			}
		});
		return new Checked(book.problems(), doubts);
	}

	private void run() {
		for (Spawn spawn : this.request.spawns()) {
			first(spawn);
		}
		while (!this.newborn.isEmpty() || !this.alive.isEmpty()) {
			this.alive.addAll(this.newborn);
			this.newborn.clear();
			this.alive.forEach(Living::write);
			if (this.tick == this.request.ticks()) {
				return;
			}
			this.tick++;
			this.children = 0;
			this.alive.forEach(each -> this.crowd.join(each.particle));
			this.crowd.meet();
			BoxWorld world = world();
			this.alive.forEach(each -> each.particle.tick(world, each, each.collides));
			this.alive = new ArrayList<>(this.alive.stream().filter(each -> !each.particle.isDead()).toList());
			this.newborn.forEach(each -> each.particle.birth(each.seed, world, each.collides));
		}
	}

	private void first(Spawn spawn) {
		Living living = new Living(this.request.name(), spawn.pos(), spawn.vel(), spawn.seed(), 0,
				spawn.physics() == null || spawn.physics(), spawn.color());
		if (spawn.lifetime() != null) {
			living.particle.giveLifetime(spawn.lifetime());
		}
		if (spawn.gravity() != null) {
			living.particle.giveGravity(spawn.gravity());
		}
		double[] vel = spawn.vel();
		if (vel[0] != 0 || vel[1] != 0 || vel[2] != 0) {
			living.particle.giveSpeed();
		}
		if (spawn.vars() != null) {
			spawn.vars().forEach(living.particle::setVar);
		}
		living.particle.birth(living.seed, world(), living.collides);
		this.newborn.add(living);
	}

	private BoxWorld world() {
		return new BoxWorld(this.request.boxes(), this.request.eye(), this.request.light(), this.request.water(),
				this.request.walkers().stream().map(walker -> walker.at(this.tick)).toList(),
				this.request.air() == null ? Air.CALM : this.request.air(), this.tick);
	}

	/** 살아 있는 파티클 하나 */
	private final class Living implements Out {
		private final ParticleSpec spec;
		private final SimParticle particle;
		private final Track track;
		private final long seed;
		private final int depth;
		private final boolean collides;
		/** 받은 색 — 게임처럼 수식의 색에 곱한다 */
		private final double[] tint;

		Living(String name, double[] pos, double[] vel, long seed, int depth, boolean collides, double[] tint) {
			this.spec = SimDump.this.specs.get(name);
			this.particle = new SimParticle(this.spec.program(), pos[0], pos[1], pos[2], vel[0], vel[1], vel[2]);
			this.track = new Track(name, SimDump.this.tick, new ArrayList<>(), new TreeMap<>());
			this.seed = seed;
			this.depth = depth;
			this.collides = collides;
			this.tint = tint;
			SimDump.this.tracks.add(this.track);
		}

		void write() {
			double[] row = new double[Var.values().length + 1];
			for (Var var : Var.values()) {
				row[var.ordinal()] = this.particle.get(var);
			}
			row[Var.FRAME.ordinal()] = this.spec.textures().isEmpty() ? 0 : this.particle.frame(this.spec.textures().size());
			for (int i = 0; i < this.tint.length; i++) {
				row[Var.R.ordinal() + i] *= this.tint[i];
			}
			row[row.length - 1] = this.particle.phase();
			this.track.rows().add(row);
			View view = SimDump.this.request.view();
			if (view != null && SimDump.this.tick % view.every() == 0) {
				this.track.meshes().put(SimDump.this.tick, mesh(view.eye()));
			}
		}

		private double[] mesh(Eye eye) {
			List<Double> out = new ArrayList<>();
			double[] at = eye.at();
			SimDump.this.shaper.pose(this.particle, 1, 1, eye,
					this.particle.get(Var.X) - at[0], this.particle.get(Var.Y) - at[1], this.particle.get(Var.Z) - at[2]);
			SimDump.this.shaper.draw(this.particle, 1, eye, (x, y, z, u, v, alpha, shade) -> {
				for (double value : new double[] {x + at[0], y + at[1], z + at[2], u, v, alpha, shade}) {
					out.add(Math.round(value * 10_000) / 10_000.0);
				}
			});
			return out.stream().mapToDouble(Double::doubleValue).toArray();
		}

		@Override
		public boolean emit(Child child) {
			if (this.depth >= Limits.DEPTH || SimDump.this.children >= Limits.CHILDREN_PER_TICK) {
				return false;
			}
			SimDump.this.children++;
			double[] pos = {child.x(), child.y(), child.z()};
			double[] vel = {child.xd(), child.yd(), child.zd()};
			if (!SimDump.this.specs.containsKey(child.particle())) {
				SimDump.this.events.add(new Event(SimDump.this.tick, "emit", child.particle(), pos, vel));
				return true;
			}
			double[] tint = {1, 1, 1};
			if (child.color() != null) {
				Arrays.setAll(tint, i -> child.color()[i] * this.tint[i]);
			}
			Living living = new Living(child.particle(), pos, vel, child.seed(), this.depth + 1, true, tint);
			child.vars().forEach(living.particle::setVar);
			SimDump.this.newborn.add(living);
			return true;
		}

		@Override
		public void sound(String id, double x, double y, double z, double volume, double pitch) {
			SimDump.this.events.add(new Event(SimDump.this.tick, "sound", id, new double[] {x, y, z}, new double[] {volume, pitch}));
		}

		@Override
		public void happen(String what, @Nullable String name) {
			if (what.equals("notify")) {
				double[] pos = {this.particle.get(Var.X), this.particle.get(Var.Y), this.particle.get(Var.Z)};
				SimDump.this.events.add(new Event(SimDump.this.tick, what, name, pos, new double[0]));
			}
		}
	}
}
