package com.dragonform.client;

import com.dragonform.ModAttachments;
import com.dragonform.data.DragonData;
import com.dragonform.data.Element;
import com.dragonform.data.Form;
import com.dragonform.network.Payloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;
import java.util.function.DoubleConsumer;

/** Экран настройки дракона (клавиша K). Изменения применяются сразу, как только отпущена кнопка или ползунок. */
public class CustomizeScreen extends Screen {
    private static final int[] EYE_COLORS = {
            0xC040FF, 0xFF3030, 0xFFD030, 0x40FF60, 0x40D0FF, 0xFFFFFF, 0xFF8030, 0xFF60C0
    };

    private DragonData data;

    public CustomizeScreen() {
        super(Component.translatable("gui.dragonform.title"));
        this.data = Minecraft.getInstance().player.getData(ModAttachments.DRAGON);
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int left = cx - 155;
        int right = cx + 5;
        int w = 150;
        int y = 28;

        // Форма и стихия
        addRenderableWidget(Button.builder(formLabel(), b -> {
            data = data.withForm(Form.byId(data.form() + 1));
            b.setMessage(formLabel());
            send();
        }).bounds(left, y, w, 20).build());
        addRenderableWidget(Button.builder(elementLabel(), b -> {
            data = data.withElement(Element.byId(data.element() + 1));
            send();
            rebuildWidgets();
        }).bounds(right, y, w, 20).build());

        // Рога и крылья
        y += 22;
        addRenderableWidget(Button.builder(styleLabel("horns", data.horns()), b -> {
            data = data.withHorns((data.horns() + 1) % 3);
            b.setMessage(styleLabel("horns", data.horns()));
            send();
        }).bounds(left, y, w, 20).build());
        addRenderableWidget(Button.builder(styleLabel("wings", data.wings()), b -> {
            data = data.withWings((data.wings() + 1) % 3);
            b.setMessage(styleLabel("wings", data.wings()));
            send();
        }).bounds(right, y, w, 20).build());

        // Хвост и размер
        y += 22;
        addRenderableWidget(Button.builder(styleLabel("tail", data.tail()), b -> {
            data = data.withTail((data.tail() + 1) % 3);
            b.setMessage(styleLabel("tail", data.tail()));
            send();
        }).bounds(left, y, w, 20).build());
        addRenderableWidget(new RangeSlider(right, y, w, 20, Component.translatable("gui.dragonform.size"),
                DragonData.MIN_SIZE, DragonData.MAX_SIZE, data.size(), false,
                v -> data = data.withSize((float) v), this::send));

        // Цвета: слева основной (тело), справа дополнительный (пятна, перепонки)
        y += 28;
        String[] channels = {"R", "G", "B"};
        int[] shifts = {16, 8, 0};
        for (int i = 0; i < 3; i++) {
            final int shift = shifts[i];
            addRenderableWidget(new RangeSlider(left, y, w, 20,
                    Component.translatable("gui.dragonform.primary", channels[i]), 0, 255,
                    (data.primary() >> shift) & 0xFF, true,
                    v -> data = data.withPrimary(setChannel(data.primary(), shift, (int) Math.round(v))), this::send));
            addRenderableWidget(new RangeSlider(right, y, w, 20,
                    Component.translatable("gui.dragonform.secondary", channels[i]), 0, 255,
                    (data.secondary() >> shift) & 0xFF, true,
                    v -> data = data.withSecondary(setChannel(data.secondary(), shift, (int) Math.round(v))), this::send));
            y += 22;
        }

        // Цвет глаз и сброс цветов
        y += 6;
        addRenderableWidget(Button.builder(eyesLabel(), b -> {
            data = data.withEyes(nextEyeColor(data.eyes()));
            b.setMessage(eyesLabel());
            send();
        }).bounds(left, y, w, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.dragonform.reset"), b -> {
            Element e = data.elementEnum();
            data = data.withColors(e.primary, e.secondary).withEyes(e.eyes);
            send();
            rebuildWidgets();
        }).bounds(right, y, w, 20).build());

        // Выход
        y += 22;
        addRenderableWidget(Button.builder(Component.translatable("gui.dragonform.done"), b -> onClose())
                .bounds(left, y, w * 2 + 10, 20).build());
    }

    private Component formLabel() {
        return Component.translatable("gui.dragonform.form",
                Component.translatable("form.dragonform." + data.formEnum().name().toLowerCase(Locale.ROOT)));
    }

    private Component elementLabel() {
        return Component.translatable("gui.dragonform.element",
                Component.translatable("element.dragonform." + data.elementEnum().id));
    }

    private Component eyesLabel() {
        int color = data.eyes();
        return Component.translatable("gui.dragonform.eyes").withStyle(s -> s.withColor(color));
    }

    private static Component styleLabel(String part, int style) {
        return Component.translatable("gui.dragonform." + part, Component.translatable("style.dragonform." + style));
    }

    private static int nextEyeColor(int current) {
        for (int i = 0; i < EYE_COLORS.length; i++) {
            if (EYE_COLORS[i] == (current & 0xFFFFFF)) {
                return EYE_COLORS[(i + 1) % EYE_COLORS.length];
            }
        }
        return EYE_COLORS[0];
    }

    private static int setChannel(int rgb, int shift, int value) {
        int v = Math.max(0, Math.min(255, value));
        return (rgb & ~(0xFF << shift)) | (v << shift);
    }

    private void send() {
        PacketDistributor.sendToServer(new Payloads.Customize(data));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);
        g.fill(this.width / 2 - 155, 8, this.width / 2 - 139, 24, 0xFF000000 | data.primary());
        g.fill(this.width / 2 + 139, 8, this.width / 2 + 155, 24, 0xFF000000 | data.secondary());
        g.drawCenteredString(this.font, Component.translatable("gui.dragonform.hint"),
                this.width / 2, this.height - 14, 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static final class RangeSlider extends AbstractSliderButton {
        private final Component label;
        private final double min;
        private final double max;
        private final boolean integer;
        private final DoubleConsumer setter;
        private final Runnable done;

        RangeSlider(int x, int y, int w, int h, Component label, double min, double max, double current,
                    boolean integer, DoubleConsumer setter, Runnable done) {
            super(x, y, w, h, Component.empty(), (current - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.integer = integer;
            this.setter = setter;
            this.done = done;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            if (label == null) return;
            double v = min + (max - min) * this.value;
            String text = integer ? String.valueOf((int) Math.round(v)) : String.format(Locale.ROOT, "%.2f", v);
            setMessage(Component.empty().append(label).append(": " + text));
        }

        @Override
        protected void applyValue() {
            setter.accept(min + (max - min) * this.value);
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            super.onRelease(mouseX, mouseY);
            done.run();
        }
    }
}
