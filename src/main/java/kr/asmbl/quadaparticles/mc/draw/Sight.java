/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import org.joml.FrustumIntersection;
import org.jspecify.annotations.Nullable;

/**
 * 화면에 드는 것만 고른다. 그림이 닿는 데는 틱에 한 번만 바뀌므로 틱 끝에 적어 두고 프레임마다 다시 셈하지 않는다.
 * 잇달아 태어난 것은 모여 있어서 함께 묶는다 — 묶음이 통째로 안이나 밖이면 하나하나 묻지도 않는다.
 */
public final class Sight<T extends Sight.Seen> {
	private static final int TOGETHER = 64;
	/** 월드 끝보다 멀다 — 하나가 여기까지 튕겨 나가면 묶음의 상자가 쓸모없다 */
	private static final double FAR = 1.0E8;

	/** 눈에 보일 수 있는 것 */
	public interface Seen {
		/** 이번 틱 동안 그림이 닿는 데까지 · 그릴 것이 없으면 null */
		@Nullable AABB box();

		/** 틱 사이에도 옮겨 다니나 */
		boolean wanders();

		/** 적어 둔 상자가 틀리게 되면 이 묶음에 알린다 */
		void join(Bunch bunch);
	}

	/** 함께 묻는 것들 */
	public static final class Bunch {
		private boolean doubted;

		/** 적어 둔 상자를 다음 틱까지 믿지 않는다 */
		public void doubt() {
			this.doubted = true;
		}
	}

	private static final class Row<T extends Seen> {
		private final Bunch bunch = new Bunch();
		private final List<T> ones = new ArrayList<>(TOGETHER);
		private final List<AABB> boxes = new ArrayList<>(TOGETHER);
		/** 전부를 담는 상자 — 하나도 안 그리면 null */
		private @Nullable BoundingBox whole;

		private void see(Frustum frustum, Consumer<T> draw) {
			if (this.bunch.doubted) {
				seeEach(this.ones, frustum, draw);
				return;
			}
			if (this.whole == null) {
				return;
			}
			int in = frustum.cubeInFrustum(this.whole);
			boolean allIn = in == FrustumIntersection.INSIDE;
			if (!allIn && in != FrustumIntersection.INTERSECT) {
				return;
			}
			for (int i = 0; i < this.ones.size(); i++) {
				AABB box = this.boxes.get(i);
				if (box != null && (allIn || frustum.isVisible(box))) {
					draw.accept(this.ones.get(i));
				}
			}
		}
	}

	private final List<Row<T>> rows = new ArrayList<>();
	/** 상자를 적은 뒤에 들어온 것 */
	private final List<T> late = new ArrayList<>();

	public void add(T one) {
		this.late.add(one);
	}

	/** 틱이 끝날 때마다 새로 적는다 */
	public void gather(Iterable<? extends T> all) {
		this.rows.clear();
		this.late.clear();
		Row<T> row = null;
		for (T one : all) {
			if (row == null || row.ones.size() == TOGETHER) {
				row = new Row<>();
				this.rows.add(row);
			}
			row.ones.add(one);
			row.boxes.add(one.box());
			one.join(row.bunch);
			if (one.wanders()) {
				row.bunch.doubt();
			}
		}
		this.rows.forEach(Sight::enclose);
	}

	private static void enclose(Row<?> row) {
		AABB whole = null;
		for (AABB box : row.boxes) {
			if (box != null) {
				whole = whole == null ? box : whole.minmax(box);
			}
		}
		if (whole == null) {
			return;
		}
		if (!isNear(whole)) {
			row.bunch.doubt();
			return;
		}
		// 정수 상자의 끝 칸은 한 칸을 통째로 뜻한다
		row.whole = new BoundingBox(Mth.floor(whole.minX), Mth.floor(whole.minY), Mth.floor(whole.minZ),
				Mth.floor(whole.maxX), Mth.floor(whole.maxY), Mth.floor(whole.maxZ));
	}

	/** 수가 아닌 것이 섞여도 false */
	private static boolean isNear(AABB box) {
		return Math.min(box.minX, Math.min(box.minY, box.minZ)) > -FAR && Math.max(box.maxX, Math.max(box.maxY, box.maxZ)) < FAR;
	}

	/** 들어온 차례대로 */
	public void see(Frustum frustum, Consumer<T> draw) {
		for (Row<T> row : this.rows) {
			row.see(frustum, draw);
		}
		seeEach(this.late, frustum, draw);
	}

	private static <T extends Seen> void seeEach(List<T> ones, Frustum frustum, Consumer<T> draw) {
		for (T one : ones) {
			AABB box = one.box();
			if (box != null && frustum.isVisible(box)) {
				draw.accept(one);
			}
		}
	}
}
