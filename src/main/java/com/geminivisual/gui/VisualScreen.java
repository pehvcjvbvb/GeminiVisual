package com.geminivisual.gui;

import com.geminivisual.GeminiVisual;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class VisualScreen extends Screen {

    public VisualScreen() {
        super(Text.literal("GeminiVisual Menu"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int startY = this.height / 2 - 78;
        int btnW = 165;
        int btnH = 20;

        this.addDrawableChild(ButtonWidget.builder(getToggleText("Fullbright", GeminiVisual.fullbright), btn -> {
            GeminiVisual.fullbright = !GeminiVisual.fullbright;
            btn.setMessage(getToggleText("Fullbright", GeminiVisual.fullbright));
        }).dimensions(centerX - btnW / 2, startY, btnW, btnH).build());

        this.addDrawableChild(ButtonWidget.builder(getToggleText("Target HUD", GeminiVisual.targetHud), btn -> {
            GeminiVisual.targetHud = !GeminiVisual.targetHud;
            btn.setMessage(getToggleText("Target HUD", GeminiVisual.targetHud));
        }).dimensions(centerX - btnW / 2, startY + 24, btnW, btnH).build());

        this.addDrawableChild(ButtonWidget.builder(getToggleText("Watermark + FPS", GeminiVisual.watermark), btn -> {
            GeminiVisual.watermark = !GeminiVisual.watermark;
            btn.setMessage(getToggleText("Watermark + FPS", GeminiVisual.watermark));
        }).dimensions(centerX - btnW / 2, startY + 48, btnW, btnH).build());

        this.addDrawableChild(ButtonWidget.builder(getToggleText("Coordinates", GeminiVisual.showCoords), btn -> {
            GeminiVisual.showCoords = !GeminiVisual.showCoords;
            btn.setMessage(getToggleText("Coordinates", GeminiVisual.showCoords));
        }).dimensions(centerX - btnW / 2, startY + 72, btnW, btnH).build());

        this.addDrawableChild(ButtonWidget.builder(getToggleText("Armor HUD", GeminiVisual.showArmor), btn -> {
            GeminiVisual.showArmor = !GeminiVisual.showArmor;
            btn.setMessage(getToggleText("Armor HUD", GeminiVisual.showArmor));
        }).dimensions(centerX - btnW / 2, startY + 96, btnW, btnH).build());

        this.addDrawableChild(ButtonWidget.builder(getToggleText("Night Mode (Time)", GeminiVisual.nightMode), btn -> {
            GeminiVisual.nightMode = !GeminiVisual.nightMode;
            btn.setMessage(getToggleText("Night Mode (Time)", GeminiVisual.nightMode));
        }).dimensions(centerX - btnW / 2, startY + 120, btnW, btnH).build());

        this.addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), btn -> this.close())
                .dimensions(centerX - btnW / 2, startY + 148, btnW, btnH).build());
    }

    private Text getToggleText(String name, boolean state) {
        return Text.literal(name + ": " + (state ? "§aВКЛ" : "§cВЫКЛ"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, "§bGeminiVisual §f1.21.11", this.width / 2, this.height / 2 - 96, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
