package com.cursedtech;

import com.cursedtech.net.OpenSelectPayload;
import com.cursedtech.registry.ModAttachments;
import com.cursedtech.state.PlayerState;
import com.cursedtech.state.PlayerStates;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

public final class ModCommands {
    private ModCommands() {}

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
            CommandManager.literal("cursed")
                .then(CommandManager.literal("select").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    ServerPlayNetworking.send(p, new OpenSelectPayload(false));
                    return 1;
                }))
                .then(CommandManager.literal("reset")
                    .requires(src -> src.hasPermissionLevel(2))
                    .executes(ctx -> reset(ctx.getSource().getPlayerOrThrow()))
                    .then(CommandManager.argument("player", EntityArgumentType.player())
                        .executes(ctx -> reset(EntityArgumentType.getPlayer(ctx, "player")))))
                .then(CommandManager.literal("refill")
                    .requires(src -> src.hasPermissionLevel(2))
                    .executes(ctx -> {
                        ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                        PlayerState st = PlayerStates.get(p);
                        st.energy = 100000;
                        java.util.Arrays.fill(st.cooldowns, 0);
                        PlayerStates.sync(p);
                        p.sendMessage(Text.translatable("msg.cursedtech.refill"), true);
                        return 1;
                    }))
        ));
    }

    private static int reset(ServerPlayerEntity p) {
        p.removeAttached(ModAttachments.CHARACTER);
        PlayerStates.get(p).reset(0);
        PlayerStates.sync(p);
        ServerPlayNetworking.send(p, new OpenSelectPayload(true));
        return 1;
    }
}
