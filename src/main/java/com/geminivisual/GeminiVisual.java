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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;

public class GeminiVisual implements ClientModInitializer {

    public static boolean fullbright = true;
    public static boolean targetHud = true;
    public static boolean targetOnlyPlayers = false;
    public static boolean watermark = true;
    public static boolean nightMode = false;
    public static boolean showCoords = true;
    public static boolean showArmor = true;

    public static int themeIndex = 0;
    private static final int[] THEME_COLORS = {0xFF00E5FF, 0xFFBB86FC, 0xFFFF4081, 0xFF00E676};
    private static final String[] THEME_NAMES = {"Cyan", "Purple", "Pink", "Green"};

    private static KeyBinding openMenuKey;

    private static LivingEntity lastTarget = null;
    private static long lastTargetTime = 0L;
    private static float animatedHp = 0f;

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
        if (targetHud) {
            if (client.crosshairTarget != null && client.crosshairTarget.getType() == HitResult.Type.ENTITY) {
                EntityHitResult entityHit = (EntityHitResult) client.crosshairTarget;
                if (entityHit.getEntity() instanceof LivingEntity living) {
                    boolean allowed = !targetOnlyPlayers || (living instanceof PlayerEntity);
                    if (allowed && living.isAlive()) {
                        if (lastTarget != living) {
                            animatedHp = Math.min(living.getHealth(), living.getMaxHealth());
                        }
                        lastTarget = living;
                        lastTargetTime = System.currentTimeMillis();
                    }
                }
            }

            long elapsed = System.currentTimeMillis() - lastTargetTime;
            if (lastTarget != null) {
                boolean valid = lastTarget.isAlive() && !lastTarget.isRemoved();
                boolean inTime = Math.min(elapsed, 3000L) == elapsed;
                boolean allowed = !targetOnlyPlayers || (lastTarget instanceof PlayerEntity);

                if (valid && inTime && allowed) {
                    renderTargetCard(context, client, lastTarget, screenWidth, screenHeight, accent);
                } else {
                    lastTarget = null;
                }
            }
        }
    }

    private void renderTargetCard(DrawContext context, MinecraftClient client, LivingEntity target, int screenWidth, int screenHeight, int accent) {
        int x = screenWidth / 2 + 14;
        int y = screenHeight / 2 + 12;
        int boxWidth = 132;
        int boxHeight = 52;

        context.fill(x, y, x + boxWidth, y + boxHeight, 0xC8101016);
        context.fill(x, y, x + 2, y + boxHeight, accent);
        context.fill(x, y, x + boxWidth, y + 1, 0x30FFFFFF);
        context.fill(x, y + boxHeight - 1, x + boxWidth, y + boxHeight, 0x30FFFFFF);
        context.fill(x + boxWidth - 1, y, x + boxWidth, y + boxHeight, 0x30FFFFFF);

        String name = target.getName().getString();
        if (name.length() != Math.min(name.length(), 13)) {
            name = name.substring(0, 13) + "..";
        }
        context.drawTextWithShadow(client.textRenderer, name, x + 6, y + 4, 0xFFFFFFFF);

        float myTotalHp = client.player.getHealth() + client.player.getAbsorptionAmount();
        float targetTotalHp = target.getHealth() + target.getAbsorptionAmount();
        boolean isWinning = Math.max(myTotalHp, targetTotalHp) == myTotalHp;
        String statusText = isWinning ? "§aWIN" : "§cLOSE";
        int statusW = client.textRenderer.getWidth(statusText);
        context.drawTextWithShadow(client.textRenderer, statusText, x + boxWidth - statusW - 5, y + 4, 0xFFFFFFFF);

        float hp = Math.min(target.getHealth(), target.getMaxHealth());
        float maxHp = target.getMaxHealth();
        float abs = target.getAbsorptionAmount();

        animatedHp = animatedHp + (hp - animatedHp) * 0.15f;

        String hpStr = String.format("%.1f", hp);
        if (abs != 0f) {
            hpStr += String.format(" §6+%.1f", abs);
        }
        hpStr += " §7HP";
        context.drawTextWithShadow(client.textRenderer, hpStr, x + 6, y + 15, 0xFFDDDDDD);

        float dist = client.player.distanceTo(target);
        String distStr = String.format("%.1fm", dist);
        int distW = client.textRenderer.getWidth(distStr);
        context.drawTextWithShadow(client.textRenderer, distStr, x + boxWidth - distW - 5, y + 15, 0xFF9999AA);

        int barX = x + 6;
        int barY = y + 26;
        int barMaxW = boxWidth - 12;

        float hpRatio = Math.max(0f, Math.min(1f, hp / maxHp));
        float animRatio = Math.max(0f, Math.min(1f, animatedHp / maxHp));

        context.fill(barX, barY, barX + barMaxW, barY + 4, 0xFF282832);
        context.fill(barX, barY, barX + (int) (barMaxW * animRatio), barY + 4, 0x70FFFFFF);
        context.fill(barX, barY, barX + (int) (barMaxW * hpRatio), barY + 4, accent);

        if (abs != 0f) {
            float absRatio = Math.max(0f, Math.min(1f, abs / maxHp));
            context.fill(barX, barY, barX + (int) (barMaxW * absRatio), barY + 2, 0xFFFFD700);
        }

        EquipmentSlot[] gearSlots = {
                EquipmentSlot.HEAD,
                EquipmentSlot.CHEST,
                EquipmentSlot.LEGS,
                EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND,
                EquipmentSlot.OFFHAND
        };
        int itemX = x + 6;
        int itemY = y + 33;
        for (EquipmentSlot slot : gearSlots) {
            ItemStack stack = target.getEquippedStack(slot);
            if (!stack.isEmpty()) {
                context.drawItem(stack, itemX, itemY);
                itemX += 18;
            }
        }
    }
}
