/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.reg;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.asmbl.quadaparticles.QuadaParticles;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * 켜진 팩 모두에서 모은 JSON 글.
 *
 * @param texts  «이름공간:이름» → 글
 * @param places 이름 → 어느 팩의 어느 파일인가
 * @param broken 못 읽은 이름 — 틀린 것을 {@link #blame} 이 더한다
 */
public record PackFiles(Map<String, String> texts, Map<String, String> places, Set<Identifier> broken) {
	public static PackFiles read(ResourceManager manager, FileToIdConverter files) {
		PackFiles out = new PackFiles(new HashMap<>(), new HashMap<>(), new HashSet<>());
		for (Map.Entry<Identifier, Resource> file : files.listMatchingResources(manager).entrySet()) {
			Identifier id = files.fileToId(file.getKey());
			String place = file.getKey() + " (" + file.getValue().sourcePackId() + ")";
			out.places.put(id.toString(), place);
			try (Reader reader = file.getValue().openAsReader()) {
				out.texts.put(id.toString(), reader.readAllAsString());
			} catch (IOException e) {
				out.broken.add(id);
				QuadaParticles.LOGGER.error("{}: 파일을 읽지 못했다", place, e);
			}
		}
		return out;
	}

	/** 틀린 파일을 로그에 적는다 */
	public void blame(Map<String, List<String>> problems) {
		problems.forEach((name, lines) -> {
			this.broken.add(Identifier.parse(name));
			QuadaParticles.LOGGER.error("{} 이 틀렸다 - 앞서 읽은 것이 있으면 그것을 이어 쓴다\n  {}", this.places.get(name), String.join("\n  ", lines));
		});
	}
}
