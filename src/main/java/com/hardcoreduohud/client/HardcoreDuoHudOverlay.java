package com.hardcoreduohud.client;

import com.hardcoreduohud.HardcoreDuoHudMod;
import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.HudSyncPayload;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class HardcoreDuoHudOverlay {

    private static final int PADDING = 7;
    private static final int PLAYER_SLOT_SIZE = 38;
    private static final int HEAD_SIZE = 30;
    private static final int TOP_SECTION_HEIGHT = 53;
    private static final int CENTER_BOX_HEIGHT = 25;
    private static final int CENTER_BOX_GAP = 3;
    private static final int HORIZONTAL_GAP = 5;
    private static final int ROW_GAP = 5;
    private static final int BOSS_SLOT_SIZE = 42;
    private static final int BOSS_SLOT_GAP = 4;

    private static final int COLOR_OUTER_BORDER = 0xFF000000;
    private static final int COLOR_PANEL_BG = 0xFFC6C6C6;
    private static final int COLOR_PANEL_LIGHT = 0xFFFFFFFF;
    private static final int COLOR_PANEL_SHADOW = 0xFF555555;
    private static final int COLOR_SLOT_BG = 0xFF8B8B8B;
    private static final int COLOR_SLOT_DARK = 0xFF373737;
    private static final int COLOR_SLOT_LIGHT = 0xFFFFFFFF;
    private static final int COLOR_NAME_TEXT = 0xFF3F3F3F;
    private static final int COLOR_DEATHS_TEXT = 0xFFB02020;
    private static final int COLOR_LABEL_TEXT = 0xFFFFFFFF;
    private static final int COLOR_VALUE_YELLOW = 0xFFFFFF55;

    private static ClientLevel cachedLevel = null;
    private static final Map<String, Entity> ENTITY_CACHE = new HashMap<>();
    private static final Map<String, Boolean> FAILED_ENTITIES = new HashMap<>();

    private HardcoreDuoHudOverlay() {}

    public static void clearCache() {
        ENTITY_CACHE.clear();
        FAILED_ENTITIES.clear();
        cachedLevel = null;
    }

    public static void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        if (!ModConfig.CLIENT.hudEnabled.get()) {
            return;
        }
        if (!ClientHudState.hasReceivedSync()) {
            return;
        }
        if (mc.getDebugOverlay().showDebugScreen()) {
            return;
        }

        if (cachedLevel != mc.level) {
            clearCache();
            cachedLevel = mc.level;
        }

        List<HudSyncPayload.BossEntry> bosses = ClientHudState.getHudBosses();
        int bossCount = Math.max(1, Math.min(4, bosses.size()));

        int bossRowWidth = bossCount * BOSS_SLOT_SIZE + Math.max(0, bossCount - 1) * BOSS_SLOT_GAP;
        int minContentWidth = PLAYER_SLOT_SIZE * 2 + HORIZONTAL_GAP * 2 + 94;
        int contentWidth = Math.max(minContentWidth, bossRowWidth);

        int panelWidth = contentWidth + PADDING * 2;
        int panelHeight = PADDING + TOP_SECTION_HEIGHT + ROW_GAP + BOSS_SLOT_SIZE + PADDING;

        int screenW = guiGraphics.guiWidth();
        int screenH = guiGraphics.guiHeight();

        float scale = ModConfig.CLIENT.hudScale.get().floatValue();
        if (ModConfig.CLIENT.autoScaleToWindow.get()) {
            float maxScaleW = (screenW * 0.26f) / panelWidth;
            float maxScaleH = (screenH * 0.26f) / panelHeight;
            scale = Math.max(0.25f, Math.min(scale, Math.min(maxScaleW, maxScaleH)));
        }
        int scaledW = Math.round(panelWidth * scale);
        int scaledH = Math.round(panelHeight * scale);
        int marginX = ModConfig.CLIENT.hudOffsetX.get();
        int marginY = ModConfig.CLIENT.hudOffsetY.get();

        ModConfig.HudAnchor anchor = ModConfig.CLIENT.hudAnchor.get();
        int baseX = switch (anchor) {
            case TOP_LEFT, BOTTOM_LEFT -> marginX;
            case TOP_RIGHT, BOTTOM_RIGHT -> screenW - scaledW - marginX;
        };
        int baseY = switch (anchor) {
            case TOP_LEFT, TOP_RIGHT -> marginY;
            case BOTTOM_LEFT, BOTTOM_RIGHT -> screenH - scaledH - marginY;
        };

        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(baseX, baseY, 0);
        pose.scale(scale, scale, 1.0f);

        // 1. Classic Minecraft GUI Outer Panel
        drawMinecraftPanel(guiGraphics, 0, 0, panelWidth, panelHeight);

        int contentX = PADDING;
        int topY = PADDING;

        List<HudSyncPayload.PlayerEntry> players = ClientHudState.getPlayers();
        int rightSlotX = contentX + contentWidth - PLAYER_SLOT_SIZE;

        // 2 & 3. Player Columns + Center/Right Stat Box Bounds:
        //    - 1 player: single large head on the left, Timer & Tries expanded across the right side
        //    - 2 players: classic single large head per side (exact match to duo layout)
        //    - 3-4 players: 2 compact stacked heads per side inside the exact same 38x53 space
        int statsX;
        int statsW;
        if (players.size() <= 1) {
            HudSyncPayload.PlayerEntry p1 = players.isEmpty() ? null : players.get(0);
            drawLargePlayerColumn(guiGraphics, mc, contentX, topY, p1);
            statsX = contentX + PLAYER_SLOT_SIZE + HORIZONTAL_GAP;
            statsW = contentWidth - PLAYER_SLOT_SIZE - HORIZONTAL_GAP;
        } else if (players.size() == 2) {
            drawLargePlayerColumn(guiGraphics, mc, contentX, topY, players.get(0));
            drawLargePlayerColumn(guiGraphics, mc, rightSlotX, topY, players.get(1));
            statsX = contentX + PLAYER_SLOT_SIZE + HORIZONTAL_GAP;
            statsW = contentWidth - (PLAYER_SLOT_SIZE * 2) - (HORIZONTAL_GAP * 2);
        } else {
            HudSyncPayload.PlayerEntry p1 = players.get(0);
            HudSyncPayload.PlayerEntry p2 = players.get(1);
            HudSyncPayload.PlayerEntry p3 = players.get(2);
            HudSyncPayload.PlayerEntry p4 = players.size() >= 4 ? players.get(3) : null;

            drawCompactPlayerSlot(guiGraphics, mc, contentX, topY, p1);
            drawCompactPlayerSlot(guiGraphics, mc, contentX, topY + CENTER_BOX_HEIGHT + CENTER_BOX_GAP, p2);
            drawCompactPlayerSlot(guiGraphics, mc, rightSlotX, topY, p3);
            drawCompactPlayerSlot(guiGraphics, mc, rightSlotX, topY + CENTER_BOX_HEIGHT + CENTER_BOX_GAP, p4);
            statsX = contentX + PLAYER_SLOT_SIZE + HORIZONTAL_GAP;
            statsW = contentWidth - (PLAYER_SLOT_SIZE * 2) - (HORIZONTAL_GAP * 2);
        }

        // 4. Timer & Tries Boxes
        boolean compactStats = ModConfig.CLIENT.compactStatStyle.get();
        float timerScale = ModConfig.CLIENT.timerTextScale.get().floatValue();
        float triesScale = ModConfig.CLIENT.triesTextScale.get().floatValue();

        String formattedTime = formatElapsedTime(ClientHudState.getElapsedTicks(), compactStats);
        String triesText = compactStats
                ? ModConfig.CLIENT.triesPrefix.get() + ClientHudState.getAttempts()
                : String.valueOf(ClientHudState.getAttempts());

        drawStatBox(
                guiGraphics, mc.font,
                statsX, topY, statsW, CENTER_BOX_HEIGHT,
                compactStats ? null : ClientHudState.getTimeLabel(),
                formattedTime,
                timerScale
        );

        drawStatBox(
                guiGraphics, mc.font,
                statsX, topY + CENTER_BOX_HEIGHT + CENTER_BOX_GAP, statsW, CENTER_BOX_HEIGHT,
                compactStats ? null : ClientHudState.getAttemptsLabel(),
                triesText,
                triesScale
        );

        // 5. Bottom Boss Slots Row (4 main bosses)
        int bossRowY = topY + TOP_SECTION_HEIGHT + ROW_GAP;
        int bossStartX = contentX + (contentWidth - bossRowWidth) / 2;

        int renderBossCount = Math.min(4, bosses.size());
        for (int i = 0; i < renderBossCount; i++) {
            HudSyncPayload.BossEntry boss = bosses.get(i);
            int slotX = bossStartX + i * (BOSS_SLOT_SIZE + BOSS_SLOT_GAP);
            drawBossSlot(guiGraphics, mc, slotX, bossRowY, BOSS_SLOT_SIZE, BOSS_SLOT_SIZE, boss, baseX, baseY, scale);
        }

        pose.popPose();
    }

    private static void drawMinecraftPanel(GuiGraphics g, int x, int y, int w, int h) {
        // Outer dark border (rounded 1px corners like vanilla Minecraft GUI)
        g.fill(x + 1, y, x + w - 1, y + 1, COLOR_OUTER_BORDER);
        g.fill(x + 1, y + h - 1, x + w - 1, y + h, COLOR_OUTER_BORDER);
        g.fill(x, y + 1, x + 1, y + h - 1, COLOR_OUTER_BORDER);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, COLOR_OUTER_BORDER);

        // Inner fill
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, COLOR_PANEL_BG);

        // Top & Left 2px highlight
        g.fill(x + 1, y + 1, x + w - 2, y + 3, COLOR_PANEL_LIGHT);
        g.fill(x + 1, y + 1, x + 3, y + h - 2, COLOR_PANEL_LIGHT);

        // Bottom & Right 2px shadow
        g.fill(x + 2, y + h - 3, x + w - 1, y + h - 1, COLOR_PANEL_SHADOW);
        g.fill(x + w - 3, y + 2, x + w - 1, y + h - 1, COLOR_PANEL_SHADOW);

        // Corner bevel pixels
        g.fill(x + w - 3, y + 1, x + w - 1, y + 3, COLOR_PANEL_BG);
        g.fill(x + 1, y + h - 3, x + 3, y + h - 1, COLOR_PANEL_BG);
        g.fill(x + w - 2, y + 1, x + w - 1, y + 2, COLOR_OUTER_BORDER);
        g.fill(x + 1, y + h - 2, x + 2, y + h - 1, COLOR_OUTER_BORDER);
    }

    private static void drawInsetSlot(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, COLOR_SLOT_BG);
        // Top & Left dark border
        g.fill(x, y, x + w - 1, y + 1, COLOR_SLOT_DARK);
        g.fill(x, y, x + 1, y + h - 1, COLOR_SLOT_DARK);
        // Bottom & Right light border
        g.fill(x + 1, y + h - 1, x + w, y + h, COLOR_SLOT_LIGHT);
        g.fill(x + w - 1, y + 1, x + w, y + h, COLOR_SLOT_LIGHT);
        // Neutral corners
        g.fill(x + w - 1, y, x + w, y + 1, COLOR_SLOT_BG);
        g.fill(x, y + h - 1, x + 1, y + h, COLOR_SLOT_BG);
    }

    private static void drawLargePlayerColumn(GuiGraphics g, Minecraft mc, int x, int y, HudSyncPayload.PlayerEntry player) {
        String name = player == null ? "" : player.name();
        String uuidStr = player == null ? "" : player.uuid();
        int deaths = player == null ? 0 : player.deaths();
        boolean showDeaths = ModConfig.CLIENT.showPlayerDeaths.get() && player != null && !name.isBlank();

        drawInsetSlot(g, x, y, PLAYER_SLOT_SIZE, PLAYER_SLOT_SIZE);

        PlayerSkin skin = resolvePlayerSkin(mc, name, uuidStr);
        int headX = x + (PLAYER_SLOT_SIZE - HEAD_SIZE) / 2;
        int headY = y + (PLAYER_SLOT_SIZE - HEAD_SIZE) / 2;
        if (skin != null) {
            PlayerFaceRenderer.draw(g, skin, headX, headY, HEAD_SIZE);
        }

        String displayName = (name == null || name.isBlank()) ? "---" : name;
        Font font = mc.font;
        int textWidth = font.width(displayName);
        float maxWidth = PLAYER_SLOT_SIZE + 4.0f;
        float textScale = Math.min(showDeaths ? 0.68f : 0.75f, maxWidth / Math.max(1, textWidth));

        PoseStack pose = g.pose();
        float centerX = x + PLAYER_SLOT_SIZE / 2.0f;
        float textY = showDeaths ? (y + PLAYER_SLOT_SIZE + 2.0f) : (y + PLAYER_SLOT_SIZE + 5.0f);

        pose.pushPose();
        pose.translate(centerX, textY, 0);
        pose.scale(textScale, textScale, 1.0f);
        g.drawString(font, displayName, -textWidth / 2, 0, COLOR_NAME_TEXT, false);
        pose.popPose();

        if (showDeaths) {
            String deathText = "\u2620 " + deaths;
            int deathW = font.width(deathText);
            float deathScale = 0.68f;
            pose.pushPose();
            pose.translate(centerX, y + PLAYER_SLOT_SIZE + 9.0f, 0);
            pose.scale(deathScale, deathScale, 1.0f);
            g.drawString(font, deathText, -deathW / 2, 0, COLOR_DEATHS_TEXT, false);
            pose.popPose();
        }
    }

    /**
     * Compact 38x25 player slot used when 3 or 4 players are tracked,
     * fitting 2 players stacked per side with zero increase to the HUD panel size.
     */
    private static void drawCompactPlayerSlot(GuiGraphics g, Minecraft mc, int x, int y, HudSyncPayload.PlayerEntry player) {
        int miniSlotSize = 18;
        int miniHeadSize = 14;
        int slotX = x + (PLAYER_SLOT_SIZE - miniSlotSize) / 2;
        drawInsetSlot(g, slotX, y, miniSlotSize, miniSlotSize);

        String name = player == null ? "" : player.name();
        String uuidStr = player == null ? "" : player.uuid();
        int deaths = player == null ? 0 : player.deaths();
        boolean showDeaths = ModConfig.CLIENT.showPlayerDeaths.get() && player != null && !name.isBlank();

        if (player != null && (!name.isBlank() || !uuidStr.isBlank())) {
            PlayerSkin skin = resolvePlayerSkin(mc, name, uuidStr);
            if (skin != null) {
                int headX = slotX + (miniSlotSize - miniHeadSize) / 2;
                int headY = y + (miniSlotSize - miniHeadSize) / 2;
                PlayerFaceRenderer.draw(g, skin, headX, headY, miniHeadSize);
            }
        }

        String displayName = (name == null || name.isBlank()) ? "---" : (showDeaths ? name + " \u2620" + deaths : name);
        Font font = mc.font;
        int textWidth = font.width(displayName);
        float maxWidth = PLAYER_SLOT_SIZE + 4.0f;
        float textScale = Math.min(0.55f, maxWidth / Math.max(1, textWidth));

        PoseStack pose = g.pose();
        pose.pushPose();
        float centerX = x + PLAYER_SLOT_SIZE / 2.0f;
        float textY = y + miniSlotSize + 1.5f;
        pose.translate(centerX, textY, 0);
        pose.scale(textScale, textScale, 1.0f);
        g.drawString(font, displayName, -textWidth / 2, 0, COLOR_NAME_TEXT, false);
        pose.popPose();
    }

    private static PlayerSkin resolvePlayerSkin(Minecraft mc, String name, String uuidStr) {
        UUID uuid = null;
        if (uuidStr != null && !uuidStr.isBlank()) {
            try {
                uuid = UUID.fromString(uuidStr);
            } catch (IllegalArgumentException ignored) {}
        }

        ClientPacketListener connection = mc.getConnection();
        if (connection != null) {
            if (uuid != null) {
                PlayerInfo info = connection.getPlayerInfo(uuid);
                if (info != null) {
                    return info.getSkin();
                }
            }
            if (name != null && !name.isBlank()) {
                for (PlayerInfo info : connection.getOnlinePlayers()) {
                    if (info.getProfile().getName().equalsIgnoreCase(name)) {
                        return info.getSkin();
                    }
                }
            }
        }

        if (uuid != null) {
            try {
                GameProfile profile = new GameProfile(uuid, name == null ? "" : name);
                return mc.getSkinManager().getInsecureSkin(profile);
            } catch (Exception ignored) {
                return DefaultPlayerSkin.get(uuid);
            }
        }

        return DefaultPlayerSkin.get(UUID.nameUUIDFromBytes((name == null ? "Steve" : name).getBytes()));
    }

    private static void drawStatBox(GuiGraphics g, Font font, int x, int y, int w, int h, String label, String value, float requestedValueScale) {
        drawInsetSlot(g, x, y, w, h);

        float centerX = x + w / 2.0f;
        PoseStack pose = g.pose();

        int valueW = font.width(value);
        float maxValW = w - 8.0f;

        if (label == null || label.isEmpty()) {
            // Single-line bold centered style (e.g. "52:21" and "TRY: 8")
            float maxValH = (h - 6.0f) / 8.0f;
            float valueScale = Math.min(requestedValueScale, Math.min(maxValW / Math.max(1, valueW), maxValH));
            float textY = y + (h - (7.5f * valueScale)) / 2.0f;

            pose.pushPose();
            pose.translate(centerX, textY, 0);
            pose.scale(valueScale, valueScale, 1.0f);
            g.drawString(font, value, -valueW / 2, 0, COLOR_VALUE_YELLOW, true);
            pose.popPose();
        } else {
            // Two-line style with white header above yellow value
            float labelScale = 0.72f;
            int labelW = font.width(label);
            pose.pushPose();
            pose.translate(centerX, y + 3.0f, 0);
            pose.scale(labelScale, labelScale, 1.0f);
            g.drawString(font, label, -labelW / 2, 0, COLOR_LABEL_TEXT, true);
            pose.popPose();

            float maxValH = (h - 12.0f) / 8.0f;
            float valueScale = Math.min(requestedValueScale, Math.min(maxValW / Math.max(1, valueW), maxValH));
            pose.pushPose();
            pose.translate(centerX, y + 11.5f, 0);
            pose.scale(valueScale, valueScale, 1.0f);
            g.drawString(font, value, -valueW / 2, 0, COLOR_VALUE_YELLOW, true);
            pose.popPose();
        }
    }

    private static void drawBossSlot(
            GuiGraphics g,
            Minecraft mc,
            int x,
            int y,
            int w,
            int h,
            HudSyncPayload.BossEntry boss,
            int hudBaseX,
            int hudBaseY,
            float hudScale
    ) {
        drawInsetSlot(g, x, y, w, h);

        if (boss.defeated() && ModConfig.CLIENT.showDefeatedBorder.get()) {
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x3344FF55);
        }

        Entity entity = getOrCreateEntity(mc, boss.entityId());
        if (entity == null) {
            // Fallback label if entity ID is invalid or missing
            String fallback = boss.entityId().contains(":")
                    ? boss.entityId().substring(boss.entityId().indexOf(':') + 1)
                    : boss.entityId();
            if (fallback.length() > 6) fallback = fallback.substring(0, 6);
            int tw = mc.font.width(fallback);
            g.drawString(mc.font, fallback, x + (w - tw) / 2, y + (h - 8) / 2,
                    boss.defeated() ? COLOR_VALUE_YELLOW : 0xFFCCCCCC, true);
            return;
        }

        // Compute screen-space scissor bounds
        int scMinX = (int) Math.floor(hudBaseX + (x + 1) * hudScale);
        int scMinY = (int) Math.floor(hudBaseY + (y + 1) * hudScale);
        int scMaxX = (int) Math.ceil(hudBaseX + (x + w - 1) * hudScale);
        int scMaxY = (int) Math.ceil(hudBaseY + (y + h - 1) * hudScale);

        g.flush();
        g.enableScissor(scMinX, scMinY, scMaxX, scMaxY);

        renderBossEntityInSlot(g, mc, entity, boss, x, y, w, h);

        // If NOT defeated, apply a muted gray veil to match the desaturated silhouette look
        if (!boss.defeated()) {
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(0, 0, 200);
            g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0x828B8B8B);
            pose.popPose();
            g.flush();
        }

        g.disableScissor();
    }

    private static void renderBossEntityInSlot(
            GuiGraphics g,
            Minecraft mc,
            Entity entity,
            HudSyncPayload.BossEntry boss,
            int x,
            int y,
            int w,
            int h
    ) {
        String id = boss.entityId();
        float entityScale;
        float xOffset = 0.0f;
        float yOffset;
        float yawDeg = 140.0f;
        float pitchDeg = -28.0f;

        // Tuned top-down isometric presets for the 4 classic bosses to match the reference HUD
        switch (id) {
            case "minecraft:wither" -> {
                entityScale = 9.5f;
                xOffset = 0.0f;
                yOffset = 3.5f;
                yawDeg = 140.0f;
                pitchDeg = -28.0f;
            }
            case "minecraft:warden" -> {
                entityScale = 8.8f;
                xOffset = 0.0f;
                yOffset = -1.5f;
                yawDeg = 138.0f;
                pitchDeg = -30.0f;
            }
            case "minecraft:elder_guardian" -> {
                entityScale = 5.0f;
                xOffset = -6.5f;
                yOffset = -11.5f;
                yawDeg = 135.0f;
                pitchDeg = -30.0f;
            }
            case "minecraft:ender_dragon" -> {
                entityScale = 2.85f;
                xOffset = 1.0f;
                yOffset = -13.5f;
                yawDeg = -140.0f;
                pitchDeg = 22.0f;
            }
            default -> {
                float bbHeight = Math.max(0.8f, entity.getBbHeight());
                float bbWidth = Math.max(0.8f, entity.getBbWidth());
                float maxDim = Math.max(bbHeight, bbWidth * 1.15f);
                entityScale = (h * 0.72f) / maxDim;
                yOffset = 2.0f;
            }
        }

        if (boss.scaleOverride() > 0f) {
            entityScale *= boss.scaleOverride();
        }
        yOffset += boss.yOffsetOverride();

        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 0;
            living.yBodyRotO = 0;
            living.setYRot(0);
            living.yRotO = 0;
            living.setXRot(0);
            living.xRotO = 0;
            living.yHeadRot = 0;
            living.yHeadRotO = 0;
        }

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x + w / 2.0f + xOffset, y + h - 5.0f + yOffset, 50.0f);
        pose.scale(entityScale, entityScale, -entityScale);

        Quaternionf zFlip = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf xTilt = new Quaternionf().rotateX((float) Math.toRadians(pitchDeg));
        Quaternionf yRot = new Quaternionf().rotateY((float) Math.toRadians(yawDeg));
        zFlip.mul(xTilt);
        zFlip.mul(yRot);
        pose.mulPose(zFlip);

        Lighting.setupForEntityInInventory();
        EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
        dispatcher.overrideCameraOrientation(xTilt.conjugate(new Quaternionf()));
        dispatcher.setRenderShadow(false);

        if (!boss.defeated()) {
            RenderSystem.setShaderColor(0.38f, 0.38f, 0.38f, 1.0f);
        } else {
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }

        try {
            dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0f, 1.0f, pose, g.bufferSource(), 0x00F000F0);
            g.flush();
        } catch (Exception e) {
            FAILED_ENTITIES.put(id, true);
            HardcoreDuoHudMod.LOGGER.warn("Failed to render boss entity {} in HUD", id, e);
        } finally {
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
            dispatcher.setRenderShadow(true);
            pose.popPose();
            Lighting.setupFor3DItems();
        }
    }

    private static Entity getOrCreateEntity(Minecraft mc, String entityId) {
        if (FAILED_ENTITIES.containsKey(entityId)) {
            return null;
        }
        Entity cached = ENTITY_CACHE.get(entityId);
        if (cached != null) {
            return cached;
        }
        if (mc.level == null) {
            return null;
        }

        try {
            ResourceLocation rl = ResourceLocation.tryParse(entityId);
            if (rl == null || !BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
                FAILED_ENTITIES.put(entityId, true);
                return null;
            }
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(rl);
            Entity created = type.create(mc.level);
            if (created == null) {
                FAILED_ENTITIES.put(entityId, true);
                return null;
            }
            ENTITY_CACHE.put(entityId, created);
            return created;
        } catch (Exception e) {
            FAILED_ENTITIES.put(entityId, true);
            HardcoreDuoHudMod.LOGGER.warn("Could not instantiate entity {} for HUD preview", entityId, e);
            return null;
        }
    }

    private static String formatElapsedTime(long ticks, boolean omitZeroHours) {
        long totalSeconds = Math.max(0L, ticks / 20L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (omitZeroHours && hours == 0L) {
            return String.format("%02d:%02d", minutes, seconds);
        }
        return String.format("%d:%02d:%02d", hours, minutes, seconds);
    }
}
