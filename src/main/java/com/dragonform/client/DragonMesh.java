package com.dragonform.client;

import com.dragonform.DragonFormMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Готовая 3D-модель дракона (упрощённая сетка из .glb) с программной анимацией.
 * Классы треугольников: 0 тело, 1 пятна, 2 шипы/перепонки, 3 когти, 4 глаза.
 * Суставы вершин: 0 тело, 1 шея и голова, 2 правое крыло, 3 левое крыло, 4 хвост, 5-8 лапы.
 */
public final class DragonMesh {
    public static final ResourceLocation FILE = DragonFormMod.id("dragon/dragon.bin");

    private static final float[][] FEET = {{0.0f, 0.167f}, {-0.199f, -0.004f}, {0.205f, -0.019f}, {0.0f, -0.148f}};
    private static final float HIP_Y = 0.27f;

    private static DragonMesh instance;
    private static boolean failed;

    private final int nq;
    private final float[] rest;
    private final float[] out;
    private final byte[] cls;
    private final byte[] joint;
    private final float[] wA;
    private final float[] wB;
    private final float[] jit;

    // поза
    public float neckPitch;
    public float neckYaw;
    public float wingFlap;
    public float wingElbow;
    public float wingSweep;
    public float tailAmp;
    public float tailPhase;
    public final float[] legSwing = new float[4];
    public final float[] legLift = new float[4];

    public static DragonMesh get() {
        if (instance == null && !failed) {
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(FILE)) {
                instance = new DragonMesh(in.readAllBytes());
            } catch (Exception e) {
                failed = true;
                DragonFormMod.LOGGER.error("Не удалось загрузить модель дракона", e);
            }
        }
        return instance;
    }

    private static float smooth(float t) {
        t = Mth.clamp(t, 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private DragonMesh(byte[] data) {
        ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
        nq = b.getInt();
        int nv = nq * 4;
        rest = new float[nv * 3];
        for (int i = 0; i < rest.length; i++) rest[i] = b.getFloat();
        cls = new byte[nq];
        b.get(cls);
        joint = new byte[nv];
        b.get(joint);
        out = new float[nv * 3];
        wA = new float[nv];
        wB = new float[nv];
        for (int v = 0; v < nv; v++) {
            float x = rest[v * 3];
            float y = rest[v * 3 + 1];
            float z = rest[v * 3 + 2];
            float ax = Math.abs(x);
            int j = joint[v];
            if (j == 1) {
                wA[v] = smooth((y - 0.40f) / 0.12f) * smooth((z + 0.01f) / 0.08f);
            } else if (j == 2 || j == 3) {
                wA[v] = smooth((ax - 0.17f) / 0.14f);
                wB[v] = smooth((ax - 0.33f) / 0.12f);
            } else if (j == 4) {
                wA[v] = smooth((-0.26f - z) / 0.2f);
            } else if (j >= 5) {
                float[] f = FEET[j - 5];
                float d = (float) Math.hypot(x - f[0], z - f[1]);
                wA[v] = smooth((HIP_Y - y) / 0.12f) * smooth((0.10f - d) / 0.05f);
            }
        }
        jit = new float[nq];
        for (int t = 0; t < nq; t++) {
            int h = t * 0x9E3779B1;
            h ^= h >>> 15;
            jit[t] = 0.9f + 0.1f * (((h * 0x85EBCA6B) >>> 8) & 0xFFFF) / 65535f;
        }
    }

    public void resetPose() {
        neckPitch = 0;
        neckYaw = 0;
        wingFlap = 0;
        wingElbow = 0;
        wingSweep = 0;
        tailAmp = 0;
        tailPhase = 0;
        for (int i = 0; i < 4; i++) {
            legSwing[i] = 0;
            legLift[i] = 0;
        }
    }

    /** Применяет текущую позу ко всем вершинам. */
    public void pose() {
        for (int v = 0; v < nq * 4; v++) {
            float x = rest[v * 3];
            float y = rest[v * 3 + 1];
            float z = rest[v * 3 + 2];
            int j = joint[v];
            float w = wA[v];
            if (w > 0f) {
                switch (j) {
                    case 1 -> {
                        float dy = y - 0.40f;
                        float dz = z - 0.01f;
                        float a = neckPitch * w;
                        float c = Mth.cos(a);
                        float s = Mth.sin(a);
                        y = 0.40f + dy * c - dz * s;
                        z = 0.01f + dy * s + dz * c;
                        float ay = neckYaw * w;
                        c = Mth.cos(ay);
                        s = Mth.sin(ay);
                        float dx = x + 0.02f;
                        dz = z - 0.01f;
                        x = -0.02f + dx * c + dz * s;
                        z = 0.01f - dx * s + dz * c;
                    }
                    case 2, 3 -> {
                        float side = j == 2 ? 1f : -1f;
                        float wb = wB[v];
                        if (wb > 0f) {
                            float a = wingElbow * wb * side;
                            float c = Mth.cos(a);
                            float s = Mth.sin(a);
                            float dx = x - 0.30f * side;
                            float dy = y - 0.55f;
                            x = 0.30f * side + dx * c - dy * s;
                            y = 0.55f + dx * s + dy * c;
                        }
                        float sw = wingSweep * side * w;
                        float c = Mth.cos(sw);
                        float s = Mth.sin(sw);
                        float dx = x - 0.12f * side;
                        float dz = z + 0.13f;
                        x = 0.12f * side + dx * c + dz * s;
                        z = -0.13f - dx * s + dz * c;
                        float a = wingFlap * side * w;
                        c = Mth.cos(a);
                        s = Mth.sin(a);
                        dx = x - 0.12f * side;
                        float dy = y - 0.42f;
                        x = 0.12f * side + dx * c - dy * s;
                        y = 0.42f + dx * s + dy * c;
                    }
                    case 4 -> {
                        float a = tailAmp * w * Mth.sin(tailPhase - z * 9f);
                        float c = Mth.cos(a);
                        float s = Mth.sin(a);
                        float dz = z + 0.24f;
                        float dx = x;
                        x = dx * c + dz * s;
                        z = -0.24f - dx * s + dz * c;
                    }
                    default -> {
                        int k = j - 5;
                        float a = legSwing[k] * w;
                        float c = Mth.cos(a);
                        float s = Mth.sin(a);
                        float dy = y - HIP_Y;
                        float dz = z - FEET[k][1];
                        y = HIP_Y + dy * c - dz * s + legLift[k] * w;
                        z = FEET[k][1] + dy * s + dz * c;
                    }
                }
            }
            out[v * 3] = x;
            out[v * 3 + 1] = y;
            out[v * 3 + 2] = z;
        }
    }

    /** Рисует модель одним проходом: обычные части или (glowPass) светящиеся глаза. */
    public void render(PoseStack ps, VertexConsumer vc, boolean glowPass, int light,
                       int body, int patch, int accent, int claw, int eye) {
        PoseStack.Pose pose = ps.last();
        int[] base = {body, patch, accent, claw, eye};
        for (int t = 0; t < nq; t++) {
            int c = cls[t];
            if ((c == 4) != glowPass) continue;
            int o = t * 12;
            float ux = out[o + 3] - out[o], uy = out[o + 4] - out[o + 1], uz = out[o + 5] - out[o + 2];
            float vx = out[o + 6] - out[o], vy = out[o + 7] - out[o + 1], vz = out[o + 8] - out[o + 2];
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
            if (len < 1e-9f) continue;
            nx /= len;
            ny /= len;
            nz /= len;
            int col = base[c];
            float k = c == 4 ? 1f : jit[t];
            int r = Math.min(255, (int) (((col >> 16) & 0xFF) * k));
            int g = Math.min(255, (int) (((col >> 8) & 0xFF) * k));
            int bl = Math.min(255, (int) ((col & 0xFF) * k));
            int lt = c == 4 ? 0xF000F0 : light;
            for (int i = 0; i < 4; i++) {
                vc.addVertex(pose, out[o + i * 3], out[o + i * 3 + 1], out[o + i * 3 + 2])
                        .setColor(r, g, bl, 255).setUv(0.5f, 0.5f)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lt).setNormal(pose, nx, ny, nz);
            }
        }
    }
}
