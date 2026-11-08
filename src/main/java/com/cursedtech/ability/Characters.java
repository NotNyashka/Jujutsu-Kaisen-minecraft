package com.cursedtech.ability;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Characters {
    private static final Map<String, CharacterDef> BY_ID = new LinkedHashMap<>();

    public static final CharacterDef GOJO = add(new CharacterDef("gojo", 0x3FA9FF, 150, 1.5f, List.of(
        new Ability("blue", 25, 160, GojoTechniques::blue),
        new Ability("red", 30, 140, GojoTechniques::red),
        new Ability("purple", 70, 600, GojoTechniques::purple),
        new Ability("blink", 10, 40, GojoTechniques::blink),
        new Ability("void_domain", 100, 1800, GojoTechniques::domain)
    ), null));

    public static final CharacterDef SUKUNA = add(new CharacterDef("sukuna", 0xE0303A, 150, 1.0f, List.of(
        new Ability("dismantle", 15, 30, SukunaTechniques::dismantle),
        new Ability("cleave", 25, 100, SukunaTechniques::cleave),
        new Ability("fuga", 60, 400, SukunaTechniques::fuga),
        new Ability("world_slash", 80, 900, SukunaTechniques::worldSlash),
        new Ability("shrine", 120, 1800, SukunaTechniques::domain)
    ), SukunaTechniques::passive));

    public static final CharacterDef MEGUMI = add(new CharacterDef("megumi", 0x6B5BD6, 120, 1.1f, List.of(
        new Ability("divine_dogs", 30, 600, MegumiTechniques::divineDogs),
        new Ability("nue", 35, 500, MegumiTechniques::nue),
        new Ability("shadow_dive", 15, 60, MegumiTechniques::shadowDive),
        new Ability("garden", 100, 1800, MegumiTechniques::domain)
    ), null));

    public static final CharacterDef YUJI = add(new CharacterDef("yuji", 0xFF4D6D, 100, 1.3f, List.of(
        new Ability("black_flash", 20, 60, YujiTechniques::blackFlash),
        new Ability("divergent_fist", 15, 40, YujiTechniques::divergentFist),
        new Ability("dash", 10, 30, YujiTechniques::dash),
        new Ability("combo", 25, 100, YujiTechniques::combo)
    ), YujiTechniques::passive));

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
