/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.draw;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;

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

	/** 마지막 네모를 보는 이 쪽으로 닮은꼴로 당긴다 — 화면에서는 그대로다 */
	void pullLast(float amount) {
		for (int i = (this.count - 4) * FLOATS; i < this.count * FLOATS; i += FLOATS) {
			this.places[i] *= amount;
			this.places[i + 1] *= amount;
			this.places[i + 2] *= amount;
		}
	}

	void write(VertexConsumer out) {
		for (int i = 0; i < this.count; i++) {
			int at = i * FLOATS;
			out.addVertex(this.places[at], this.places[at + 1], this.places[at + 2])
					.setUv(this.places[at + 3], this.places[at + 4])
					.setColor(this.looks[i * INTS])
					.setLight(this.looks[i * INTS + 1]);
		}
	}

	boolean isEmpty() {
		return this.count == 0;
	}

	void clear() {
		this.count = 0;
	}
}
