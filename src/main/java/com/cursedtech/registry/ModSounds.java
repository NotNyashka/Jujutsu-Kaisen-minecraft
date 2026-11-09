package com.cursedtech.registry;

import com.cursedtech.CursedTech;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Custom sounds, layered on top of vanilla ones. */
public final class ModSounds {
    public static final SoundEvent DOMAIN_OPEN = register("domain_open");
    public static final SoundEvent BARRIER_HIT = register("barrier_hit");
    public static final SoundEvent BARRIER_BREAK = register("barrier_break");
    public static final SoundEvent SHADOW = register("shadow");

    private ModSounds() {}

    private static SoundEvent register(String name) {
        Identifier id = CursedTech.id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void init() {}
}
