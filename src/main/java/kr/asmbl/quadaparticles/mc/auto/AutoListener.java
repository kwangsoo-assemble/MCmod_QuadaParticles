/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.auto;

import java.util.Map;
import java.util.TreeMap;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.AutoBook;
import kr.asmbl.quadaparticles.core.spec.AutoRule;
import kr.asmbl.quadaparticles.mc.reg.PackFiles;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/** 팩을 읽을 때마다 {@code assets/<이름공간>/quadaparticles/auto/*.json} 을 읽어 {@link AutoSpawner} 에 넘긴다. */
public final class AutoListener extends SimplePreparableReloadListener<AutoListener.Loaded> {
	private static final FileToIdConverter FILES = FileToIdConverter.json("quadaparticles/auto");

	private final AutoSpawner spawner;
	private Map<String, AutoRule> active = Map.of();

	record Loaded(Map<String, AutoRule> rules, PackFiles files) {
	}

	public AutoListener(AutoSpawner spawner) {
		this.spawner = spawner;
	}

	@Override
	protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
		PackFiles files = PackFiles.read(manager, FILES);
		AutoBook book = AutoBook.read(files.texts());
		files.blame(book.problems());
		return new Loaded(book.rules(), files);
	}

	@Override
	protected void apply(Loaded loaded, ResourceManager manager, ProfilerFiller profiler) {
		Map<String, AutoRule> next = new TreeMap<>(loaded.rules());
		for (Identifier id : loaded.files().broken()) {
			AutoRule old = this.active.get(id.toString());
			if (old != null) {
				next.put(id.toString(), old);
			}
		}
		this.active = next;
		this.spawner.use(next);
		QuadaParticles.LOGGER.info("저절로 나오기 규칙 {}개 - 틀린 파일 {}", next.size(), loaded.files().broken().size());
	}
}
