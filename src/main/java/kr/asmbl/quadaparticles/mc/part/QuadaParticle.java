/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.part;

import java.util.concurrent.ThreadLocalRandom;
import kr.asmbl.quadaparticles.core.sim.Child;
import kr.asmbl.quadaparticles.core.sim.Limits;
import kr.asmbl.quadaparticles.core.sim.Out;
import kr.asmbl.quadaparticles.core.sim.SimParticle;
import kr.asmbl.quadaparticles.core.spec.Look;
import kr.asmbl.quadaparticles.core.spec.Var;
import kr.asmbl.quadaparticles.mc.stats.Census;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.jspecify.annotations.Nullable;

/**
 * 팩이 정한 파티클 하나. 셈은 {@link SimParticle} 이 하고, 여기서는 바닐라 칸과 맞추고 그린다.
 *
 * <p>Figura 는 바닐라 칸(자리 · 속도 · 중력 · 색)을 바로 읽고 쓴다. 그래서 틱마다 칸에서 가져와 셈하고 도로 넣는다.
 * 바닐라의 색 · 투명도 칸은 «부른 쪽이 준 색» 이다 — 수식이 낸 색에 곱한다.
 */
public final class QuadaParticle extends SingleQuadParticle {
	/** 부른 쪽이 중력을 0 으로 준 것과 안 준 것을 가른다 */
	private static final float GRAVITY_NOT_GIVEN = -0.0F;
	private static final float BOX = 0.2F;
	private static final double CORNER = Math.sqrt(2);

	private final QuadaKind kind;
	private final SimParticle sim;
	/** 묶음에 들어와야 정해진다 */
	private @Nullable LevelWorld world;
	/** 몇 대째 자식인가 */
	private int depth;
	private long seed = ThreadLocalRandom.current().nextLong();
	private float sizeGiven = 1;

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

	@Override
	public void setLifetime(int lifetime) {
		super.setLifetime(lifetime);
		this.sim.giveLifetime(lifetime);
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
		return this;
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
			this.sim.tick(world, new Hands(world), this.hasPhysics);
			if (this.sim.isDead()) {
				this.remove();
				return;
			}
			giveMotion();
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

	private void takeMotion() {
		this.sim.set(Var.X, this.x);
		this.sim.set(Var.Y, this.y);
		this.sim.set(Var.Z, this.z);
		this.sim.set(Var.XD, this.xd);
		this.sim.set(Var.YD, this.yd);
		this.sim.set(Var.ZD, this.zd);
	}

	private void giveMotion() {
		this.setPos(this.sim.get(Var.X), this.sim.get(Var.Y), this.sim.get(Var.Z));
		this.xd = this.sim.get(Var.XD);
		this.yd = this.sim.get(Var.YD);
		this.zd = this.sim.get(Var.ZD);
		this.gravity = (float) this.sim.get(Var.GRAVITY);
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
	}

	// ── 그리기 ──

	QuadaKind kind() {
		return this.kind;
	}

	/** 가운데 점만 보면 큰 그림이 화면 가장자리에서 툭 사라진다 — 크기까지 본다 */
	boolean isIn(Frustum frustum) {
		double reach = Math.max(this.sim.between(Var.SIZE, 0), this.sim.between(Var.SIZE, 1)) * this.sizeGiven * CORNER;
		return this.isAlive() && reach > 0 && !this.kind.sprites().isEmpty()
				&& frustum.isVisible(new AABB(this.xo, this.yo, this.zo, this.x, this.y, this.z).inflate(reach));
	}

	@Override
	public void extract(QuadParticleRenderState out, Camera camera, float partialTick) {
		float size = drawn(Var.SIZE, partialTick) * this.sizeGiven;
		int color = ARGB.colorFromFloat(
				channel(Var.ALPHA, this.alpha, partialTick),
				channel(Var.R, this.rCol, partialTick),
				channel(Var.G, this.gCol, partialTick),
				channel(Var.B, this.bCol, partialTick));
		if (size <= 0 || ARGB.alpha(color) == 0) {
			return;
		}
		Quaternionf rotation = new Quaternionf(camera.rotation()).rotateZ(drawn(Var.ROLL, partialTick));
		Vec3 eye = camera.position();
		int frame = this.sim.frame(this.kind.sprites().size());
		TextureAtlasSprite sprite = this.kind.sprites().get(frame);
		out.add(this.kind.layer(this.sim.phase(), frame),
				(float) (Mth.lerp(partialTick, this.xo, this.x) - eye.x),
				(float) (Mth.lerp(partialTick, this.yo, this.y) - eye.y),
				(float) (Mth.lerp(partialTick, this.zo, this.z) - eye.z),
				rotation.x, rotation.y, rotation.z, rotation.w,
				size, sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1(),
				color, this.getLightCoords(partialTick));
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

	/** 우리는 {@link #extract} 에서 그림마다 고른다 — 다른 모드가 물을 때만 쓰인다 */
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
