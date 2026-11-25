package com.cursedtech.test;

import com.cursedtech.ability.Characters;
import com.cursedtech.ability.YutaTechniques;
import com.cursedtech.entity.RikaEntity;
import com.cursedtech.registry.ModAttachments;
import com.cursedtech.state.PlayerStates;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

public final class YutaTests implements FabricGameTest {
    private static ServerPlayerEntity yuta(TestContext context) {
        ServerPlayerEntity player = FakePlayer.get(context.getWorld());
        YutaTechniques.dismiss(player);
        player.setAttached(ModAttachments.CHARACTER, Characters.YUTA.id());
        Vec3d pos = context.getAbsolute(new Vec3d(4.5, 1, 1.5));
        player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_rika_replacement")
    public void replacesRikaAndRemovesItAfterCharacterChange(TestContext context) {
        ServerPlayerEntity player = yuta(context);
        context.assertTrue(YutaTechniques.summon(player, PlayerStates.get(player)), "Rika failed to spawn");
        RikaEntity first = YutaTechniques.activeRika(player);
        context.assertTrue(first != null && !first.shouldSave(), "Rika should be an active transient summon");
        context.assertTrue(YutaTechniques.summon(player, PlayerStates.get(player)), "Rika failed to respawn");
        RikaEntity second = YutaTechniques.activeRika(player);
        context.assertTrue(first.isRemoved() && second != null && second != first, "Replacing Rika left the old summon alive");
        player.setAttached(ModAttachments.CHARACTER, Characters.YUJI.id());
        context.waitAndRun(4, () -> {
            context.assertTrue(second.isRemoved() && YutaTechniques.activeRika(player) == null,
                "Rika is still active after its owner changed character");
            context.complete();
        });
    }

    @GameTest(templateName = EMPTY_STRUCTURE, batchId = "cursedtech_yuta_katana")
    public void chargedKatanaHitsAlongTheAimButMissesOutsideItsWidth(TestContext context) {
        ServerPlayerEntity player = yuta(context);
        PigEntity target = context.spawnEntity(EntityType.PIG, new BlockPos(4, 1, 5));
        PigEntity outside = context.spawnEntity(EntityType.PIG, new BlockPos(7, 1, 5));
        YutaTechniques.chargedKatana(player);
        context.assertTrue(target.getHealth() < target.getMaxHealth(), "Target on the aim took no damage");
        context.assertTrue(outside.getHealth() == outside.getMaxHealth(), "Target outside the slash was hit");
        context.complete();
    }
}
