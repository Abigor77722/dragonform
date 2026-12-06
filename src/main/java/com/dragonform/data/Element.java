package com.dragonform.data;

/** Стихия и её стандартная палитра: основной цвет тела, цвет пятен/перепонок и цвет глаз. */
public enum Element {
    FIRE("fire", 0x2B2833, 0xB3122E, 0xC040FF),
    POISON("poison", 0x1F2B22, 0x4FC230, 0xB6FF3C),
    LIGHTNING("lightning", 0x22242E, 0xF2DC3A, 0x6AD0FF),
    LIGHT("light", 0xE8E4D8, 0xE8B730, 0xFFFFFF),
    DARKNESS("darkness", 0x1A1426, 0x7B2FD6, 0xFF3060);

    public final String id;
    public final int primary;
    public final int secondary;
    public final int eyes;

    Element(String id, int primary, int secondary, int eyes) {
        this.id = id;
        this.primary = primary;
        this.secondary = secondary;
        this.eyes = eyes;
    }

    public static Element byId(int id) {
        return values()[Math.floorMod(id, values().length)];
    }

    public Element next() {
        return byId(ordinal() + 1);
    }
}
