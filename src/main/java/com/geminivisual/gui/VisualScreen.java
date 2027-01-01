package com.geminivisual.gui;

import com.geminivisual.GeminiVisual;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class VisualScreen extends Screen {

    private final List<ModuleButton> buttons = new ArrayList<>();

    public VisualScreen() {
        super(Text.literal("GeminiVisual ClickGUI"));
    }

    @Override
    protected void init() {
        buttons.clear();
        int panelW = 310;
        int panelH = 195;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        int col1X = left + 12;
        int col2X = left + 160;
        int startY = top + 48;
        int btnW = 138;
        int btnH = 24;
        int gap = 28;

        // Левая колонка: HUD & Info
        buttons.add(new ModuleButton("Watermark + FPS", col1X, startY, btnW, btnH,
                () -> GeminiVisual.watermark, () -> GeminiVisual.watermark = !GeminiVisual.watermark));
        buttons.add(new ModuleButton("Coordinates", col1X, startY + gap, btnW, btnH,
                () -> GeminiVisual.showCoords, () -> GeminiVisual.showCoords = !GeminiVisual.showCoords));
        buttons.add(new ModuleButton("Armor HUD", col1X, startY + gap * 2, btnW, btnH,
                () -> GeminiVisual.showArmor, () -> GeminiVisual.showArmor = !GeminiVisual.showArmor));
        buttons.add(new ModuleButton("Target HUD", col1X, startY + gap * 3, btnW, btnH,
                () -> GeminiVisual.targetHud, () -> GeminiVisual.targetHud = !GeminiVisual.targetHud));

        // Правая колонка: World & View
        buttons.add(new ModuleButton("Fullbright", col2X, startY, btnW, btnH,
                () -> GeminiVisual.fullbright, () -> GeminiVisual.fullbright = !GeminiVisual.fullbright));
        buttons.add(new ModuleButton("Night Mode", col2X, startY + gap, btnW, btnH,
                () -> GeminiVisual.nightMode, () -> GeminiVisual.nightMode = !GeminiVisual.nightMode));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);

        int accent = GeminiVisual.getAccentColor();
        int panelW = 310;
        int panelH = 195;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Главная панель (тёмное стекло)
        context.fill(left, top, left + panelW, top + panelH, 0xD8101016);
        // Неоновая полоса сверху и тонкая рамка
        context.fill(left, top, left + panelW, top + 2, accent);
        context.drawBorder(left, top, panelW, panelH, 0x40FFFFFF);

        // Заголовок
        context.drawTextWithShadow(this.textRenderer, "§lGeminiVisual", left + 12, top + 10, accent);
        context.drawTextWithShadow(this.textRenderer, "§7v1.1", left + 88, top + 10, 0xFFAAAAAA);

        // Кнопка смены темы (Theme) в шапке
        int themeX = left + panelW - 102;
        int themeY = top + 7;
        context.fill(themeX, themeY, themeX + 74, themeY + 15, 0xFF1E1E28);
        context.fill(themeX, themeY, themeX + 3, themeY + 15, accent);
        context.drawTextWithShadow(this.textRenderer, "Theme: " + GeminiVisual.getThemeName(), themeX + 6, themeY + 4, 0xFFFFFFFF);

        // Кнопка закрытия [X] в углу
        int closeX = left + panelW - 22;
        int closeY = top + 7;
        context.fill(closeX, closeY, closeX + 15, closeY + 15, 0xFF2A181C);
        context.drawTextWithShadow(this.textRenderer, "§cX", closeX + 5, closeY + 4, 0xFFFFFFFF);

        // Заголовки категорий
        context.drawTextWithShadow(this.textRenderer, "§7HUD & INFO", left + 12, top + 34, 0xFF888899);
        context.drawTextWithShadow(this.textRenderer, "§7WORLD & VIEW", left + 160, top + 34, 0xFF888899);

        // Разделительная линия между колонками
        context.fill(left + 153, top + 32, left + 154, top + panelH - 12, 0x25FFFFFF);

        // Отрисовка кнопок-модулей
        for (ModuleButton btn : buttons) {
            boolean enabled = btn.state.getAsBoolean();
            int bgColor = enabled ? 0xFF1C222D : 0xFF16161E;

            context.fill(btn.x, btn.y, btn.x + btn.w, btn.y + btn.h, bgColor);
            if (enabled) {
                context.fill(btn.x, btn.y, btn.x + 3, btn.y + btn.h, accent);
            }

            context.drawTextWithShadow(this.textRenderer, btn.name, btn.x + 9, btn.y + 8, enabled ? 0xFFFFFFFF : 0xFF9999AA);

            String status = enabled ? "ON" : "OFF";
            int statusColor = enabled ? accent : 0xFF555566;
            int statusW = this.textRenderer.getWidth(status);
            context.drawTextWithShadow(this.textRenderer, status, btn.x + btn.w - statusW - 8, btn.y + 8, statusColor);
        }

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int panelW = 310;
            int panelH = 195;
            int left = (this.width - panelW) / 2;
            int top = (this.height - panelH) / 2;

            // Клик по кнопке смены темы
            int themeX = left + panelW - 102;
            int themeY = top + 7;
            if (mouseX >= themeX && mouseX <= themeX + 74 && mouseY >= themeY && mouseY <= themeY + 15) {
                GeminiVisual.nextTheme();
                return true;
            }

            // Клик по крестику [X]
            int closeX = left + panelW - 22;
            int closeY = top + 7;
            if (mouseX >= closeX && mouseX <= closeX + 15 && mouseY >= closeY && mouseY <= closeY + 15) {
                this.close();
                return true;
            }

            // Клик по карточкам модулей
            for (ModuleButton btn : buttons) {
                if (mouseX >= btn.x && mouseX <= btn.x + btn.w && mouseY >= btn.y && mouseY <= btn.y + btn.h) {
                    btn.toggle.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private record ModuleButton(String name, int x, int y, int w, int h, BooleanSupplier state, Runnable toggle) {}
}
