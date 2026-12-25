/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.core.spec;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeSet;
import kr.asmbl.quadaparticles.core.expr.ExprReader;
import org.jspecify.annotations.Nullable;

/** 수식에 쓰는 이름 → 칸 번호. 앞쪽은 {@link Var}, 그 뒤에 파일의 vars · keep 이 온다. */
final class Names {
	private final Map<String, Integer> slots = new HashMap<>();
	private int next = Var.values().length;

	Names() {
		for (Var var : Var.values()) {
			if (var != Var.FRAME) {
				this.slots.put(var.word(), var.ordinal());
			}
		}
	}

	/** 이름을 더하면 여기에도 나타난다 */
	Map<String, Integer> slots() {
		return this.slots;
	}

	int count() {
		return this.next;
	}

	/** @return 새 칸 번호 · 쓸 수 없는 이름이면 null */
	@Nullable Integer add(Fields fields, String path, String word) {
		if (!ExprReader.isName(word)) {
			fields.wrong(path, "이름은 글자 · 숫자 · _ 로만 적고 숫자로 시작하지 않는다");
			return null;
		}
		// frame 은 look.frame 으로만 적는 말이다
		if (this.slots.containsKey(word) || ExprReader.isTaken(word) || word.equals(Var.FRAME.word())) {
			fields.wrong(path, "이미 뜻이 있는 이름이다");
			return null;
		}
		int slot = addHidden();
		this.slots.put(word, slot);
		return slot;
	}

	/** 수식에서 부를 수 없는 칸 */
	int addHidden() {
		return this.next++;
	}

	/**
	 * 값을 적을 칸.
	 *
	 * @param own 파일이 이름 지은 값도 되나
	 * @return 정할 수 없는 이름이면 null
	 */
	@Nullable Integer settable(Fields fields, String path, String word, boolean atBirth, boolean own) {
		Integer slot = this.slots.get(word);
		if (slot != null && (slot < Var.values().length ? Var.values()[slot].canSet(atBirth) : own)) {
			return slot;
		}
		TreeSet<String> can = new TreeSet<>();
		Arrays.stream(Var.values()).filter(v -> v.canSet(atBirth)).forEach(v -> can.add(v.word()));
		fields.wrong(path, "여기서 정할 수 없는 값이다 - 정할 수 있는 것 " + String.join(" ", can) + (own ? " 그리고 vars · keep 의 이름" : ""));
		return null;
	}

	static boolean isLook(int slot) {
		return slot < Var.values().length && Var.values()[slot].isLook();
	}
}
