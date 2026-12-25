/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */
package kr.asmbl.quadaparticles.mc.stats;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.network.chat.Component;

/** {@code /qparticles stats} — 친 사람의 채팅에만 한 번 적는다. */
public final class StatsCommand {
	private StatsCommand() {
	}

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(ClientCommands.literal("qparticles").then(ClientCommands.literal("stats").executes(context -> {
			FabricClientCommandSource source = context.getSource();
			Census.start(lines -> lines.forEach(line -> source.sendFeedback(Component.literal(line))));
			return 1;
		})));
	}
}
