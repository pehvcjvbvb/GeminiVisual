package com.geminivisual.gui;

import com.geminivisual.GeminiVisual;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.function.BooleanSupplier;

public class VisualScreen extends Screen {

    public VisualScreen() {
        super(Text.literal("GeminiVisual ClickGUI"));
    }

    @Override
    protected void init() {
        int panelW = 310;
        int panelH = 195;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Кнопка смены темы в шапке
        this.addDrawableChild(new ClickableWidget(left + panelW - 102, top + 7, 74, 15, Text.empty()) {
            @Override
            protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
                int accent = GeminiVisual.getAccentColor();
                context.fill(getX(), getY(), getX() + width, getY() + height, 0xFF1E1E28);
                context.fill(getX(), getY(), getX() + 3, getY() + height, accent);
                context.drawTextWithShadow(textRenderer, "Theme: " + GeminiVisual.getThemeName(), getX() + 6, getY() + 4, 0xFFFFFFFF);
            }

            @Override
            public void onClick(double mouseX, double mouseY) {
                GeminiVisual.nextTheme();
            }

            @Override
            protected void appendClickableNarrations(NarrationMessageBuilder builder) {}
        });

        // Кнопка закрытия [X]
        this.addDrawableChild(new ClickableWidget(left + panelW - 22, top + 7, 15, 15, Text.empty()) {
            @Override
            protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
                context.fill(getX(), getY(), getX() + width, getY() + height, 0xFF2A181C);
                context.drawTextWithShadow(textRenderer, "§cX", getX() + 5, getY() + 4, 0xFFFFFFFF);
            }

            @Override
            public void onClick(double mouseX, double mouseY) {
                close();
            }

            @Override
            protected void appendClickableNarrations(NarrationMessageBuilder builder) {}
        });

        int col1X = left + 12;
        int col2X = left + 160;
        int startY = top + 48;
        int btnW = 138;
        int btnH = 24;
        int gap = 28;

        // Левая колонка: HUD & Info
        addModule("Watermark + FPS", col1X, startY, btnW, btnH,
                () -> GeminiVisual.watermark, () -> GeminiVisual.watermark = !GeminiVisual.watermark);
        addModule("Coordinates", col1X, startY + gap, btnW, btnH,
                () -> GeminiVisual.showCoords, () -> GeminiVisual.showCoords = !GeminiVisual.showCoords);
        addModule("Armor HUD", col1X, startY + gap * 2, btnW, btnH,
                () -> GeminiVisual.showArmor, () -> GeminiVisual.showArmor = !GeminiVisual.showArmor);
        addModule("Target HUD", col1X, startY + gap * 3, btnW, btnH,
                () -> GeminiVisual.targetHud, () -> GeminiVisual.targetHud = !GeminiVisual.targetHud);

        // Правая колонка: World & View
        addModule("Fullbright", col2X, startY, btnW, btnH,
                () -> GeminiVisual.fullbright, () -> GeminiVisual.fullbright = !GeminiVisual.fullbright);
        addModule("Night Mode", col2X, startY + gap, btnW, btnH,
                () -> GeminiVisual.nightMode, () -> GeminiVisual.nightMode = !GeminiVisual.nightMode);
    }

    private void addModule(String name, int x, int y, int w, int h, BooleanSupplier state, Runnable toggle) {
        this.addDrawableChild(new ClickableWidget(x, y, w, h, Text.empty()) {
            @Override
            protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
                int accent = GeminiVisual.getAccentColor();
                boolean enabled = state.getAsBoolean();
                int bgColor = enabled ? 0xFF1C222D : 0xFF16161E;

                context.fill(getX(), getY(), getX() + width, getY() + height, bgColor);
                if (enabled) {
                    context.fill(getX(), getY(), getX() + 3, getY() + height, accent);
                }

                context.drawTextWithShadow(textRenderer, name, getX() + 9, getY() + 8, enabled ? 0xFFFFFFFF : 0xFF9999AA);

                String status = enabled ? "ON" : "OFF";
                int statusColor = enabled ? accent : 0xFF555566;
                int statusW = textRenderer.getWidth(status);
                context.drawTextWithShadow(textRenderer, status, getX() + width - statusW - 8, getY() + 8, statusColor);
            }

            @Override
            public void onClick(double mouseX, double mouseY) {
                toggle.run();
            }

            @Override
            protected void appendClickableNarrations(NarrationMessageBuilder builder) {}
        });
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);

        int accent = GeminiVisual.getAccentColor();
        int panelW = 310;
        int panelH = 195;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Главная панель
        context.fill(left, top, left + panelW, top + panelH, 0xD8101016);
        // Неоновая полоса сверху
        context.fill(left, top, left + panelW, top + 2, accent);
        // Тонкая рамка по краям
        context.fill(left, top + panelH - 1, left + panelW, top + panelH, 0x40FFFFFF);
        context.fill(left, top, left + 1, top + panelH, 0x40FFFFFF);
        context.fill(left + panelW - 1, top, left + panelW, top + panelH, 0x40FFFFFF);

        // Заголовок
        context.drawTextWithShadow(this.textRenderer, "§lGeminiVisual", left + 12, top + 10, accent);
        context.drawTextWithShadow(this.textRenderer, "§7v1.1", left + 88, top + 10, 0xFFAAAAAA);

        // Заголовки категорий
        context.drawTextWithShadow(this.textRenderer, "§7HUD & INFO", left + 12, top + 34, 0xFF888899);
        context.drawTextWithShadow(this.textRenderer, "§7WORLD & VIEW", left + 160, top + 34, 0xFF888899);

        // Разделительная линия между колонками
        context.fill(left + 153, top + 32, left + 154, top + panelH - 12, 0x25FFFFFF);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
