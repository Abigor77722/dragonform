package com.dragonform.network;

import com.dragonform.DragonFormMod;
import com.dragonform.data.DragonData;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class Payloads {
    private Payloads() {}

    /** Клиент → сервер. id: 0 сменить форму, 1 основная способность, 2 особая способность. */
    public record Action(int id) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Action> TYPE =
                new CustomPacketPayload.Type<>(DragonFormMod.id("action"));
        public static final StreamCodec<ByteBuf, Action> CODEC =
                ByteBufCodecs.VAR_INT.map(Action::new, Action::id);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Клиент → сервер. Новая кастомизация из экрана настройки. */
    public record Customize(DragonData data) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Customize> TYPE =
                new CustomPacketPayload.Type<>(DragonFormMod.id("customize"));
        public static final StreamCodec<ByteBuf, Customize> CODEC =
                DragonData.STREAM_CODEC.map(Customize::new, Customize::data);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Сервер → клиенты. Данные игрока с данным id сущности. */
    public record Sync(int entityId, DragonData data) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Sync> TYPE =
                new CustomPacketPayload.Type<>(DragonFormMod.id("sync"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sync::entityId,
                DragonData.STREAM_CODEC, Sync::data,
                Sync::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Сервер → клиенты. Визуальные эффекты щупалец. kind: 1 захват цели (arg = id цели или -1 конец), 2 хлёст. */
    public record Fx(int playerId, int kind, int arg) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<Fx> TYPE =
                new CustomPacketPayload.Type<>(DragonFormMod.id("fx"));
        public static final StreamCodec<ByteBuf, Fx> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Fx::playerId,
                ByteBufCodecs.VAR_INT, Fx::kind,
                ByteBufCodecs.INT, Fx::arg,
                Fx::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
