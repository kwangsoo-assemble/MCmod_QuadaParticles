/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import org.joml.Vector3f;

/** 한 층에 그릴 네모들 — 꼭짓점 넷이 한 장. 프레임마다 비우고 다시 채운다. */
final class Quads {
	private static final int FLOATS = 5;
	private static final int INTS = 2;

	private float[] places = new float[1024 * FLOATS];
	private int[] looks = new int[1024 * INTS];
	private int count;

	void add(float x, float y, float z, float u, float v, int color, int light) {
		if ((this.count + 1) * FLOATS > this.places.length) {
			this.places = Arrays.copyOf(this.places, this.places.length * 2);
			this.looks = Arrays.copyOf(this.looks, this.looks.length * 2);
		}
		int at = this.count * FLOATS;
		this.places[at] = x;
		this.places[at + 1] = y;
		this.places[at + 2] = z;
		this.places[at + 3] = u;
		this.places[at + 4] = v;
		this.looks[this.count * INTS] = color;
		this.looks[this.count * INTS + 1] = light;
		this.count++;
	}

	void write(VertexConsumer out) {
		for (int i = 0; i < this.count; i++) {
			write(out, i, 0, 0, 0, 1);
		}
	}

	/**
	 * 네모마다 눈 쪽으로 닮은꼴로 당겨 쓴다 — 화면에서는 그대로다.
	 *
	 * @param back   눈의 뒤쪽 방향
	 * @param nearby 눈앞 이만큼까지. 이미 더 가까운 것은 그대로 둔다
	 */
	void writePulled(VertexConsumer out, Vector3f eye, double[] back, float nearby) {
		for (int quad = 0; quad < this.count; quad += 4) {
			double nearest = Double.POSITIVE_INFINITY;
			for (int i = quad; i < quad + 4; i++) {
				int at = i * FLOATS;
				nearest = Math.min(nearest, -((this.places[at] - eye.x) * back[0] + (this.places[at + 1] - eye.y) * back[1]
						+ (this.places[at + 2] - eye.z) * back[2]));
			}
			float keep = nearest > nearby ? (float) (nearby / nearest) : 1;
			for (int i = quad; i < quad + 4; i++) {
				write(out, i, eye.x * (1 - keep), eye.y * (1 - keep), eye.z * (1 - keep), keep);
			}
		}
	}

	private void write(VertexConsumer out, int i, float x, float y, float z, float scale) {
		int at = i * FLOATS;
		out.addVertex(this.places[at] * scale + x, this.places[at + 1] * scale + y, this.places[at + 2] * scale + z)
				.setUv(this.places[at + 3], this.places[at + 4])
				.setColor(this.looks[i * INTS])
				.setLight(this.looks[i * INTS + 1]);
	}

	boolean isEmpty() {
		return this.count == 0;
	}

	void clear() {
		this.count = 0;
	}
}
