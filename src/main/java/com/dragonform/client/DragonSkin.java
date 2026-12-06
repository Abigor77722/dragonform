package com.dragonform.client;

import com.dragonform.DragonFormMod;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Запекает цвет тела и пятен в одну текстуру, чтобы пятна было видно в любых условиях (в том числе с шейдерами). */
public final class DragonSkin {
    private static final Map<Long, ResourceLocation> CACHE = new HashMap<>();
    private static NativeImage shade;
    private static NativeImage mask;

    private DragonSkin() {}

    public static ResourceLocation get(int primary, int secondary) {
        long key = ((long) (primary & 0xFFFFFF) << 24) | (secondary & 0xFFFFFF);
        ResourceLocation loc = CACHE.get(key);
        if (loc != null) return loc;
        if (CACHE.size() >= 24) {
            for (ResourceLocation old : CACHE.values()) Minecraft.getInstance().getTextureManager().release(old);
            CACHE.clear();
        }
        try {
            if (shade == null) {
                shade = load(DragonBody.SCALES);
                mask = load(DragonBody.PATCHES);
            }
            int w = shade.getWidth();
            int h = shade.getHeight();
            NativeImage out = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    float sh = (shade.getPixelRGBA(x, y) & 0xFF) / 255f;
                    boolean patch = ((mask.getPixelRGBA(x, y) >>> 24) & 0xFF) > 127;
                    int c = patch ? secondary : primary;
                    int r = Math.min(255, Math.round(((c >> 16) & 0xFF) * sh));
                    int g = Math.min(255, Math.round(((c >> 8) & 0xFF) * sh));
                    int b = Math.min(255, Math.round((c & 0xFF) * sh));
                    out.setPixelRGBA(x, y, 0xFF000000 | (b << 16) | (g << 8) | r);
                }
            }
            loc = DragonFormMod.id("dynamic/dragon_" + Long.toHexString(key));
            Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(out));
            CACHE.put(key, loc);
            return loc;
        } catch (Exception e) {
            return DragonBody.SCALES;
        }
    }

    private static NativeImage load(ResourceLocation id) throws Exception {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(id)) {
            return NativeImage.read(in);
        }
    }
}
