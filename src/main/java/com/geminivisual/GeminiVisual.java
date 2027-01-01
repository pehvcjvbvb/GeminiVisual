package com.geminivisual;

import com.geminivisual.gui.VisualScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

public class GeminiVisual implements ClientModInitializer {

    public static boolean fullbright = true;
    public static boolean targetHud = true;
    public static boolean watermark = true;
    public static boolean nightMode = false;

    private static KeyBinding openMenuKey;

    @Override
    public void onInitializeClient() {
        // Регистрируем Right Shift с актуальной категорией для 1.21.11
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.geminivisual.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.MISC
        ));

        // Кнопка открытия меню в инвентаре (оставляем как есть)
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof InventoryScreen) {
                Screens.getButtons(screen).add(
                        ButtonWidget.builder(Text.literal("§b[GV] Visuals"), btn -> client.setScreen(new VisualScreen()))
                                .dimensions(6, 6, 80, 20)
                                .build()
                );
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.wasPressed()) {
                client.setScreen(new VisualScreen());
            }

            if (client.player == null || client.world == null) return;

            // Fullbright (через яркость гаммы)
            if (fullbright) {
                client.options.getGamma().setValue(16.0);
            } else if (client.options.getGamma().getValue() > 1.0) {
                client.options.getGamma().setValue(1.0);
            }

            // Локальная смена времени на ночь
            if (nightMode) {
                client.world.getLevelProperties().setTimeOfDay(18000L);
            }
        });

        // Рендер HUD (Watermark + TargetHUD)
        HudRenderCallback.EVENT.register(this::renderHud);
    }

    private void renderHud(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;

        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        // 1. Стильный Watermark в левом верхнем углу
        if (watermark) {
            String title = "GeminiVisual §7| §f" + client.getCurrentFps() + " FPS";
            int textWidth = client.textRenderer.getWidth(title);
            context.fill(6, 6, 14 + textWidth, 20, 0x90000000);
            context.fill(6, 6, 8, 20, 0xFF00E5FF);
            context.drawTextWithShadow(client.textRenderer, title, 11, 9, 0xFFFFFFFF);
        }

        // 2. Target HUD по центру снизу от прицела
        if (targetHud && client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            EntityHitResult entityHit = (EntityHitResult) client.crosshairTarget;
            if (entityHit.getEntity() instanceof LivingEntity target) {
                int x = screenWidth / 2 + 12;
                int y = screenHeight / 2 + 12;
                int boxWidth = 115;
                int boxHeight = 34;

                // Фон карточки
                context.fill(x, y, x + boxWidth, y + boxHeight, 0xA0101015);
                context.fill(x, y, x + 2, y + boxHeight, 0xFF00E5FF);

                // Имя цели
                String name = target.getName().getString();
                if (name.length() > 14) name = name.substring(0, 14) + "..";
                context.drawTextWithShadow(client.textRenderer, name, x + 6, y + 4, 0xFFFFFFFF);

                // Здоровье (цифры и полоска)
                float hp = Math.min(target.getHealth(), target.getMaxHealth());
                float maxHp = target.getMaxHealth();
                float ratio = Math.max(0f, Math.min(1f, hp / maxHp));

                String hpText = String.format("%.1f HP", hp);
                context.drawTextWithShadow(client.textRenderer, hpText, x + 6, y + 15, 0xFFAAAAAA);

                int barX = x + 6;
                int barY = y + 26;
                int barMaxW = boxWidth - 12;
                context.fill(barX, barY, barX + barMaxW, barY + 4, 0xFF303035);
                context.fill(barX, barY, barX + (int) (barMaxW * ratio), barY + 4, 0xFF00E5FF);
            }
        }
    }
}
