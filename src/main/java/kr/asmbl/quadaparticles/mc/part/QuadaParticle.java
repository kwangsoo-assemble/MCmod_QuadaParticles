/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import kr.asmbl.quadaparticles.core.shape.Pose;
import kr.asmbl.quadaparticles.core.shape.Shaper;
import kr.asmbl.quadaparticles.core.sim.Child;
import kr.asmbl.quadaparticles.core.sim.Limits;
import kr.asmbl.quadaparticles.core.sim.Out;
import kr.asmbl.quadaparticles.core.sim.Shift;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.sim.Tether;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.Var;
import kr.asmbl.quadaparticles.mc.draw.Drawn;
import kr.asmbl.quadaparticles.mc.draw.Sight;
import kr.asmbl.quadaparticles.mc.stats.Census;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * 팩이 정한 파티클 하나. 셈은 {@link SimParticle} 이 하고, 여기서는 바닐라 칸과 맞추고 그린다.
 *
 * <p>Figura 는 바닐라 칸(자리 · 속도 · 중력 · 색)을 바로 읽고 쓴다. 그래서 틱마다 칸에서 가져와 셈하고 도로 넣는다.
 * 바닐라의 색 · 투명도 칸은 «부른 쪽이 준 색» 이다 — 수식이 낸 색에 곱한다.
 */
public final class QuadaParticle extends SingleQuadParticle implements Sight.Seen {
	/** 부른 쪽이 중력을 0 으로 준 것과 안 준 것을 가른다 */
	private static final float GRAVITY_NOT_GIVEN = -0.0F;
	private static final float BOX = 0.2F;
	private static final AtomicLong BORN = new AtomicLong();

	/** 파티클에 생긴 일을 듣는다 — touch · phase · notify 는 {@link Out#happen} 대로, 끝나면 remove */
	public interface Listener {
		void hear(String what, @Nullable String name);
	}

	private final QuadaKind kind;
	/** 태어난 차례 */
	private final long number = BORN.getAndIncrement();
	private final SimParticle sim;
	/** 묶음에 들어와야 정해진다 */
	private @Nullable LevelWorld world;
	/** 몇 대째 자식인가 */
	private int depth;
	private long seed = ThreadLocalRandom.current().nextLong();
	private float sizeGiven = 1;
	/** 파일의 것 · 부른 쪽이 준 것 · 부모의 것이 모두 쌓인다 */
	private Set<String> tags;
	/** 부른 아바타의 주인 — 아바타가 부른 것이 아니면 없다 */
	private @Nullable UUID caller;
	private @Nullable Listener listener;
	private @Nullable Tether tether;
	/** 이번 틱에 화면 안인지를 함께 묻는 것들 */
	private Sight.@Nullable Bunch bunch;

	/** ⚠ 어느 스레드에서든 불린다 — 셈은 {@link #birth} 에서 시작한다 */
	QuadaParticle(ClientLevel level, QuadaKind kind, double x, double y, double z, double xd, double yd, double zd) {
		super(level, x, y, z, kind.anySprite());
		this.kind = kind;
		this.sim = new SimParticle(kind.spec().program(), x, y, z, xd, yd, zd);
		// 속도를 받는 생성자는 바닐라가 멋대로 흩는다 — 준 값을 그대로 쓴다
		this.xd = xd;
		this.yd = yd;
		this.zd = zd;
		this.lifetime = (int) this.sim.get(Var.LIFETIME);
		this.gravity = GRAVITY_NOT_GIVEN;
		String tag = kind.spec().tag();
		this.tags = tag.isEmpty() ? Set.of() : Set.of(tag);
	}

	// ── 부른 쪽이 주는 값 ──

	/** @return 이미 태어났으면 false — 난수를 벌써 뽑았다 */
	public boolean setSeed(long seed) {
		if (this.sim.isBorn()) {
			return false;
		}
		this.seed = seed;
		return true;
	}

	/** @return 파일의 vars 에 없는 이름이면 false */
	public boolean setVar(String name, double value) {
		return this.sim.setVar(name, value);
	}

	/** @return 파일의 vars 에 없는 이름이면 NaN */
	public double getVar(String name) {
		return this.sim.getVar(name);
	}

	public void addTag(String tag) {
		if (!this.tags.contains(tag)) {
			this.tags = new HashSet<>(this.tags);
			this.tags.add(tag);
		}
	}

	public void setCaller(@Nullable UUID caller) {
		this.caller = caller;
	}

	/** @param listener null 이면 그만 듣는다 */
	public void listen(@Nullable Listener listener) {
		this.listener = listener;
	}

	/** 지금 자리를 움직이는 것의 자리로 옮기고, 그 뒤로 함께 움직인다 */
	public void follow(Tether.Anchor anchor) {
		Shift shift = shift();
		this.tether = new Tether(anchor, new double[] {this.x - shift.x(), this.y - shift.y(), this.z - shift.z()}, shift);
		moved();
	}

	/** 지금 자리에서 제 움직임만 이어 간다 */
	public void unfollow() {
		if (this.tether != null) {
			this.tether.letGo();
		}
	}

	@Override
	public void setLifetime(int lifetime) {
		super.setLifetime(lifetime);
		this.sim.giveLifetime(lifetime);
	}

	/** 바닐라는 안 부른다 — 여기로 오는 것은 부른 쪽이 준 속도다 */
	@Override
	public void setParticleSpeed(double xd, double yd, double zd) {
		super.setParticleSpeed(xd, yd, zd);
		this.sim.giveSpeed();
	}

	/** 만들 때 속도를 함께 받았으면 부른 쪽이 준 것으로 친다 */
	public void keepSpeed() {
		if (this.xd != 0 || this.yd != 0 || this.zd != 0) {
			this.sim.giveSpeed();
		}
	}

	@Override
	public Particle setPower(float power) {
		this.xd *= power;
		this.yd *= power;
		this.zd *= power;
		return this;
	}

	@Override
	public Particle scale(float scale) {
		this.sizeGiven = scale;
		this.sim.giveScale(scale);
		this.setSize(BOX * scale, BOX * scale);
		moved();
		return this;
	}

	@Override
	public void setPos(double x, double y, double z) {
		super.setPos(x, y, z);
		moved();
	}

	/** 그림이 닿는 데가 바뀌었다 — Figura 는 틱 사이에도 바꾼다 */
	private void moved() {
		if (this.bunch != null) {
			this.bunch.doubt();
		}
	}

	// ── 태어나기 · 한 틱 ──

	/** 묶음에 들어올 때 한 번 — 부른 쪽이 값을 다 준 뒤다 */
	void birth(LevelWorld world) {
		this.world = world;
		if (Float.floatToRawIntBits(this.gravity) != Float.floatToRawIntBits(GRAVITY_NOT_GIVEN)) {
			this.sim.giveGravity(this.gravity);
		}
		run(() -> {
			takeMotion();
			moveAlong();
			this.sim.birth(this.seed, world, this.hasPhysics);
			this.lifetime = (int) this.sim.get(Var.LIFETIME);
			giveMotion();
			this.xo = this.x;
			this.yo = this.y;
			this.zo = this.z;
		});
	}

	@Override
	public void tick() {
		LevelWorld world = this.world;
		if (world == null || !this.isAlive()) {
			return;
		}
		Census.count(this.kind.spec().name(), () -> run(() -> {
			this.xo = this.x;
			this.yo = this.y;
			this.zo = this.z;
			takeMotion();
			if (this.gravity != (float) this.sim.get(Var.GRAVITY)) {
				this.sim.set(Var.GRAVITY, this.gravity);
			}
			moveAlong();
			this.sim.tick(world, new Hands(world), this.hasPhysics);
			if (this.sim.isDead()) {
				this.remove();
				return;
			}
			giveMotion();
			if (this.tether != null && this.tether.jumped()) {
				Shift shift = shift();
				this.xo = this.sim.between(Var.X, 0) + shift.x();
				this.yo = this.sim.between(Var.Y, 0) + shift.y();
				this.zo = this.sim.between(Var.Z, 0) + shift.z();
			}
			this.age = (int) this.sim.get(Var.AGE);
			this.onGround = this.sim.get(Var.ON_GROUND) != 0;
		}));
	}

	/** 바닐라 묶음은 틱에서 난 예외로 게임을 끈다 — 이 파티클만 지운다 */
	private void run(Runnable step) {
		try {
			step.run();
		} catch (RuntimeException e) {
			this.kind.complain(e);
			this.remove();
		}
	}

	/** 매인 것이 옮겨 놓은 만큼 — 셈의 자리에 더하면 월드 자리다 */
	private Shift shift() {
		return this.tether == null ? Shift.NONE : this.tether.now();
	}

	private void moveAlong() {
		if (this.tether != null) {
			this.tether.tick();
			this.sim.carry(this.tether.now(), this.tether.jumped());
		}
	}

	private void takeMotion() {
		Shift shift = shift();
		this.sim.set(Var.X, this.x - shift.x());
		this.sim.set(Var.Y, this.y - shift.y());
		this.sim.set(Var.Z, this.z - shift.z());
		this.sim.set(Var.XD, this.xd);
		this.sim.set(Var.YD, this.yd);
		this.sim.set(Var.ZD, this.zd);
	}

	private void giveMotion() {
		Shift shift = shift();
		this.setPos(this.sim.get(Var.X) + shift.x(), this.sim.get(Var.Y) + shift.y(), this.sim.get(Var.Z) + shift.z());
		this.xd = this.sim.get(Var.XD);
		this.yd = this.sim.get(Var.YD);
		this.zd = this.sim.get(Var.ZD);
		this.gravity = (float) this.sim.get(Var.GRAVITY);
	}

	@Override
	public void remove() {
		if (this.isAlive()) {
			super.remove();
			moved();
			tell("remove", null);
		}
	}

	private void tell(String what, @Nullable String name) {
		if (this.listener != null) {
			this.listener.hear(what, name);
		}
	}

	/** 규칙이 낸 것을 게임에 넣는다 */
	private final class Hands implements Out {
		private final LevelWorld world;

		Hands(LevelWorld world) {
			this.world = world;
		}

		@Override
		public boolean emit(Child child) {
			QuadaParticle parent = QuadaParticle.this;
			ParticleOptions options = parent.kind.child(child.particle(), this.world.level()).orElse(null);
			if (options == null || parent.depth >= Limits.DEPTH || !this.world.takeChild()) {
				return false;
			}
			Particle made = Minecraft.getInstance().particleEngine.createParticle(options,
					child.x(), child.y(), child.z(), child.xd(), child.yd(), child.zd());
			if (made instanceof QuadaParticle ours) {
				ours.depth = parent.depth + 1;
				ours.seed = child.seed();
				ours.caller = parent.caller;
				if (parent.tags.containsAll(ours.tags)) {
					ours.tags = parent.tags;
				} else {
					parent.tags.forEach(ours::addTag);
				}
				child.vars().forEach(ours::setVar);
			}
			double[] color = child.color();
			if (color != null && made instanceof SingleQuadParticle quad) {
				quad.setColor((float) color[0] * parent.rCol, (float) color[1] * parent.gCol, (float) color[2] * parent.bCol);
			}
			return true;
		}

		@Override
		public void sound(String id, double x, double y, double z, double volume, double pitch) {
			QuadaParticle.this.kind.sound(id).ifPresent(sound -> this.world.playSound(sound, x, y, z, volume, pitch));
		}

		@Override
		public void happen(String what, @Nullable String name) {
			tell(what, name);
		}
	}

	// ── 그리기 ──

	QuadaKind kind() {
		return this.kind;
	}

	SimParticle sim() {
		return this.sim;
	}

	/** 지금까지 태어난 파티클의 수 — 다음에 태어날 것의 {@link #number} 다 */
	static long countBorn() {
		return BORN.get();
	}

	long number() {
		return this.number;
	}

	Set<String> tags() {
		return this.tags;
	}

	@Nullable UUID caller() {
		return this.caller;
	}

	int age() {
		return this.age;
	}

	/** 다음 틱이 마지막인가 */
	boolean isLastTick() {
		return this.age >= this.lifetime - 1;
	}

	/** 틱에서 셈한 자리보다 매인 것이 더 간 만큼 */
	private Shift ahead(float partialTick) {
		return this.tether == null ? Shift.NONE : this.tether.ahead(partialTick);
	}

	/** 가운데 점만 보면 큰 그림이 화면 가장자리에서 툭 사라진다 — 크기까지 본다 */
	@Override
	public @Nullable AABB box() {
		if (!this.isAlive() || this.kind.sprites().isEmpty() && this.sim.look().shape() != Look.Shape.ITEM) {
			return null;
		}
		double reach = Shaper.reach(this.sim, this.sizeGiven);
		if (!(reach > 0)) {
			return null;
		}
		Shift ahead = ahead(1);
		return new AABB(this.xo, this.yo, this.zo, this.x, this.y, this.z)
				.expandTowards(ahead.x(), ahead.y(), ahead.z()).inflate(reach);
	}

	@Override
	public boolean wanders() {
		return this.tether != null;
	}

	@Override
	public void join(Sight.Bunch bunch) {
		this.bunch = bunch;
	}

	void draw(Drawn out, float partialTick) {
		int color = ARGB.colorFromFloat(
				channel(Var.ALPHA, this.alpha, partialTick),
				channel(Var.R, this.rCol, partialTick),
				channel(Var.G, this.gCol, partialTick),
				channel(Var.B, this.bCol, partialTick));
		if (ARGB.alpha(color) == 0) {
			return;
		}
		double[] eye = out.eye().at();
		Shift ahead = ahead(partialTick);
		Pose pose = out.shaper().pose(this.sim, partialTick, this.sizeGiven, out.eye(),
				Mth.lerp(partialTick, this.xo, this.x) + ahead.x() - eye[0],
				Mth.lerp(partialTick, this.yo, this.y) + ahead.y() - eye[1],
				Mth.lerp(partialTick, this.zo, this.z) + ahead.z() - eye[2]);
		Look look = this.sim.look();
		int light = this.getLightCoords(partialTick);
		if (look.shape() == Look.Shape.ITEM) {
			this.kind.item(look.item(), this.level).ifPresent(model -> out.item(model, pose, light));
			return;
		}
		int frame = this.sim.frame(this.kind.sprites().size());
		out.shaper().draw(this.sim, partialTick, out.eye(),
				out.brush(this.kind.layer(this.sim.phase(), frame), look.soft(), this.kind.sprites().get(frame), color, light));
	}

	private float channel(Var var, float given, float partialTick) {
		return Math.clamp(drawn(var, partialTick) * given, 0F, 1F);
	}

	private float drawn(Var var, float partialTick) {
		return (float) this.sim.between(var, partialTick);
	}

	@Override
	public ParticleRenderType getGroup() {
		return QuadaGroup.TYPE;
	}

	/** 우리는 {@link #draw} 에서 그림마다 고른다 — 다른 모드가 물을 때만 쓰인다 */
	@Override
	protected Layer getLayer() {
		return this.kind.sprites().isEmpty() ? Layer.TRANSLUCENT : this.kind.layer(0, 0);
	}

	@Override
	protected int getLightCoords(float partialTick) {
		int light = this.sim.look().light();
		return light == Look.WORLD_LIGHT ? super.getLightCoords(partialTick) : LightCoordsUtil.pack(light, light);
	}
}
