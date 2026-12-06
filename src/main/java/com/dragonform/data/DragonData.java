package com.dragonform.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Всё, что мод хранит об игроке.
 *
 * @param form      0 человек, 1 получеловек-полудракон, 2 дракон
 * @param element   0 огонь, 1 яд, 2 молния, 3 свет, 4 тьма
 * @param primary   основной цвет (RGB): чешуя, кости крыльев, хвост, основания рогов
 * @param secondary дополнительный цвет (RGB): пятна, перепонки, шипы, кончики рогов
 * @param eyes      цвет светящихся глаз (RGB)
 * @param size      множитель размера, 0.6 .. 1.5
 * @param horns     0 нет, 1 корона, 2 длинные изогнутые
 * @param wings     0 нет, 1 малые, 2 большие
 * @param tail      0 нет, 1 короткий, 2 длинный с шипами
 */
public record DragonData(int form, int element, int primary, int secondary, int eyes, float size,
                         int horns, int wings, int tail) {

    public static final float MIN_SIZE = 0.6f;
    public static final float MAX_SIZE = 1.5f;

    public static final DragonData DEFAULT = new DragonData(
            0, 0, Element.FIRE.primary, Element.FIRE.secondary, Element.FIRE.eyes, 1.0f, 1, 2, 2);

    public static final Codec<DragonData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("form", 0).forGetter(DragonData::form),
            Codec.INT.optionalFieldOf("element", 0).forGetter(DragonData::element),
            Codec.INT.optionalFieldOf("primary", Element.FIRE.primary).forGetter(DragonData::primary),
            Codec.INT.optionalFieldOf("secondary", Element.FIRE.secondary).forGetter(DragonData::secondary),
            Codec.INT.optionalFieldOf("eyes", Element.FIRE.eyes).forGetter(DragonData::eyes),
            Codec.FLOAT.optionalFieldOf("size", 1.0f).forGetter(DragonData::size),
            Codec.INT.optionalFieldOf("horns", 1).forGetter(DragonData::horns),
            Codec.INT.optionalFieldOf("wings", 2).forGetter(DragonData::wings),
            Codec.INT.optionalFieldOf("tail", 2).forGetter(DragonData::tail)
    ).apply(i, DragonData::new));

    public static final StreamCodec<ByteBuf, DragonData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public DragonData decode(ByteBuf buf) {
            return new DragonData(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readFloat(), buf.readInt(), buf.readInt(), buf.readInt()).sanitized();
        }

        @Override
        public void encode(ByteBuf buf, DragonData d) {
            buf.writeInt(d.form);
            buf.writeInt(d.element);
            buf.writeInt(d.primary);
            buf.writeInt(d.secondary);
            buf.writeInt(d.eyes);
            buf.writeFloat(d.size);
            buf.writeInt(d.horns);
            buf.writeInt(d.wings);
            buf.writeInt(d.tail);
        }
    };

    public Form formEnum() {
        return Form.byId(form);
    }

    public Element elementEnum() {
        return Element.byId(element);
    }

    public DragonData withForm(Form f) {
        return new DragonData(f.ordinal(), element, primary, secondary, eyes, size, horns, wings, tail);
    }

    /** Смена стихии сбрасывает цвета на стандартные для неё. */
    public DragonData withElement(Element e) {
        return new DragonData(form, e.ordinal(), e.primary, e.secondary, e.eyes, size, horns, wings, tail);
    }

    public DragonData withColors(int primary, int secondary) {
        return new DragonData(form, element, primary, secondary, eyes, size, horns, wings, tail);
    }

    public DragonData withPrimary(int rgb) {
        return withColors(rgb, secondary);
    }

    public DragonData withSecondary(int rgb) {
        return withColors(primary, rgb);
    }

    public DragonData withEyes(int rgb) {
        return new DragonData(form, element, primary, secondary, rgb, size, horns, wings, tail);
    }

    public DragonData withSize(float s) {
        return new DragonData(form, element, primary, secondary, eyes, s, horns, wings, tail);
    }

    public DragonData withHorns(int v) {
        return new DragonData(form, element, primary, secondary, eyes, size, v, wings, tail);
    }

    public DragonData withWings(int v) {
        return new DragonData(form, element, primary, secondary, eyes, size, horns, v, tail);
    }

    public DragonData withTail(int v) {
        return new DragonData(form, element, primary, secondary, eyes, size, horns, wings, v);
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
                Math.max(0, Math.min(2, horns)),
                Math.max(0, Math.min(2, wings)),
                Math.max(0, Math.min(2, tail)));
    }
}
