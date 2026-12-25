/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.auto;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import kr.asmbl.quadaparticles.QuadaParticles;
import kr.asmbl.quadaparticles.core.spec.AutoRule;
import kr.asmbl.quadaparticles.mc.part.QuadaKind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.arguments.blocks.BlockPredicateArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;

/** 규칙에 적힌 이름을 지금 월드의 것에 이은 것. 이름과 태그는 서버마다 다르다 — 바뀌면 새로 만든다. */
final class Sources {
	private static final String TAG = "#";

	/** @param fits 이 규칙이 말하는 것인가 */
	record Source<T>(AutoRule rule, ParticleOptions particle, Predicate<T> fits) {
	}

	private final ClientLevel level;
	private final List<Source<BlockInWorld>> blocks = new ArrayList<>();
	final List<Source<ItemStack>> items = new ArrayList<>();
	final List<Source<Holder<EntityType<?>>>> entities = new ArrayList<>();
	final List<Source<Holder<Biome>>> airs = new ArrayList<>();
	/** 뽑힌 적 있는 블록 상태 → 거기서 나오는 것 */
	private final Map<BlockState, List<Source<BlockInWorld>>> known = new IdentityHashMap<>();

	Sources(ClientLevel level, Map<String, AutoRule> rules) {
		this.level = level;
		rules.forEach((name, rule) -> {
			try {
				add(rule, QuadaKind.parse(rule.particle(), level));
			} catch (CommandSyntaxException | RuntimeException e) {
				QuadaParticles.LOGGER.warn("저절로 나오기 {} 를 여기서는 못 쓴다: {}", name, e.getMessage());
			}
		});
	}

	private void add(AutoRule rule, ParticleOptions particle) throws CommandSyntaxException {
		String what = rule.what();
		switch (rule.from()) {
			case BLOCK -> this.blocks.add(new Source<>(rule, particle, block(what)));
			case ITEM -> this.items.add(new Source<>(rule, particle, item(what)));
			case ENTITY -> this.entities.add(new Source<>(rule, particle, named(Registries.ENTITY_TYPE, what)::contains));
			case BIOME -> this.airs.add(new Source<>(rule, particle, what.isEmpty() ? any -> true : named(Registries.BIOME, what)::contains));
		}
	}

	/** «이름[상태=값]» · «#태그[상태=값]» — 명령의 블록 조건과 같은 꼴이다 */
	private Predicate<BlockInWorld> block(String what) throws CommandSyntaxException {
		if (what.contains("{")) {
			throw new IllegalArgumentException("블록 엔티티의 값({ })은 볼 수 없다 - " + what);
		}
		StringReader reader = new StringReader(what);
		BlockPredicateArgument.Result found = BlockPredicateArgument.parse(this.level.registryAccess().lookupOrThrow(Registries.BLOCK), reader);
		if (reader.canRead()) {
			throw new IllegalArgumentException("블록 이름 뒤에 모르는 글이 있다 - " + reader.getRemaining());
		}
		return found;
	}

	/** 이름은 보이는 모델의 것으로 본다 — 콘텐츠 아이템은 종이에 모델만 씌운 것이다. 안 씌웠으면 아이템 이름과 같다 */
	private Predicate<ItemStack> item(String what) {
		if (what.startsWith(TAG)) {
			HolderSet<Item> tag = named(Registries.ITEM, what);
			return stack -> tag.contains(stack.typeHolder());
		}
		Identifier model = Identifier.parse(what);
		return stack -> model.equals(stack.get(DataComponents.ITEM_MODEL));
	}

	private <T> HolderSet<T> named(ResourceKey<Registry<T>> registry, String what) {
		HolderGetter<T> all = this.level.registryAccess().lookupOrThrow(registry);
		if (what.startsWith(TAG)) {
			return all.get(TagKey.create(registry, Identifier.parse(what.substring(TAG.length()))))
					.orElseThrow(() -> new IllegalArgumentException("없는 태그다 - " + what));
		}
		return HolderSet.direct(all.get(ResourceKey.create(registry, Identifier.parse(what)))
				.orElseThrow(() -> new IllegalArgumentException("없는 이름이다 - " + what)));
	}

	ClientLevel level() {
		return this.level;
	}

	boolean hasPlaces() {
		return !this.blocks.isEmpty() || !this.airs.isEmpty();
	}

	boolean hasBodies() {
		return !this.items.isEmpty() || !this.entities.isEmpty();
	}

	List<Source<BlockInWorld>> of(BlockState state, BlockPos pos) {
		return this.known.computeIfAbsent(state, key -> {
			BlockInWorld block = new BlockInWorld(this.level, pos, false);
			return this.blocks.stream().filter(source -> source.fits().test(block)).toList();
		});
	}
}
