package com.cursedtech.net;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.network.ServerPlayerEntity;

/** Sends a body animation (PlayerAnimator) to the player and everyone who can see them. */
public final class PlayerAnim {
    private PlayerAnim() {}

    public static void play(ServerPlayerEntity player, String anim) {
        AnimPayload payload = new AnimPayload(player.getId(), anim);
        if (ServerPlayNetworking.canSend(player, AnimPayload.ID)) ServerPlayNetworking.send(player, payload);
        for (ServerPlayerEntity other : PlayerLookup.tracking(player)) {
            if (other != player && ServerPlayNetworking.canSend(other, AnimPayload.ID)) ServerPlayNetworking.send(other, payload);
        }
    }
}
