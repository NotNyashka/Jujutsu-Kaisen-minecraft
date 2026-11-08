package com.cursedtech.ability;

/** A technique: id is used for lang keys and icon texture. */
public record Ability(String id, int cost, int cooldown, Caster caster) {
}
