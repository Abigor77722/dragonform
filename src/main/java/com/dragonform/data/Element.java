package com.dragonform.data;

public enum Element {
    FIRE("fire", 0xE8501A, 0xFFC247),
    POISON("poison", 0x4FC230, 0x1E3F14),
    LIGHTNING("lightning", 0xF2DC3A, 0x2E5BE0),
    LIGHT("light", 0xFFF1A8, 0xF0B429),
    DARKNESS("darkness", 0x3A2A6B, 0x9B30FF);

    public final String id;
    public final int primary;
    public final int secondary;

    Element(String id, int primary, int secondary) {
        this.id = id;
        this.primary = primary;
        this.secondary = secondary;
    }

    public static Element byId(int id) {
        return values()[Math.floorMod(id, values().length)];
    }

    public Element next() {
        return byId(ordinal() + 1);
    }
}
