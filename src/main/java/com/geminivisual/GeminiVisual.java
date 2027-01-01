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
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

public class GeminiVisual implements ClientModInitializer {

    public static boolean fullbright = true;
    public static boolean targetHud = true;
    public static boolean watermark = true;
    public static boolean nightMode = false;
    public static boolean showCoords = true;
    public static boolean showArmor = true;

    public static int themeIndex = 0;
    private static final int[] THEME_COLORS = {0xFF00E5FF, 0xFFBB86FC, 0xFFFF4081, 0xFF00E676};
    private static final String[] THEME_NAMES = {"Cyan", "Purple", "Pink", "Green"};

    private static KeyBinding openMenuKey;

    public static int getAccentColor() {
        return THEME_COLORS[themeIndex];
    }

    public static String getThemeName() {
        return THEME_NAMES[themeIndex];
    }

    public static void nextTheme() {
        themeIndex = (themeIndex + 1) % THEME_COLORS.length;
    }

    @Override
    public void onInitializeClient() {
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.geminivisual.menu",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyBinding.Category.MISC
        ));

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

            if (fullbright) {
                client.options.getGamma().setValue(16.0);
            } else if (client.options.getGamma().getValue() != 1.0) {
                client.options.getGamma().setValue(1.0);
            }

            if (nightMode) {
                client.world.getLevelProperties().setTimeOfDay(18000L);
            }
        });

        HudRenderCallback.EVENT.register(this::renderHud);
    }

    private void renderHud(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;

        int accent = getAccentColor();
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        // 1. Watermark
        if (watermark) {
            String title = "GeminiVisual §7| §f" + client.getCurrentFps() + " FPS";
            int textWidth = client.textRenderer.getWidth(title);
            context.fill(6, 6, 14 + textWidth, 20, 0x90000000);
            context.fill(6, 6, 8, 20, accent);
            context.drawTextWithShadow(client.textRenderer, title, 11, 9, 0xFFFFFFFF);
        }

        // 2. Coordinates
        if (showCoords) {
            int xPos = (int) Math.floor(client.player.getX());
            int yPos = (int) Math.floor(client.player.getY());
            int zPos = (int) Math.floor(client.player.getZ());
            String coords = String.format("XYZ: §f%d §7/ §f%d §7/ §f%d", xPos, yPos, zPos);

            int yOffset = watermark ? 23 : 6;
            int textWidth = client.textRenderer.getWidth(coords);
            context.fill(6, yOffset, 14 + textWidth, yOffset + 14, 0x90000000);
            context.fill(6, yOffset, 8, yOffset + 14, accent);
            context.drawTextWithShadow(client.textRenderer, coords, 11, yOffset + 3, accent);
        }

        // 3. Armor HUD
        if (showArmor) {
            EquipmentSlot[] slots = {
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET
            };
            int startX = screenWidth / 2 + 10;
            int yArmor = screenHeight - 55;
            int index = 0;

            for (EquipmentSlot slot : slots) {
                ItemStack stack = client.player.getEquippedStack(slot);
                if (stack.isEmpty()) continue;

                int itemX = startX + index * 20;
                context.drawItem(stack, itemX, yArmor);

                if (stack.isDamageable()) {
                    int maxDamage = stack.getMaxDamage();
                    int remaining = maxDamage - stack.getDamage();
                    int percent = Math.max(0, Math.round((remaining * 100f) / maxDamage));

                    int color = 0xFF55FF55;
                    if (Math.min(percent, 20) == percent) {
                        color = 0xFFFF5555;
                    } else if (Math.min(percent, 50) == percent) {
                        color = 0xFFFFFF55;
                    }

                    String pText = percent + "%";
                    context.drawTextWithShadow(client.textRenderer, pText, itemX + 1, yArmor - 9, color);
                }
                index++;
            }
        }

        // 4. Target HUD
        if (targetHud && client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.ENTITY) {
            EntityHitResult entityHit = (EntityHitResult) client.crosshairTarget;
            if (entityHit.getEntity() instanceof LivingEntity target) {
                int x = screenWidth / 2 + 12;
                int y = screenHeight / 2 + 12;
                int boxWidth = 115;
                int boxHeight = 34;

                context.fill(x, y, x + boxWidth, y + boxHeight, 0xA0101015);
                context.fill(x, y, x + 2, y + boxHeight, accent);

                String name = target.getName().getString();
                if (name.length() != Math.min(name.length(), 14)) {
                    name = name.substring(0, 14) + "..";
                }
                context.drawTextWithShadow(client.textRenderer, name, x + 6, y + 4, 0xFFFFFFFF);

                float hp = Math.min(target.getHealth(), target.getMaxHealth());
                float maxHp = target.getMaxHealth();
                float ratio = Math.max(0f, Math.min(1f, hp / maxHp));

                String hpText = String.format("%.1f HP", hp);
                context.drawTextWithShadow(client.textRenderer, hpText, x + 6, y + 15, 0xFFAAAAAA);

                int barX = x + 6;
                int barY = y + 26;
                int barMaxW = boxWidth - 12;
                context.fill(barX, barY, barX + barMaxW, barY + 4, 0xFF303035);
                context.fill(barX, barY, barX + (int) (barMaxW * ratio), barY + 4, accent);
            }
        }
    }
}
