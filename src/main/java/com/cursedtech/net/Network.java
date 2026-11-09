package com.cursedtech.net;

import com.cursedtech.state.PlayerStates;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class Network {
    private Network() {}

    public static void init() {
        PayloadTypeRegistry.playS2C().register(SyncPayload.ID, SyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(FxPayload.ID, FxPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(AnimPayload.ID, AnimPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenSelectPayload.ID, OpenSelectPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(DomainStatePayload.ID, DomainStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CastPayload.ID, CastPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SelectCharacterPayload.ID, SelectCharacterPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(CastPayload.ID,
            (payload, context) -> context.server().execute(() -> PlayerStates.cast(context.player(), payload.index())));
        ServerPlayNetworking.registerGlobalReceiver(SelectCharacterPayload.ID,
            (payload, context) -> context.server().execute(() -> PlayerStates.select(context.player(), payload.character())));
    }
}
