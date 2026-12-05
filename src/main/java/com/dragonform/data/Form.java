package com.dragonform.data;

public enum Form {
    HUMAN, HYBRID, DRAGON;

    public static Form byId(int id) {
        return values()[Math.floorMod(id, values().length)];
    }

    public Form next() {
        return byId(ordinal() + 1);
    }
}
