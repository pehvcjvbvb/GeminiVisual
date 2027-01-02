package com.geminivisual.gui;

import com.geminivisual.GeminiVisual;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class VisualScreen extends Screen {

    private final List<ModuleSlot> slots = new ArrayList<>();
    private ButtonWidget themeBtn;

    public VisualScreen() {
        super(Text.literal("GeminiVisual ClickGUI"));
    }

    @Override
    protected void init() {
        slots.clear();
        int panelW = 310;
        int panelH = 276;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Кнопка смены темы в шапке
        themeBtn = this.addDrawableChild(ButtonWidget.builder(getThemeLabel(), btn -> {
            GeminiVisual.nextTheme();
            btn.setMessage(getThemeLabel());
            GeminiVisual.saveConfig();
        }).dimensions(left + panelW - 104, top + 6, 78, 18).build());

        // Кнопка закрытия [X]
        this.addDrawableChild(ButtonWidget.builder(Text.literal("§cX"), btn -> this.close())
                .dimensions(left + panelW - 23, top + 6, 18, 18).build());

        int col1X = left + 12;
        int col2X = left + 160;
        int startY = top + 48;
        int btnW = 138;
        int btnH = 22;
        int gap = 27;

        // Левая колонка: HUD & Info
        addModule("Watermark + FPS", col1X, startY, btnW, btnH,
                () -> GeminiVisual.watermark, () -> GeminiVisual.watermark = !GeminiVisual.watermark);
        addModule("Coordinates", col1X, startY + gap, btnW, btnH,
                () -> GeminiVisual.showCoords, () -> GeminiVisual.showCoords = !GeminiVisual.showCoords);
        addModule("Armor HUD", col1X, startY + gap * 2, btnW, btnH,
                () -> GeminiVisual.showArmor, () -> GeminiVisual.showArmor = !GeminiVisual.showArmor);
        addModule("Target HUD", col1X, startY + gap * 3, btnW, btnH,
                () -> GeminiVisual.targetHud, () -> GeminiVisual.targetHud = !GeminiVisual.targetHud);
        addModule("Keystrokes", col1X, startY + gap * 4, btnW, btnH,
                () -> GeminiVisual.keystrokes, () -> GeminiVisual.keystrokes = !GeminiVisual.keystrokes);
        addModule("Potions HUD", col1X, startY + gap * 5, btnW, btnH,
                () -> GeminiVisual.potionsHud, () -> GeminiVisual.potionsHud = !GeminiVisual.potionsHud);
        addModule("Bow Charge", col1X, startY + gap * 6, btnW, btnH,
                () -> GeminiVisual.bowCharge, () -> GeminiVisual.bowCharge = !GeminiVisual.bowCharge);

        // Правая колонка: World & View
        addModule("Fullbright", col2X, startY, btnW, btnH,
                () -> GeminiVisual.fullbright, () -> GeminiVisual.fullbright = !GeminiVisual.fullbright);
        addModule("Night Mode", col2X, startY + gap, btnW, btnH,
                () -> GeminiVisual.nightMode, () -> GeminiVisual.nightMode = !GeminiVisual.nightMode);
        addModule("Only Players", col2X, startY + gap * 2, btnW, btnH,
                () -> GeminiVisual.targetOnlyPlayers, () -> GeminiVisual.targetOnlyPlayers = !GeminiVisual.targetOnlyPlayers);
        addModule("JumpCircles", col2X, startY + gap * 3, btnW, btnH,
                () -> GeminiVisual.jumpCircles, () -> GeminiVisual.jumpCircles = !GeminiVisual.jumpCircles);
        addModule("Trails", col2X, startY + gap * 4, btnW, btnH,
                () -> GeminiVisual.trails, () -> GeminiVisual.trails = !GeminiVisual.trails);

        // Переключатель 3D-аксессуаров
        ButtonWidget accBtn = this.addDrawableChild(ButtonWidget.builder(getAccessoryLabel(), btn -> {
            GeminiVisual.nextAccessory();
            btn.setMessage(getAccessoryLabel());
            GeminiVisual.saveConfig();
        }).dimensions(col2X, startY + gap * 5, btnW, btnH).build());
        slots.add(new ModuleSlot(accBtn, col2X, startY + gap * 5, btnW, btnH, () -> GeminiVisual.accessoryIndex != 0));
    }

    private void addModule(String name, int x, int y, int w, int h, BooleanSupplier state, Runnable toggle) {
        ButtonWidget btn = this.addDrawableChild(ButtonWidget.builder(getModuleLabel(name, state.getAsBoolean()), b -> {
            toggle.run();
            b.setMessage(getModuleLabel(name, state.getAsBoolean()));
            GeminiVisual.saveConfig();
        }).dimensions(x, y, w, h).build());
        slots.add(new ModuleSlot(btn, x, y, w, h, state));
    }

    private Text getThemeLabel() {
        return Text.literal("§7Theme: §f" + GeminiVisual.getThemeName());
    }

    private Text getAccessoryLabel() {
        boolean active = GeminiVisual.accessoryIndex != 0;
        return Text.literal((active ? "§f" : "§7") + "Hat: " + (active ? "§b" : "§c") + GeminiVisual.getAccessoryName());
    }

    private Text getModuleLabel(String name, boolean enabled) {
        return Text.literal((enabled ? "§f" : "§7") + name + " §8| " + (enabled ? "§aON" : "§cOFF"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        int accent = GeminiVisual.getAccentColor();
        int panelW = 310;
        int panelH = 276;
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Главная панель (темное стекло)
        context.fill(left, top, left + panelW, top + panelH, 0xD8101016);
        // Неоновая полоса сверху
        context.fill(left, top, left + panelW, top + 2, accent);
        // Тонкая рамка по краям
        context.fill(left, top + panelH - 1, left + panelW, top + panelH, 0x40FFFFFF);
        context.fill(left, top, left + 1, top + panelH, 0x40FFFFFF);
        context.fill(left + panelW - 1, top, left + panelW, top + panelH, 0x40FFFFFF);

        // Заголовок
        context.drawTextWithShadow(this.textRenderer, "§lGeminiVisual", left + 12, top + 11, accent);
        context.drawTextWithShadow(this.textRenderer, "§7v1.7", left + 88, top + 11, 0xFFAAAAAA);

        // Заголовки категорий
        context.drawTextWithShadow(this.textRenderer, "§7HUD & INFO", left + 12, top + 34, 0xFF888899);
        context.drawTextWithShadow(this.textRenderer, "§7WORLD & VIEW", left + 160, top + 34, 0xFF888899);

        // Разделительная линия между колонками
        context.fill(left + 153, top + 32, left + 154, top + panelH - 12, 0x25FFFFFF);

        // Отрисовка стандартных кнопок
        super.render(context, mouseX, mouseY, delta);

        // Неоновые индикаторы слева от включенных модулей
        for (ModuleSlot slot : slots) {
            if (slot.state.getAsBoolean()) {
                context.fill(slot.x, slot.y, slot.x + 3, slot.y + slot.h, accent);
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private record ModuleSlot(ButtonWidget button, int x, int y, int w, int h, BooleanSupplier state) {}
}
