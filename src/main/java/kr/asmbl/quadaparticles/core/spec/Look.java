/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

/**
 * 모습 칸 — {@code quada.look}. 틱마다 바뀌는 것(비율 · 중심점 · 그림 번호)은 수식이라 여기 없고 {@link Var} 에 있다.
 *
 * @param planes      quad — 세로축으로 고르게 돌려 세운 장 수
 * @param doubleSided 뒤에서도 보이나
 * @param tail        ribbon 의 꼬리
 * @param item        item 의 모델 이름 · 안 적었으면 빈 글
 * @param soft        블록에 이만큼 가까워지면 옅어진다(블록) · 0 이면 끔
 * @param light       0 ~ 15 · {@link #WORLD_LIGHT} 면 놓인 자리의 밝기
 */
public record Look(Shape shape, Facing facing, int planes, boolean doubleSided, Tail tail, String item,
		Layer layer, boolean seeThrough, double soft, int light) {
	public static final int WORLD_LIGHT = -1;
	public static final int MAX_LIGHT = 15;
	public static final int MAX_PLANES = 4;
	public static final int MAX_TAIL = 32;
	public static final Look DEFAULT = new Look(Shape.QUAD, Facing.CAMERA, 1, false, new Tail(12, 0, 0), "",
			Layer.BY_PICTURE, false, 0, WORLD_LIGHT);

	public enum Shape {
		QUAD, BOX, RIBBON, ITEM
	}

	public enum Facing {
		CAMERA,
		/** 똑바로 서서 옆으로만 돈다 */
		CAMERA_Y,
		/** 화면이 아니라 보는 이의 눈을 향한다 */
		CAMERA_POINT,
		/** 남쪽을 본다 — yaw · pitch · roll 로만 돌린다 */
		FIXED,
		/** 그림의 위가 날아가는 쪽 */
		VELOCITY,
		/** 마지막으로 닿은 면에 눕는다 */
		SURFACE
	}

	/**
	 * @param ticks 몇 틱 전 자리까지 잇나
	 * @param width 끝의 폭 — 머리의 몇 배 · alpha 도 같다
	 */
	public record Tail(int ticks, double width, double alpha) {
	}

	public enum Layer {
		/** 안 적었을 때 — 그림에 반투명한 점이 있나로 고른다(바닐라와 같다) */
		BY_PICTURE,
		OPAQUE,
		TRANSLUCENT,
		ADD
	}
}
