package com.dragonform.data;

/** Готовые палитры: цвет тела, цвет щупалец-кончиков и жил, цвет глаз. */
public enum Element {
    SHADOW("shadow", 0x0B0B10, 0x3A3A4A, 0xFFFFFF),
    TOXIC("toxic", 0x0A120C, 0x39B54A, 0xB6FF3C),
    CRIMSON("crimson", 0x120708, 0xA0162A, 0xFF3030),
    VOID("void", 0x0D0A18, 0x6A38C8, 0xC040FF),
    FROST("frost", 0x0A1018, 0x2A7AB0, 0x80E0FF);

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
