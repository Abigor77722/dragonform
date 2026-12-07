package com.dragonform.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Всё, что мод хранит об игроке (класс исторически называется DragonData).
 *
 * @param form      0 человек, 1 симбиот
 * @param element   номер палитры
 * @param primary   цвет тела (RGB)
 * @param secondary цвет кончиков щупалец и жил (RGB)
 * @param eyes      цвет светящихся глаз (RGB)
 * @param size      множитель размера, 0.6 .. 1.5
 * @param tentacles 0 четыре щупальца, 1 шесть, 2 восемь
 */
public record DragonData(int form, int element, int primary, int secondary, int eyes, float size, int tentacles) {

    public static final float MIN_SIZE = 0.6f;
    public static final float MAX_SIZE = 1.5f;

    public static final DragonData DEFAULT = new DragonData(
            0, 0, Element.SHADOW.primary, Element.SHADOW.secondary, Element.SHADOW.eyes, 1.0f, 1);

    public static final Codec<DragonData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("form", 0).forGetter(DragonData::form),
            Codec.INT.optionalFieldOf("element", 0).forGetter(DragonData::element),
            Codec.INT.optionalFieldOf("primary", Element.SHADOW.primary).forGetter(DragonData::primary),
            Codec.INT.optionalFieldOf("secondary", Element.SHADOW.secondary).forGetter(DragonData::secondary),
            Codec.INT.optionalFieldOf("eyes", Element.SHADOW.eyes).forGetter(DragonData::eyes),
            Codec.FLOAT.optionalFieldOf("size", 1.0f).forGetter(DragonData::size),
            Codec.INT.optionalFieldOf("tentacles", 1).forGetter(DragonData::tentacles)
    ).apply(i, DragonData::new));

    public static final StreamCodec<ByteBuf, DragonData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public DragonData decode(ByteBuf buf) {
            return new DragonData(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readFloat(), buf.readInt()).sanitized();
        }

        @Override
        public void encode(ByteBuf buf, DragonData d) {
            buf.writeInt(d.form);
            buf.writeInt(d.element);
            buf.writeInt(d.primary);
            buf.writeInt(d.secondary);
            buf.writeInt(d.eyes);
            buf.writeFloat(d.size);
            buf.writeInt(d.tentacles);
        }
    };

    public Form formEnum() {
        return Form.byId(form);
    }

    public Element elementEnum() {
        return Element.byId(element);
    }

    /** Число щупалец: 4, 6 или 8. */
    public int tentacleCount() {
        return 4 + 2 * Math.max(0, Math.min(2, tentacles));
    }

    public DragonData withForm(Form f) {
        return new DragonData(f.ordinal(), element, primary, secondary, eyes, size, tentacles);
    }

    /** Смена палитры сбрасывает цвета на стандартные для неё. */
    public DragonData withElement(Element e) {
        return new DragonData(form, e.ordinal(), e.primary, e.secondary, e.eyes, size, tentacles);
    }

    public DragonData withColors(int primary, int secondary) {
        return new DragonData(form, element, primary, secondary, eyes, size, tentacles);
    }

    public DragonData withPrimary(int rgb) {
        return withColors(rgb, secondary);
    }

    public DragonData withSecondary(int rgb) {
        return withColors(primary, rgb);
    }

    public DragonData withEyes(int rgb) {
        return new DragonData(form, element, primary, secondary, rgb, size, tentacles);
    }

    public DragonData withSize(float s) {
        return new DragonData(form, element, primary, secondary, eyes, s, tentacles);
    }

    public DragonData withTentacles(int v) {
        return new DragonData(form, element, primary, secondary, eyes, size, v);
    }

    /** Любые данные от клиента проходят через эту проверку. */
    public DragonData sanitized() {
        float s = Float.isNaN(size) ? 1.0f : Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
        return new DragonData(
                Math.floorMod(form, Form.values().length),
                Math.floorMod(element, Element.values().length),
                primary & 0xFFFFFF,
                secondary & 0xFFFFFF,
                eyes & 0xFFFFFF,
                s,
                Math.max(0, Math.min(2, tentacles)));
    }
}
