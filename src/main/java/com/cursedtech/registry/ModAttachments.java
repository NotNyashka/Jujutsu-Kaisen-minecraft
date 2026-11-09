package com.cursedtech.registry;

import com.cursedtech.CursedTech;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

@SuppressWarnings("UnstableApiUsage")
public final class ModAttachments {
    public static final AttachmentType<String> CHARACTER = AttachmentRegistry.<String>builder()
        .persistent(Codec.STRING)
        .copyOnDeath()
        .buildAndRegister(CursedTech.id("character"));

    private ModAttachments() {}

    public static void init() {}
}
