package com.geminivisual;

import com.geminivisual.gui.VisualScreen;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class GeminiVisual implements ClientModInitializer {

    public static boolean fullbright = true;
    public static boolean targetHud = true;
    public static boolean targetOnlyPlayers = false;
    public static boolean watermark = true;
    public static boolean nightMode = false;
    public static boolean showCoords = true;
    public static boolean showArmor = true;
    public static boolean keystrokes = true;
    public static boolean potionsHud = true;
    public static boolean jumpCircles = true;
    public static boolean trails = true;

    public static int accessoryIndex = 1;
    private static final String[] ACCESSORY_NAMES = {"Off", "China Hat", "Halo", "Orbs"};

    public static int themeIndex = 0;
    private static final int[] THEME_COLORS = {0xFF00E5FF, 0xFFBB86FC, 0xFFFF4081, 0xFF00E676};
    private static final String[] THEME_NAMES = {"Cyan", "Purple", "Pink", "Green"};

    private static KeyBinding openMenuKey;

    private static LivingEntity lastTarget = null;
    private static long lastTargetTime = 0L;
    private static float animatedHp = 0f;

    private static final List<Long> leftClicks = new ArrayList<>();
    private static final List<Long> rightClicks = new ArrayList<>();
    private static boolean wasLeftDown = false;
    private static boolean wasRightDown = false;

    private record JumpCircle(double x, double y, double z, long time) {}
    private record TrailPoint(double x, double y, double z, long time) {}

    private static final List<JumpCircle> circles = new ArrayList<>();
    private static final List<TrailPoint> trailPoints = new ArrayList<>();
    private static boolean wasOnGround = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve("geminivisual.json");

    public static int getAccentColor() {
        return THEME_COLORS[themeIndex];
    }

    public static String getThemeName() {
        return THEME_NAMES[themeIndex];
    }

    public static void nextTheme() {
        themeIndex = (themeIndex + 1) % THEME_COLORS.length;
    }

    public static String getAccessoryName() {
        return ACCESSORY_NAMES[accessoryIndex];
    }

    public static void nextAccessory() {
        accessoryIndex = (accessoryIndex + 1) % ACCESSORY_NAMES.length;
    }

    @Override
    public void onInitializeClient() {
        loadConfig();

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

            long now = System.currentTimeMillis();
            boolean leftDown = client.options.attackKey.isPressed();
            boolean rightDown = client.options.useKey.isPressed();

            if (leftDown && !wasLeftDown) leftClicks.add(now);
            if (rightDown && !wasRightDown) rightClicks.add(now);

            wasLeftDown = leftDown;
            wasRightDown = rightDown;

            leftClicks.removeIf(t -> now - t > 1000L);
            rightClicks.removeIf(t -> now - t > 1000L);

            // JumpCircles: фиксация момента прыжка
            boolean onGround = client.player.isOnGround();
            if (jumpCircles && wasOnGround && !onGround && client.player.getVelocity().y > 0.05) {
                circles.add(new JumpCircle(client.player.getX(), client.player.getY() + 0.03, client.player.getZ(), now));
            }
            wasOnGround = onGround;
            circles.removeIf(c -> now - c.time > 900L);

            // Trails: запись точек пути игрока
            if (trails) {
                double dx = client.player.getX() - client.player.lastRenderX;
                double dy = client.player.getY() - client.player.lastRenderY;
                double dz = client.player.getZ() - client.player.lastRenderZ;
                if (dx * dx + dy * dy + dz * dz > 0.0004) {
                    trailPoints.add(new TrailPoint(client.player.getX(), client.player.getY() + 0.15, client.player.getZ(), now));
                }
            } else if (!trailPoints.isEmpty()) {
                trailPoints.clear();
            }
            trailPoints.removeIf(p -> now - p.time > 650L);
        });

        HudRenderCallback.EVENT.register(this::renderHud);
        WorldRenderEvents.AFTER_ENTITIES.register(this::renderWorldEffects);
    }
    private void renderWorldEffects(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        boolean hasAccessories = accessoryIndex != 0 && !client.options.getPerspective().isFirstPerson();
        boolean hasCircles = jumpCircles && !circles.isEmpty();
        boolean hasTrails = trails && trailPoints.size() > 1;
        if (!hasAccessories && !hasCircles && !hasTrails) return;

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) return;

        float tickDelta = client.getRenderTickCounter().getDynamicDeltaTicks();
        Vec3d camPos = client.gameRenderer.getCamera().getCameraPos();

        int accent = getAccentColor();
        int r = (accent & 0x00FF0000) >> 16;
        int g = (accent & 0x0000FF00) >> 8;
        int b = (accent & 0x000000FF);

        VertexConsumer buffer = consumers.getBuffer(RenderLayers.debugQuads());
        long now = System.currentTimeMillis();

        // 1. JumpCircles (расширяющиеся неоновые кольца при прыжке)
        if (hasCircles) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f worldMat = matrices.peek().getPositionMatrix();

            for (JumpCircle c : circles) {
                float progress = Math.min(1f, (now - c.time) / 900f);
                float outerR = 0.25f + progress * 1.15f;
                float innerR = Math.max(0f, outerR - 0.14f);
                int alpha = (int) ((1f - progress) * 210);
                int segments = 36;

                for (int i = 0; i < segments; i++) {
                    double a1 = (2.0 * Math.PI * i) / segments;
                    double a2 = (2.0 * Math.PI * (i + 1)) / segments;

                    float ix1 = (float) (c.x + Math.cos(a1) * innerR);
                    float iz1 = (float) (c.z + Math.sin(a1) * innerR);
                    float ox1 = (float) (c.x + Math.cos(a1) * outerR);
                    float oz1 = (float) (c.z + Math.sin(a1) * outerR);

                    float ix2 = (float) (c.x + Math.cos(a2) * innerR);
                    float iz2 = (float) (c.z + Math.sin(a2) * innerR);
                    float ox2 = (float) (c.x + Math.cos(a2) * outerR);
                    float oz2 = (float) (c.z + Math.sin(a2) * outerR);
                    float cy = (float) c.y;

                    buffer.vertex(worldMat, ix1, cy, iz1).color(r, g, b, alpha);
                    buffer.vertex(worldMat, ox1, cy, oz1).color(r, g, b, 0);
                    buffer.vertex(worldMat, ox2, cy, oz2).color(r, g, b, 0);
                    buffer.vertex(worldMat, ix2, cy, iz2).color(r, g, b, alpha);
                }
            }
            matrices.pop();
        }

        // 2. Trails (неоновая лента за спиной при движении)
        if (hasTrails) {
            matrices.push();
            matrices.translate(-camPos.x, -camPos.y, -camPos.z);
            Matrix4f worldMat = matrices.peek().getPositionMatrix();

            for (int i = 0; i < trailPoints.size() - 1; i++) {
                TrailPoint p1 = trailPoints.get(i);
                TrailPoint p2 = trailPoints.get(i + 1);
                float life1 = Math.max(0f, 1f - (now - p1.time) / 650f);
                float life2 = Math.max(0f, 1f - (now - p2.time) / 650f);
                int a1 = (int) (life1 * 170);
                int a2 = (int) (life2 * 170);
                float h = 0.55f;

                buffer.vertex(worldMat, (float) p1.x, (float) p1.y, (float) p1.z).color(r, g, b, a1);
                buffer.vertex(worldMat, (float) p1.x, (float) p1.y + h, (float) p1.z).color(r, g, b, 0);
                buffer.vertex(worldMat, (float) p2.x, (float) p2.y + h, (float) p2.z).color(r, g, b, 0);
                buffer.vertex(worldMat, (float) p2.x, (float) p2.y, (float) p2.z).color(r, g, b, a2);
            }
            matrices.pop();
        }

        // 3. 3D-аксессуары
        if (hasAccessories) {
            double px = MathHelper.lerp(tickDelta, client.player.lastRenderX, client.player.getX()) - camPos.x;
            double py = MathHelper.lerp(tickDelta, client.player.lastRenderY, client.player.getY()) - camPos.y;
            double pz = MathHelper.lerp(tickDelta, client.player.lastRenderZ, client.player.getZ()) - camPos.z;

            matrices.push();
            matrices.translate(px, py, pz);
            Matrix4f mat = matrices.peek().getPositionMatrix();
            float headY = client.player.getStandingEyeHeight() + 0.28f;

            if (accessoryIndex == 1) {
                float radius = 0.58f;
                float height = 0.30f;
                int segments = 32;

                for (int i = 0; i < segments; i++) {
                    double a1 = (2.0 * Math.PI * i) / segments;
                    double a2 = (2.0 * Math.PI * (i + 1)) / segments;

                    float x1 = (float) (Math.cos(a1) * radius);
                    float z1 = (float) (Math.sin(a1) * radius);
                    float x2 = (float) (Math.cos(a2) * radius);
                    float z2 = (float) (Math.sin(a2) * radius);

                    buffer.vertex(mat, 0f, headY + height, 0f).color(r, g, b, 210);
                    buffer.vertex(mat, x1, headY, z1).color(r, g, b, 110);
                    buffer.vertex(mat, x2, headY, z2).color(r, g, b, 110);
                    buffer.vertex(mat, 0f, headY + height, 0f).color(r, g, b, 210);
                }
            } else if (accessoryIndex == 2) {
                float bob = (float) Math.sin((now % 2000L) / 2000.0 * Math.PI * 2.0) * 0.04f;
                float haloY = headY + 0.18f + bob;
                float innerR = 0.24f;
                float outerR = 0.32f;
                int segments = 36;

                for (int i = 0; i < segments; i++) {
                    double a1 = (2.0 * Math.PI * i) / segments;
                    double a2 = (2.0 * Math.PI * (i + 1)) / segments;

                    float ix1 = (float) (Math.cos(a1) * innerR);
                    float iz1 = (float) (Math.sin(a1) * innerR);
                    float ox1 = (float) (Math.cos(a1) * outerR);
                    float oz1 = (float) (Math.sin(a1) * outerR);

                    float ix2 = (float) (Math.cos(a2) * innerR);
                    float iz2 = (float) (Math.sin(a2) * innerR);
                    float ox2 = (float) (Math.cos(a2) * outerR);
                    float oz2 = (float) (Math.sin(a2) * outerR);

                    buffer.vertex(mat, ix1, haloY, iz1).color(r, g, b, 200);
                    buffer.vertex(mat, ox1, haloY, oz1).color(r, g, b, 200);
                    buffer.vertex(mat, ox2, haloY, oz2).color(r, g, b, 200);
                    buffer.vertex(mat, ix2, haloY, iz2).color(r, g, b, 200);
                }
            } else if (accessoryIndex == 3) {
                double baseAngle = (now % 3000L) / 3000.0 * Math.PI * 2.0;
                float orbitR = 0.72f;
                float s = 0.065f;

                for (int orb = 0; orb < 3; orb++) {
                    double angle = baseAngle + (orb * Math.PI * 2.0 / 3.0);
                    float ox = (float) (Math.cos(angle) * orbitR);
                    float oz = (float) (Math.sin(angle) * orbitR);
                    float oy = 1.05f + (float) Math.sin(angle * 2.0) * 0.18f;

                    buffer.vertex(mat, ox - s, oy - s, oz - s).color(r, g, b, 220);
                    buffer.vertex(mat, ox - s, oy + s, oz - s).color(r, g, b, 220);
                    buffer.vertex(mat, ox + s, oy + s, oz - s).color(r, g, b, 220);
                    buffer.vertex(mat, ox + s, oy - s, oz - s).color(r, g, b, 220);

                    buffer.vertex(mat, ox - s, oy - s, oz + s).color(r, g, b, 150);
                    buffer.vertex(mat, ox + s, oy - s, oz + s).color(r, g, b, 150);
                    buffer.vertex(mat, ox + s, oy + s, oz + s).color(r, g, b, 150);
                    buffer.vertex(mat, ox - s, oy + s, oz + s).color(r, g, b, 150);

                    buffer.vertex(mat, ox - s, oy - s, oz - s).color(r, g, b, 190);
                    buffer.vertex(mat, ox - s, oy - s, oz + s).color(r, g, b, 190);
                    buffer.vertex(mat, ox - s, oy + s, oz + s).color(r, g, b, 190);
                    buffer.vertex(mat, ox - s, oy + s, oz - s).color(r, g, b, 190);

                    buffer.vertex(mat, ox + s, oy - s, oz - s).color(r, g, b, 190);
                    buffer.vertex(mat, ox + s, oy + s, oz - s).color(r, g, b, 190);
                    buffer.vertex(mat, ox + s, oy + s, oz + s).color(r, g, b, 190);
                    buffer.vertex(mat, ox + s, oy - s, oz + s).color(r, g, b, 190);
                }
            }
            matrices.pop();
        }
    }
    private void renderHud(DrawContext context, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;

        int accent = getAccentColor();
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        if (watermark) {
            String title = "GeminiVisual §7| §f" + client.getCurrentFps() + " FPS";
            int textWidth = client.textRenderer.getWidth(title);
            context.fill(6, 6, 14 + textWidth, 20, 0x90000000);
            context.fill(6, 6, 8, 20, accent);
            context.drawTextWithShadow(client.textRenderer, title, 11, 9, 0xFFFFFFFF);
        }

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

        if (keystrokes) {
            renderKeystrokes(context, client, accent);
        }

        if (potionsHud) {
            renderPotions(context, client, screenHeight, accent);
        }

        if (showArmor) {
            EquipmentSlot[] slots = {
                    EquipmentSlot.HEAD,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.FEET
            };
            int startX = screenWidth / 2 + 8;
            int yArmor = screenHeight - 55;
            int index = 0;

            for (EquipmentSlot slot : slots) {
                ItemStack stack = client.player.getEquippedStack(slot);
                if (stack.isEmpty()) continue;

                int itemX = startX + index * 25;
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
                    int pWidth = client.textRenderer.getWidth(pText);
                    context.drawTextWithShadow(client.textRenderer, pText, itemX + 8 - (pWidth / 2), yArmor - 9, color);
                }
                index++;
            }
        }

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

    private void renderPotions(DrawContext context, MinecraftClient client, int screenHeight, int accent) {
        Collection<StatusEffectInstance> effects = client.player.getStatusEffects();
        if (effects.isEmpty()) return;

        int x = 6;
        int y = screenHeight / 2 - (effects.size() * 15) / 2;

        for (StatusEffectInstance effect : effects) {
            String name = effect.getEffectType().value().getName().getString();
            int amp = effect.getAmplifier() + 1;
            String lvl = amp > 1 ? " " + amp : "";

            String timeStr;
            if (effect.isInfinite()) {
                timeStr = "∞";
            } else {
                int totalSec = effect.getDuration() / 20;
                int min = totalSec / 60;
                int sec = totalSec % 60;
                timeStr = String.format("%d:%02d", min, sec);
            }

            String line = "§f" + name + lvl + " §7| §b" + timeStr;
            int width = client.textRenderer.getWidth(line);

            context.fill(x, y, x + width + 8, y + 13, 0x90000000);
            context.fill(x, y, x + 2, y + 13, accent);
            context.drawTextWithShadow(client.textRenderer, line, x + 5, y + 3, 0xFFFFFFFF);
            y += 15;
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

        animatedHp += (hp - animatedHp) * 0.15f;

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

    private void renderKeystrokes(DrawContext context, MinecraftClient client, int accent) {
        int startX = 6;
        int startY = (watermark ? 23 : 6) + (showCoords ? 18 : 0);
        int size = 20;
        int gap = 2;

        drawKey(context, client, "W", startX + size + gap, startY, size, size, client.options.forwardKey.isPressed(), accent);
        drawKey(context, client, "A", startX, startY + size + gap, size, size, client.options.leftKey.isPressed(), accent);
        drawKey(context, client, "S", startX + size + gap, startY + size + gap, size, size, client.options.backKey.isPressed(), accent);
        drawKey(context, client, "D", startX + (size + gap) * 2, startY + size + gap, size, size, client.options.rightKey.isPressed(), accent);

        int mouseW = (size * 3 + gap * 2 - gap) / 2;
        int mouseY = startY + (size + gap) * 2;
        drawMouseKey(context, client, "LMB", leftClicks.size(), startX, mouseY, mouseW, 22, client.options.attackKey.isPressed(), accent);
        drawMouseKey(context, client, "RMB", rightClicks.size(), startX + mouseW + gap, mouseY, mouseW, 22, client.options.useKey.isPressed(), accent);

        int spaceW = size * 3 + gap * 2;
        int spaceY = mouseY + 22 + gap;
        drawKey(context, client, "SPACE", startX, spaceY, spaceW, 14, client.options.jumpKey.isPressed(), accent);
    }

    private void drawKey(DrawContext context, MinecraftClient client, String label, int x, int y, int w, int h, boolean pressed, int accent) {
        int bg = pressed ? ((accent & 0x00FFFFFF) | 0x88000000) : 0x90000000;
        int textColor = pressed ? 0xFFFFFFFF : 0xFFCCCCCC;

        context.fill(x, y, x + w, y + h, bg);
        if (pressed) {
            context.fill(x, y + h - 2, x + w, y + h, accent);
        }

        int textW = client.textRenderer.getWidth(label);
        context.drawTextWithShadow(client.textRenderer, label, x + (w - textW) / 2, y + (h - 8) / 2, textColor);
    }

    private void drawMouseKey(DrawContext context, MinecraftClient client, String label, int cps, int x, int y, int w, int h, boolean pressed, int accent) {
        int bg = pressed ? ((accent & 0x00FFFFFF) | 0x88000000) : 0x90000000;
        context.fill(x, y, x + w, y + h, bg);
        if (pressed) {
            context.fill(x, y + h - 2, x + w, y + h, accent);
        }

        int labelW = client.textRenderer.getWidth(label);
        context.drawTextWithShadow(client.textRenderer, label, x + (w - labelW) / 2, y + 3, 0xFFFFFFFF);

        String cpsText = cps + " CPS";
        int cpsW = client.textRenderer.getWidth(cpsText);
        context.drawTextWithShadow(client.textRenderer, cpsText, x + (w - cpsW) / 2, y + 12, accent);
    }

    public static void saveConfig() {
        try {
            JsonObject json = new JsonObject();
            json.addProperty("fullbright", fullbright);
            json.addProperty("targetHud", targetHud);
            json.addProperty("targetOnlyPlayers", targetOnlyPlayers);
            json.addProperty("watermark", watermark);
            json.addProperty("nightMode", nightMode);
            json.addProperty("showCoords", showCoords);
            json.addProperty("showArmor", showArmor);
            json.addProperty("keystrokes", keystrokes);
            json.addProperty("potionsHud", potionsHud);
            json.addProperty("jumpCircles", jumpCircles);
            json.addProperty("trails", trails);
            json.addProperty("accessoryIndex", accessoryIndex);
            json.addProperty("themeIndex", themeIndex);

            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(json));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void loadConfig() {
        try {
            if (!Files.exists(CONFIG_PATH)) {
                saveConfig();
                return;
            }
            String content = Files.readString(CONFIG_PATH);
            JsonObject json = GSON.fromJson(content, JsonObject.class);
            if (json == null) return;

            if (json.has("fullbright")) fullbright = json.get("fullbright").getAsBoolean();
            if (json.has("targetHud")) targetHud = json.get("targetHud").getAsBoolean();
            if (json.has("targetOnlyPlayers")) targetOnlyPlayers = json.get("targetOnlyPlayers").getAsBoolean();
            if (json.has("watermark")) watermark = json.get("watermark").getAsBoolean();
            if (json.has("nightMode")) nightMode = json.get("nightMode").getAsBoolean();
            if (json.has("showCoords")) showCoords = json.get("showCoords").getAsBoolean();
            if (json.has("showArmor")) showArmor = json.get("showArmor").getAsBoolean();
            if (json.has("keystrokes")) keystrokes = json.get("keystrokes").getAsBoolean();
            if (json.has("potionsHud")) potionsHud = json.get("potionsHud").getAsBoolean();
            if (json.has("jumpCircles")) jumpCircles = json.get("jumpCircles").getAsBoolean();
            if (json.has("trails")) trails = json.get("trails").getAsBoolean();
            if (json.has("accessoryIndex")) {
                int idx = json.get("accessoryIndex").getAsInt();
                if (idx >= 0 && idx < ACCESSORY_NAMES.length) accessoryIndex = idx;
            }
            if (json.has("themeIndex")) {
                int idx = json.get("themeIndex").getAsInt();
                if (idx >= 0 && idx < THEME_COLORS.length) themeIndex = idx;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
