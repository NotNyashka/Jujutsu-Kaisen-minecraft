package com.cursedtech.ability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Characters {
    private static final Map<String, CharacterDef> BY_ID = new LinkedHashMap<>();

    public static final CharacterDef GOJO = add(new CharacterDef("gojo", 0x3FA9FF, 220, 1.8f, List.of(
        new Ability("blue", 28, 150, GojoTechniques::blue),
        new Ability("red", 34, 135, GojoTechniques::red),
        new Ability("purple", 96, 640, GojoTechniques::purple),
        new Ability("blink", 12, 38, GojoTechniques::blink),
        new Ability("void_domain", 145, 1800, GojoTechniques::domain)
    ), null));

    public static final CharacterDef SUKUNA = add(new CharacterDef("sukuna", 0xE0303A, 220, 1.3f, List.of(
        new Ability("dismantle", 17, 28, SukunaTechniques::dismantle),
        new Ability("cleave", 28, 95, SukunaTechniques::cleave),
        new Ability("fuga", 78, 420, SukunaTechniques::fuga),
        new Ability("world_slash", 108, 900, SukunaTechniques::worldSlash),
        new Ability("shrine", 160, 1800, SukunaTechniques::domain)
    ), SukunaTechniques::passive));

    public static final CharacterDef MEGUMI = add(new CharacterDef("megumi", 0x6B5BD6, 175, 1.4f, List.of(
        new Ability("divine_dogs", 36, 560, MegumiTechniques::divineDogs),
        new Ability("nue", 46, 480, MegumiTechniques::nue),
        new Ability("shadow_dive", 18, 110, MegumiTechniques::shadowDive),
        new Ability("garden", 130, 1800, MegumiTechniques::domain)
    ), null));

    public static final CharacterDef YUJI = add(new CharacterDef("yuji", 0xFF4D6D, 145, 1.65f, List.of(
        new Ability("black_flash", 24, 65, YujiTechniques::blackFlash),
        new Ability("divergent_fist", 17, 38, YujiTechniques::divergentFist),
        new Ability("dash", 12, 27, YujiTechniques::dash),
        new Ability("combo", 31, 100, YujiTechniques::combo)
    ), YujiTechniques::passive));

    public static final CharacterDef YUTA = add(new CharacterDef("yuta", YutaTechniques.COLOR, 240, 1.35f, List.of(
        new Ability("yuta_slash", 20, 50, YutaTechniques::slash),
        new Ability("rika_summon", 45, 600, YutaTechniques::summon),
        new Ability("rika_beam", 60, 360, YutaTechniques::beam),
        new Ability("reverse_heal", 35, 280, YutaTechniques::heal),
        new Ability("sword_domain", 115, 1800, YutaTechniques::domain)
    ), null));

    public static final List<CharacterDef> ALL = List.copyOf(BY_ID.values());

    private Characters() {}

    private static CharacterDef add(CharacterDef def) {
        BY_ID.put(def.id(), def);
        return def;
    }

    public static CharacterDef get(String id) {
        return BY_ID.get(id);
    }
}
