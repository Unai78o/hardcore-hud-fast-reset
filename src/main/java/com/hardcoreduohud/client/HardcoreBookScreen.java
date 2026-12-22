package com.hardcoreduohud.client;

import com.hardcoreduohud.HardcoreDuoHudMod;
import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.HudSyncPayload;
import com.hardcoreduohud.network.ToggleBossPayload;
import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Pixel-art muted-purple & antique-gold Hardcore Guidebook UI (opened with F8):
 *   - Uses custom pixel-art atlas texture (textures/gui/hardcore_book.png)
 *   - Left parchment tabs with sepia+gold pixel-art icons (Bosses, Players, Settings)
 *   - Right swallowtail V-notched ribbon bookmark to close
 *   - Snappy 180ms unfold animation and responsive scaling across all screen resolutions
 */
public class HardcoreBookScreen extends Screen {

    private enum Tab {
        BOSSES,
        PLAYERS,
        SETTINGS
    }

    private static final ResourceLocation BOOK_TEX =
            ResourceLocation.fromNamespaceAndPath(HardcoreDuoHudMod.MOD_ID, "textures/gui/hardcore_book.png");

    private static final int TEX_W = 512;
    private static final int TEX_H = 256;

    private static final int BOOK_W = 356;
    private static final int BOOK_H = 224;
    private static final int PAGE_W = 142;
    private static final int PAGE_H = 182;
    private static final int BOSSES_PER_PAGE = 7;
    private static final long OPEN_ANIM_MS = 180L;

    // Warm Sepia Ink, Antique Gold & Muted Purple Accents
    private static final int COL_OUTLINE = 0xFF1A0F22;
    private static final int COL_GOLD_DARK = 0xFF885E1C;
    private static final int COL_GOLD_MID = 0xFFC49638;
    private static final int COL_GOLD_BRIGHT = 0xFFF2D470;
    private static final int COL_PARCHMENT = 0xFFF8EFD5;
    private static final int COL_PARCHMENT_MID = 0xFFEDE0BF;
    private static final int COL_PARCHMENT_SHADE = 0xFFE2D0A8;
    private static final int COL_PARCHMENT_BORDER = 0xFFC8B084;
    private static final int COL_INK = 0xFF3E2614;
    private static final int COL_INK_MUTED = 0xFF7D6348;
    private static final int COL_RULE = 0xFFB89E72;
    private static final int COL_GREEN_INK = 0xFF217A34;
    private static final int COL_RED_INK = 0xFFA62626;
    private static final int COL_PLUM_BTN = 0xFF56346E;
    private static final int COL_PLUM_BTN_HOVER = 0xFF6E448C;

    private final Screen parent;
    private Tab activeTab = Tab.BOSSES;
    private int extraBossPage = 0;
    private int playerSpreadPage = 0;
    private final long openTimeMs;

    private float bookScale = 1.0f;
    private float bookOriginX = 0.0f;
    private float bookOriginY = 0.0f;

    private final Map<String, RemotePlayer> previewPlayers = new HashMap<>();

    private record ClickBox(int x, int y, int w, int h, Runnable action) {
        boolean contains(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private final List<ClickBox> clickBoxes = new ArrayList<>();

    public HardcoreBookScreen(Screen parent) {
        super(Component.translatable("screen.hardcoreduohud.book.title"));
        this.parent = parent;
        this.openTimeMs = System.currentTimeMillis();
        playPageSound(1.05f);
    }

    private static void playPageSound(float pitch) {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pitch, 0.55f)
        );
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (HardcoreDuoHudClient.OPEN_CHECKLIST_KEY.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void computeBookTransform() {
        float availW = this.width * 0.84f;
        float availH = this.height * 0.82f;
        float scaleW = availW / (BOOK_W + 46.0f);
        float scaleH = availH / (BOOK_H + 12.0f);
        this.bookScale = Math.max(0.85f, Math.min(1.75f, Math.min(scaleW, scaleH)));
        this.bookOriginX = (this.width - BOOK_W * this.bookScale) / 2.0f + (4.0f * this.bookScale);
        this.bookOriginY = (this.height - BOOK_H * this.bookScale) / 2.0f;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        clickBoxes.clear();
        computeBookTransform();

        double localMouseX = (mouseX - bookOriginX) / bookScale;
        double localMouseY = (mouseY - bookOriginY) / bookScale;

        // Snappy 180ms unfold animation (ease-out cubic from spine)
        float rawProgress = Math.min(1.0f, Math.max(0.0f, (System.currentTimeMillis() - openTimeMs) / (float) OPEN_ANIM_MS));
        float ease = 1.0f - (float) Math.pow(1.0f - rawProgress, 3.0f);
        float animScaleX = 0.72f + 0.28f * ease;
        float animScaleY = 0.88f + 0.12f * ease;
        float animSlideY = (1.0f - ease) * 12.0f;

        Component hoveredTooltip = null;

        PoseStack pose = g.pose();
        pose.pushPose();
        float centerScreenX = bookOriginX + (BOOK_W * bookScale) / 2.0f;
        float centerScreenY = bookOriginY + (BOOK_H * bookScale) / 2.0f + animSlideY * bookScale;
        pose.translate(centerScreenX, centerScreenY, 0);
        pose.scale(bookScale * animScaleX, bookScale * animScaleY, 1.0f);
        pose.translate(-BOOK_W / 2.0f, -BOOK_H / 2.0f, 0);

        RenderSystem.enableBlend();

        // 1. Left Parchment Side Tabs (drawn slightly behind the leather cover edge, Alex's Mobs style)
        hoveredTooltip = drawSideTabs(g, localMouseX, localMouseY);

        // 2. Main Hand-Crafted Purple & Antique-Gold Book Texture
        g.blit(BOOK_TEX, 0, 0, 0, 0, BOOK_W, BOOK_H, TEX_W, TEX_H);

        // 3. Right Swallowtail V-Notched Close Ribbon Bookmark
        int ribX = BOOK_W - 14;
        int ribY = 24;
        boolean ribHover = localMouseX >= ribX && localMouseX <= ribX + 28 && localMouseY >= ribY && localMouseY <= ribY + 20;
        g.blit(BOOK_TEX, ribX, ribY, ribHover ? 396 : 360, 34, 28, 20, TEX_W, TEX_H);
        clickBoxes.add(new ClickBox(ribX, ribY, 28, 20, this::onClose));
        if (ribHover) {
            hoveredTooltip = Component.translatable("gui.done");
        }

        // 4. Active Tab Content across the two parchment pages
        int leftPageX = 24;
        int rightPageX = 190;
        int pageY = 20;

        switch (activeTab) {
            case BOSSES -> renderBossesTab(g, leftPageX, rightPageX, pageY, localMouseX, localMouseY);
            case PLAYERS -> renderPlayersTab(g, leftPageX, rightPageX, pageY, localMouseX, localMouseY);
            case SETTINGS -> renderSettingsTab(g, leftPageX, rightPageX, pageY, localMouseX, localMouseY);
        }

        pose.popPose();

        // Render hovered tab/ribbon tooltip in crisp screen space
        if (hoveredTooltip != null) {
            g.renderTooltip(this.font, hoveredTooltip, mouseX, mouseY);
        }
    }

    private Component drawSideTabs(GuiGraphics g, double mouseX, double mouseY) {
        Tab[] tabs = Tab.values();
        int[] iconU = {360, 380, 400};
        String[] tabKeys = {
                "screen.hardcoreduohud.book.tab_bosses",
                "screen.hardcoreduohud.book.tab_players",
                "screen.hardcoreduohud.book.tab_settings"
        };

        Component tooltip = null;
        int startY = 30;
        int stepY = 33;

        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            boolean selected = (tab == activeTab);
            int ty = startY + i * stepY;
            int tw = selected ? 30 : 26;
            int th = 28;
            int tx = selected ? -23 : -19;
            boolean hover = mouseX >= tx && mouseX <= tx + tw && mouseY >= ty && mouseY <= ty + th;

            if (!selected && hover) {
                tx -= 2; // subtle slide-out feedback on hover
            }

            // Blit parchment side tab sprite
            g.blit(BOOK_TEX, tx, ty, selected ? 390 : 360, 0, tw, th, TEX_W, TEX_H);

            // Blit 16x16 sepia + gold pixel-art icon centered inside the visible part of the tab
            int ix = tx + (selected ? 5 : 4);
            int iy = ty + 6;
            g.blit(BOOK_TEX, ix, iy, iconU[i], 62, 16, 16, TEX_W, TEX_H);

            final Tab targetTab = tab;
            clickBoxes.add(new ClickBox(tx, ty, tw, th, () -> {
                if (activeTab != targetTab) {
                    activeTab = targetTab;
                    playPageSound(1.15f);
                }
            }));

            if (hover) {
                tooltip = Component.translatable(tabKeys[i]);
            }
        }
        return tooltip;
    }

    // =========================================================================
    // TAB 1: BOSSES
    // =========================================================================
    private void renderBossesTab(GuiGraphics g, int leftX, int rightX, int pageY, double mouseX, double mouseY) {
        List<HudSyncPayload.BossEntry> mainBosses = ClientHudState.getHudBosses();
        List<HudSyncPayload.BossEntry> extraBosses = ClientHudState.getExtraBosses();

        int total = mainBosses.size() + extraBosses.size();
        int defeated = 0;
        for (HudSyncPayload.BossEntry b : mainBosses) if (b.defeated()) defeated++;
        for (HudSyncPayload.BossEntry b : extraBosses) if (b.defeated()) defeated++;

        // --- LEFT PAGE: Main HUD Bosses + Ornate Progress Bar ---
        drawPageHeader(g, leftX, pageY, Component.translatable("screen.hardcoreduohud.boss_checklist.main_section").getString());

        String progressStr = Component.translatable("screen.hardcoreduohud.boss_checklist.progress", defeated, total).getString();
        drawScaledInk(g, progressStr, leftX + PAGE_W / 2.0f, pageY + 21, 0.84f,
                defeated == total && total > 0 ? COL_GREEN_INK : COL_INK, true);

        int barX = leftX + 8;
        int barY = pageY + 32;
        int barW = PAGE_W - 16;
        int barH = 7;
        g.fill(barX, barY, barX + barW, barY + barH, COL_PARCHMENT_SHADE);
        g.renderOutline(barX, barY, barW, barH, COL_GOLD_DARK);
        if (total > 0 && defeated > 0) {
            int fillW = Math.round(((barW - 2) * defeated) / (float) total);
            g.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, 0xFF3FA34D);
            g.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + 2, 0xFF66CC75);
        }

        int rowY = pageY + 46;
        for (HudSyncPayload.BossEntry boss : mainBosses) {
            drawBossRow(g, leftX + 4, rowY, PAGE_W - 8, 22, boss, mouseX, mouseY);
            rowY += 25;
        }

        String hint = Component.translatable("screen.hardcoreduohud.book.click_to_toggle").getString();
        drawScaledInk(g, hint, leftX + PAGE_W / 2.0f, pageY + PAGE_H - 10, 0.66f, COL_INK_MUTED, true);

        // --- RIGHT PAGE: Paginated Extra / Modded Bosses ---
        drawPageHeader(g, rightX, pageY, Component.translatable("screen.hardcoreduohud.boss_checklist.extra_section").getString());

        if (extraBosses.isEmpty()) {
            String emptyMsg = Component.translatable("screen.hardcoreduohud.book.no_extra_bosses").getString();
            drawScaledInk(g, emptyMsg, rightX + PAGE_W / 2.0f, pageY + 82, 0.78f, COL_INK_MUTED, true);
        } else {
            int totalPages = Math.max(1, (extraBosses.size() + BOSSES_PER_PAGE - 1) / BOSSES_PER_PAGE);
            extraBossPage = Math.max(0, Math.min(extraBossPage, totalPages - 1));
            int startIdx = extraBossPage * BOSSES_PER_PAGE;
            int endIdx = Math.min(extraBosses.size(), startIdx + BOSSES_PER_PAGE);

            int ey = pageY + 21;
            for (int i = startIdx; i < endIdx; i++) {
                drawBossRow(g, rightX + 4, ey, PAGE_W - 8, 20, extraBosses.get(i), mouseX, mouseY);
                ey += 21;
            }

            if (totalPages > 1) {
                drawPageControls(g, rightX, pageY + PAGE_H - 12, extraBossPage, totalPages, mouseX, mouseY,
                        () -> { extraBossPage = Math.max(0, extraBossPage - 1); playPageSound(0.95f); },
                        () -> { extraBossPage = Math.min(totalPages - 1, extraBossPage + 1); playPageSound(1.05f); });
            }
        }
    }

    private void drawBossRow(GuiGraphics g, int x, int y, int w, int h, HudSyncPayload.BossEntry boss, double mouseX, double mouseY) {
        boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        int bg = boss.defeated()
                ? (hovered ? 0xDDCCE6C0 : 0xCCDAEBD0)
                : (hovered ? 0xDDE8D5AC : 0xAAF1E4C6);
        int border = boss.defeated() ? 0xFF4E9A4E : (hovered ? COL_GOLD_MID : COL_PARCHMENT_BORDER);

        g.fill(x, y, x + w, y + h, bg);
        g.fill(x + 1, y + 1, x + w - 1, y + 2, 0x44FFFFFF);
        g.renderOutline(x, y, w, h, border);

        int cbX = x + 5;
        int cbY = y + (h - 10) / 2;
        g.fill(cbX, cbY, cbX + 10, cbY + 10, COL_PARCHMENT);
        g.renderOutline(cbX, cbY, 10, 10, boss.defeated() ? COL_GREEN_INK : COL_RULE);
        if (boss.defeated()) {
            g.drawCenteredString(this.font, "\u2714", cbX + 5, cbY + 1, COL_GREEN_INK);
        }

        String displayName = resolveBossDisplayName(boss.entityId());
        float maxNameW = w - 24.0f;
        int nameW = this.font.width(displayName);
        float nameScale = Math.min(0.80f, maxNameW / Math.max(1, nameW));

        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(cbX + 14, y + 3.5f, 0);
        pose.scale(nameScale, nameScale, 1.0f);
        Component comp = boss.defeated()
                ? Component.literal(displayName).withStyle(ChatFormatting.STRIKETHROUGH)
                : Component.literal(displayName);
        g.drawString(this.font, comp, 0, 0, boss.defeated() ? COL_GREEN_INK : COL_INK, false);
        pose.popPose();

        String modTag = boss.entityId().contains(":") ? boss.entityId().substring(0, boss.entityId().indexOf(':')) : "minecraft";
        pose.pushPose();
        pose.translate(cbX + 14, y + h - 7.5f, 0);
        pose.scale(0.60f, 0.60f, 1.0f);
        g.drawString(this.font, modTag, 0, 0, COL_INK_MUTED, false);
        pose.popPose();

        clickBoxes.add(new ClickBox(x, y, w, h, () ->
                PacketDistributor.sendToServer(new ToggleBossPayload(boss.entityId(), !boss.defeated()))));
    }

    // =========================================================================
    // TAB 2: PLAYERS (1 player per page with illuminated portrait & stats)
    // =========================================================================
    private void renderPlayersTab(GuiGraphics g, int leftX, int rightX, int pageY, double mouseX, double mouseY) {
        List<HudSyncPayload.PlayerEntry> players = ClientHudState.getPlayers();
        if (players.isEmpty()) {
            drawPageHeader(g, leftX, pageY, Component.translatable("screen.hardcoreduohud.book.tab_players").getString());
            drawScaledInk(g, "---", leftX + PAGE_W / 2.0f, pageY + 84, 0.9f, COL_INK_MUTED, true);
            return;
        }

        int totalSpreads = Math.max(1, (players.size() + 1) / 2);
        playerSpreadPage = Math.max(0, Math.min(playerSpreadPage, totalSpreads - 1));

        int leftIndex = playerSpreadPage * 2;
        int rightIndex = leftIndex + 1;

        renderSinglePlayerPage(g, leftX, pageY, players.get(leftIndex), leftIndex + 1);
        if (rightIndex < players.size()) {
            renderSinglePlayerPage(g, rightX, pageY, players.get(rightIndex), rightIndex + 1);
        } else {
            drawPageHeader(g, rightX, pageY, Component.translatable("screen.hardcoreduohud.book.empty_slot").getString());
            drawScaledInk(g, Component.translatable("screen.hardcoreduohud.book.waiting_player").getString(),
                    rightX + PAGE_W / 2.0f, pageY + 86, 0.78f, COL_INK_MUTED, true);
        }

        if (totalSpreads > 1) {
            drawPageControls(g, rightX, pageY + PAGE_H - 12, playerSpreadPage, totalSpreads, mouseX, mouseY,
                    () -> { playerSpreadPage = Math.max(0, playerSpreadPage - 1); playPageSound(0.95f); },
                    () -> { playerSpreadPage = Math.min(totalSpreads - 1, playerSpreadPage + 1); playPageSound(1.05f); });
        }
    }

    private void renderSinglePlayerPage(GuiGraphics g, int pageX, int pageY, HudSyncPayload.PlayerEntry player, int slotNum) {
        String name = (player.name() == null || player.name().isBlank()) ? ("Player " + slotNum) : player.name();
        drawPageHeader(g, pageX, pageY, name);

        // Polaroid / Illuminated parchment portrait frame (inspired by reference image!)
        int boxW = 80;
        int boxH = 82;
        int boxX = pageX + (PAGE_W - boxW) / 2;
        int boxY = pageY + 20;

        // Crisp white-ivory matte border with antique gold trim
        g.fill(boxX - 2, boxY - 2, boxX + boxW + 2, boxY + boxH + 2, COL_PARCHMENT_BORDER);
        g.fill(boxX - 1, boxY - 1, boxX + boxW + 1, boxY + boxH + 1, 0xFFFFFAEC);
        g.fill(boxX + 2, boxY + 2, boxX + boxW - 2, boxY + boxH - 2, COL_PARCHMENT_SHADE);
        g.renderOutline(boxX + 2, boxY + 2, boxW - 4, boxH - 4, COL_GOLD_DARK);

        // Subtle shadow puddle beneath player's feet
        g.fill(boxX + 22, boxY + boxH - 11, boxX + boxW - 22, boxY + boxH - 7, 0x333A2210);

        // Gold corner rivets
        g.fill(boxX + 2, boxY + 2, boxX + 4, boxY + 4, COL_GOLD_BRIGHT);
        g.fill(boxX + boxW - 4, boxY + 2, boxX + boxW - 2, boxY + 4, COL_GOLD_BRIGHT);
        g.fill(boxX + 2, boxY + boxH - 4, boxX + 4, boxY + boxH - 2, COL_GOLD_MID);
        g.fill(boxX + boxW - 4, boxY + boxH - 4, boxX + boxW - 2, boxY + boxH - 2, COL_GOLD_MID);

        renderPlayerSkinModel(g, boxX, boxY, boxW, boxH, player);

        // Stats Ledger below the portrait
        int statY = boxY + boxH + 9;
        int labelX = pageX + 6;
        int valRightX = pageX + PAGE_W - 6;

        drawStatRow(g, labelX, valRightX, statY,
                Component.translatable("screen.hardcoreduohud.book.stat_deaths").getString(),
                String.valueOf(player.deaths()), COL_RED_INK);
        statY += 13;

        drawStatRow(g, labelX, valRightX, statY,
                Component.translatable("screen.hardcoreduohud.book.stat_bosses").getString(),
                String.valueOf(player.bossesKilled()), 0xFF9A6600);
        statY += 13;

        drawStatRow(g, labelX, valRightX, statY,
                Component.translatable("screen.hardcoreduohud.book.stat_mobs").getString(),
                String.valueOf(player.mobsKilled()), COL_INK);
        statY += 13;

        drawStatRow(g, labelX, valRightX, statY,
                Component.translatable("screen.hardcoreduohud.book.stat_time").getString(),
                formatDuration(player.timePlayedTicks()), COL_INK);
        statY += 13;

        drawStatRow(g, labelX, valRightX, statY,
                Component.translatable("screen.hardcoreduohud.book.stat_best_run").getString(),
                formatDuration(player.bestRunTicks()), COL_GREEN_INK);
    }

    private void drawStatRow(GuiGraphics g, int leftX, int rightX, int y, String label, String value, int valueColor) {
        PoseStack pose = g.pose();
        float scale = 0.78f;

        pose.pushPose();
        pose.translate(leftX, y, 0);
        pose.scale(scale, scale, 1.0f);
        g.drawString(this.font, label, 0, 0, COL_INK, false);
        pose.popPose();

        int vw = this.font.width(value);
        pose.pushPose();
        pose.translate(rightX - vw * scale, y, 0);
        pose.scale(scale, scale, 1.0f);
        g.drawString(this.font, value, 0, 0, valueColor, false);
        pose.popPose();
    }

    private void renderPlayerSkinModel(GuiGraphics g, int x, int y, int w, int h, HudSyncPayload.PlayerEntry player) {
        Minecraft mc = Minecraft.getInstance();
        RemotePlayer preview = getOrCreatePreviewPlayer(mc, player);

        if (preview != null) {
            g.flush();
            int scMinX = (int) Math.floor(bookOriginX + (x + 3) * bookScale);
            int scMinY = (int) Math.floor(bookOriginY + (y + 3) * bookScale);
            int scMaxX = (int) Math.ceil(bookOriginX + (x + w - 3) * bookScale);
            int scMaxY = (int) Math.ceil(bookOriginY + (y + h - 3) * bookScale);
            g.enableScissor(scMinX, scMinY, scMaxX, scMaxY);

            float angle = (float) ((System.currentTimeMillis() % 12000L) / 12000.0 * 360.0);
            preview.yBodyRot = 0;
            preview.yBodyRotO = 0;
            preview.setYRot(0);
            preview.yRotO = 0;
            preview.setXRot(0);
            preview.xRotO = 0;
            preview.yHeadRot = 0;
            preview.yHeadRotO = 0;

            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(x + w / 2.0f, y + h - 9.0f, 50.0f);
            pose.scale(31.0f, 31.0f, -31.0f);

            Quaternionf zFlip = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf xTilt = new Quaternionf().rotateX((float) Math.toRadians(-10.0));
            Quaternionf yRot = new Quaternionf().rotateY((float) Math.toRadians(160.0 + Math.sin(Math.toRadians(angle)) * 28.0));
            zFlip.mul(xTilt);
            zFlip.mul(yRot);
            pose.mulPose(zFlip);

            Lighting.setupForEntityInInventory();
            EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
            dispatcher.overrideCameraOrientation(xTilt.conjugate(new Quaternionf()));
            dispatcher.setRenderShadow(false);

            try {
                dispatcher.render(preview, 0.0, 0.0, 0.0, 0.0f, 1.0f, pose, g.bufferSource(), 0x00F000F0);
                g.flush();
            } catch (Exception ignored) {
            } finally {
                dispatcher.setRenderShadow(true);
                pose.popPose();
                Lighting.setupFor3DItems();
                g.disableScissor();
            }
            return;
        }

        PlayerSkin skin = resolveFallbackSkin(mc, player.name(), player.uuid());
        if (skin != null) {
            int headSize = 48;
            PlayerFaceRenderer.draw(g, skin, x + (w - headSize) / 2, y + (h - headSize) / 2, headSize);
        }
    }

    private RemotePlayer getOrCreatePreviewPlayer(Minecraft mc, HudSyncPayload.PlayerEntry player) {
        if (mc.level == null) return null;
        String key = (player.uuid() != null && !player.uuid().isBlank()) ? player.uuid() : player.name();
        if (key == null || key.isBlank()) return null;

        RemotePlayer existing = previewPlayers.get(key);
        if (existing != null && existing.level() == mc.level) {
            return existing;
        }

        try {
            UUID uuid = null;
            if (player.uuid() != null && !player.uuid().isBlank()) {
                try {
                    uuid = UUID.fromString(player.uuid());
                } catch (IllegalArgumentException ignored) {}
            }
            GameProfile profile = null;
            ClientPacketListener conn = mc.getConnection();
            if (conn != null) {
                if (uuid != null) {
                    PlayerInfo info = conn.getPlayerInfo(uuid);
                    if (info != null) profile = info.getProfile();
                }
                if (profile == null && player.name() != null) {
                    for (PlayerInfo info : conn.getOnlinePlayers()) {
                        if (info.getProfile().getName().equalsIgnoreCase(player.name())) {
                            profile = info.getProfile();
                            break;
                        }
                    }
                }
            }
            if (profile == null) {
                UUID fallbackId = uuid != null ? uuid : UUID.nameUUIDFromBytes((player.name() == null ? "Steve" : player.name()).getBytes());
                profile = new GameProfile(fallbackId, player.name() == null ? "Player" : player.name());
            }
            RemotePlayer created = new RemotePlayer((ClientLevel) mc.level, profile);
            previewPlayers.put(key, created);
            return created;
        } catch (Exception e) {
            return null;
        }
    }

    private static PlayerSkin resolveFallbackSkin(Minecraft mc, String name, String uuidStr) {
        UUID uuid = null;
        if (uuidStr != null && !uuidStr.isBlank()) {
            try {
                uuid = UUID.fromString(uuidStr);
            } catch (IllegalArgumentException ignored) {}
        }
        ClientPacketListener conn = mc.getConnection();
        if (conn != null && uuid != null) {
            PlayerInfo info = conn.getPlayerInfo(uuid);
            if (info != null) return info.getSkin();
        }
        if (uuid != null) {
            return DefaultPlayerSkin.get(uuid);
        }
        return DefaultPlayerSkin.get(UUID.nameUUIDFromBytes((name == null ? "Steve" : name).getBytes()));
    }

    // =========================================================================
    // TAB 3: SETTINGS (Direct HUD controls + Full NeoForge Config shortcut)
    // =========================================================================
    private void renderSettingsTab(GuiGraphics g, int leftX, int rightX, int pageY, double mouseX, double mouseY) {
        drawPageHeader(g, leftX, pageY, Component.translatable("screen.hardcoreduohud.book.settings_hud").getString());

        int sy = pageY + 20;
        int rowW = PAGE_W - 8;
        int rx = leftX + 4;

        sy = drawToggleSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.hudEnabled").getString(),
                ModConfig.CLIENT.hudEnabled.get(), mouseX, mouseY, () -> {
                    ModConfig.CLIENT.hudEnabled.set(!ModConfig.CLIENT.hudEnabled.get());
                    ModConfig.CLIENT_SPEC.save();
                });

        sy = drawCycleSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.hudAnchor").getString(),
                ModConfig.CLIENT.hudAnchor.get().name(), mouseX, mouseY, () -> {
                    ModConfig.HudAnchor cur = ModConfig.CLIENT.hudAnchor.get();
                    ModConfig.HudAnchor next = switch (cur) {
                        case TOP_LEFT -> ModConfig.HudAnchor.TOP_RIGHT;
                        case TOP_RIGHT -> ModConfig.HudAnchor.BOTTOM_RIGHT;
                        case BOTTOM_RIGHT -> ModConfig.HudAnchor.BOTTOM_LEFT;
                        case BOTTOM_LEFT -> ModConfig.HudAnchor.TOP_LEFT;
                    };
                    ModConfig.CLIENT.hudAnchor.set(next);
                    ModConfig.CLIENT_SPEC.save();
                });

        sy = drawStepperSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.hudScale").getString(),
                ModConfig.CLIENT.hudScale.get(), 0.05, 0.3, 3.0, mouseX, mouseY, val -> {
                    ModConfig.CLIENT.hudScale.set(val);
                    ModConfig.CLIENT_SPEC.save();
                });

        sy = drawToggleSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.autoScaleToWindow").getString(),
                ModConfig.CLIENT.autoScaleToWindow.get(), mouseX, mouseY, () -> {
                    ModConfig.CLIENT.autoScaleToWindow.set(!ModConfig.CLIENT.autoScaleToWindow.get());
                    ModConfig.CLIENT_SPEC.save();
                });

        sy = drawStepperSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.timerTextScale").getString(),
                ModConfig.CLIENT.timerTextScale.get(), 0.05, 0.5, 2.5, mouseX, mouseY, val -> {
                    ModConfig.CLIENT.timerTextScale.set(val);
                    ModConfig.CLIENT_SPEC.save();
                });

        sy = drawStepperSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.triesTextScale").getString(),
                ModConfig.CLIENT.triesTextScale.get(), 0.05, 0.5, 2.5, mouseX, mouseY, val -> {
                    ModConfig.CLIENT.triesTextScale.set(val);
                    ModConfig.CLIENT_SPEC.save();
                });

        sy = drawToggleSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.compactStatStyle").getString(),
                ModConfig.CLIENT.compactStatStyle.get(), mouseX, mouseY, () -> {
                    ModConfig.CLIENT.compactStatStyle.set(!ModConfig.CLIENT.compactStatStyle.get());
                    ModConfig.CLIENT_SPEC.save();
                });

        drawToggleSetting(g, rx, sy, rowW,
                Component.translatable("hardcoreduohud.configuration.clearMinimapOnReset").getString(),
                ModConfig.CLIENT.clearMinimapOnReset.get(), mouseX, mouseY, () -> {
                    ModConfig.CLIENT.clearMinimapOnReset.set(!ModConfig.CLIENT.clearMinimapOnReset.get());
                    ModConfig.CLIENT_SPEC.save();
                });

        // --- RIGHT PAGE: Muted-Purple & Gold Advanced Config Button + Reference ---
        drawPageHeader(g, rightX, pageY, Component.translatable("screen.hardcoreduohud.book.settings_advanced").getString());

        int btnX = rightX + 8;
        int btnY = pageY + 24;
        int btnW = PAGE_W - 16;
        int btnH = 22;
        boolean btnHover = mouseX >= btnX && mouseX <= btnX + btnW && mouseY >= btnY && mouseY <= btnY + btnH;
        g.fill(btnX, btnY, btnX + btnW, btnY + btnH, COL_OUTLINE);
        g.fill(btnX + 1, btnY + 1, btnX + btnW - 1, btnY + btnH - 1, btnHover ? COL_PLUM_BTN_HOVER : COL_PLUM_BTN);
        g.fill(btnX + 1, btnY + 1, btnX + btnW - 1, btnY + 2, btnHover ? COL_GOLD_BRIGHT : COL_GOLD_MID);
        g.fill(btnX + 1, btnY + btnH - 2, btnX + btnW - 1, btnY + btnH - 1, COL_GOLD_DARK);
        String advLabel = Component.translatable("screen.hardcoreduohud.book.open_full_config").getString();
        drawScaledText(g, advLabel, btnX + btnW / 2.0f, btnY + 7.5f, 0.76f, 0xFFFFF6DE, true, true);
        clickBoxes.add(new ClickBox(btnX, btnY, btnW, btnH, () -> HardcoreDuoHudClient.openConfigScreen(this)));

        int infoY = btnY + 32;
        drawScaledInk(g, Component.translatable("screen.hardcoreduohud.book.controls_header").getString(),
                rightX + 8, infoY, 0.82f, COL_INK, false);
        g.fill(rightX + 8, infoY + 9, rightX + PAGE_W - 8, infoY + 10, COL_RULE);
        infoY += 14;

        String[] shortcuts = {
                "F8  - " + Component.translatable("key.hardcoreduohud.open_checklist").getString(),
                "F9  - " + Component.translatable("key.hardcoreduohud.toggle_hud").getString(),
                "F10 - " + Component.translatable("key.hardcoreduohud.cycle_anchor").getString()
        };
        for (String line : shortcuts) {
            drawTrimmedMuted(g, line, rightX + 8, infoY, PAGE_W - 16);
            infoY += 11;
        }

        infoY += 7;
        drawScaledInk(g, Component.translatable("screen.hardcoreduohud.book.commands_header").getString(),
                rightX + 8, infoY, 0.82f, COL_INK, false);
        g.fill(rightX + 8, infoY + 9, rightX + PAGE_W - 8, infoY + 10, COL_RULE);
        infoY += 14;

        String[] cmds = {
                "/hdh resetworld",
                "/hdh resetall",
                "/hdh players swap",
                "/hdh attempts set <n>"
        };
        for (String cmd : cmds) {
            drawTrimmedMuted(g, cmd, rightX + 8, infoY, PAGE_W - 16);
            infoY += 11;
        }
    }

    private int drawToggleSetting(GuiGraphics g, int x, int y, int w, String label, boolean val,
                                  double mouseX, double mouseY, Runnable onToggle) {
        int h = 18;
        drawTrimmedLabel(g, label, x + 2, y + 5, w - 36);

        int bx = x + w - 30;
        int by = y + 2;
        int bw = 28;
        int bh = 13;
        boolean hover = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;
        int col = val ? (hover ? 0xFF3E9450 : 0xFF2E7843) : (hover ? 0xFFA63D4E : 0xFF7D2E3C);
        g.fill(bx, by, bx + bw, by + bh, COL_OUTLINE);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, col);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, val ? COL_GOLD_MID : 0x33FFFFFF);
        drawScaledText(g, val ? "ON" : "OFF", bx + bw / 2.0f, by + 3.5f, 0.70f, 0xFFFFFFFF, true, true);

        clickBoxes.add(new ClickBox(bx, by, bw, bh, onToggle));
        return y + h + 2;
    }

    private int drawCycleSetting(GuiGraphics g, int x, int y, int w, String label, String val,
                                 double mouseX, double mouseY, Runnable onCycle) {
        int h = 18;
        drawTrimmedLabel(g, label, x + 2, y + 5, w - 58);

        int bx = x + w - 54;
        int by = y + 2;
        int bw = 52;
        int bh = 13;
        boolean hover = mouseX >= bx && mouseX <= bx + bw && mouseY >= by && mouseY <= by + bh;
        g.fill(bx, by, bx + bw, by + bh, hover ? 0xFFE6D1A5 : COL_PARCHMENT_SHADE);
        g.fill(bx + 1, by + 1, bx + bw - 1, by + 2, 0x44FFFFFF);
        g.renderOutline(bx, by, bw, bh, hover ? COL_GOLD_MID : COL_RULE);
        drawScaledText(g, val, bx + bw / 2.0f, by + 3.8f, 0.60f, COL_INK, true, false);

        clickBoxes.add(new ClickBox(bx, by, bw, bh, onCycle));
        return y + h + 2;
    }

    private int drawStepperSetting(GuiGraphics g, int x, int y, int w, String label, double current,
                                   double step, double min, double max, double mouseX, double mouseY,
                                   java.util.function.DoubleConsumer onChange) {
        int h = 18;
        drawTrimmedLabel(g, label, x + 2, y + 5, w - 56);

        int minusX = x + w - 52;
        int by = y + 2;
        int btnW = 13;
        int bh = 13;
        int plusX = x + w - 15;

        boolean mHover = mouseX >= minusX && mouseX <= minusX + btnW && mouseY >= by && mouseY <= by + bh;
        g.fill(minusX, by, minusX + btnW, by + bh, mHover ? 0xFFE6D1A5 : COL_PARCHMENT_SHADE);
        g.renderOutline(minusX, by, btnW, bh, mHover ? COL_GOLD_MID : COL_RULE);
        drawScaledText(g, "-", minusX + btnW / 2.0f, by + 3.0f, 0.8f, COL_INK, true, false);
        clickBoxes.add(new ClickBox(minusX, by, btnW, bh, () -> {
            double next = Math.max(min, Math.round((current - step) * 100.0) / 100.0);
            onChange.accept(next);
        }));

        String valStr = String.format(Locale.ROOT, "%.2f", current);
        drawScaledText(g, valStr, (minusX + btnW + plusX) / 2.0f, by + 3.5f, 0.70f, COL_INK, true, false);

        boolean pHover = mouseX >= plusX && mouseX <= plusX + btnW && mouseY >= by && mouseY <= by + bh;
        g.fill(plusX, by, plusX + btnW, by + bh, pHover ? 0xFFE6D1A5 : COL_PARCHMENT_SHADE);
        g.renderOutline(plusX, by, btnW, bh, pHover ? COL_GOLD_MID : COL_RULE);
        drawScaledText(g, "+", plusX + btnW / 2.0f, by + 3.0f, 0.8f, COL_INK, true, false);
        clickBoxes.add(new ClickBox(plusX, by, btnW, bh, () -> {
            double next = Math.min(max, Math.round((current + step) * 100.0) / 100.0);
            onChange.accept(next);
        }));

        return y + h + 2;
    }

    private void drawTrimmedLabel(GuiGraphics g, String label, int x, int y, float maxWidth) {
        int lw = this.font.width(label);
        float scale = Math.min(0.70f, maxWidth / Math.max(1, lw));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1.0f);
        g.drawString(this.font, label, 0, 0, COL_INK, false);
        pose.popPose();
    }

    private void drawTrimmedMuted(GuiGraphics g, String label, int x, int y, float maxWidth) {
        int lw = this.font.width(label);
        float scale = Math.min(0.68f, maxWidth / Math.max(1, lw));
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1.0f);
        g.drawString(this.font, label, 0, 0, COL_INK_MUTED, false);
        pose.popPose();
    }

    // =========================================================================
    // SHARED BOOK HELPERS
    // =========================================================================
    private void drawPageHeader(GuiGraphics g, int pageX, int pageY, String title) {
        int tw = this.font.width(title);
        float scale = Math.min(0.92f, (PAGE_W - 14.0f) / Math.max(1, tw));
        float cx = pageX + PAGE_W / 2.0f;
        drawScaledInk(g, title, cx, pageY + 2, scale, COL_INK, true);

        int lineY = pageY + 13;
        int midX = pageX + PAGE_W / 2;
        g.fill(pageX + 8, lineY, midX - 5, lineY + 1, COL_RULE);
        g.fill(midX + 6, lineY, pageX + PAGE_W - 8, lineY + 1, COL_RULE);
        g.fill(pageX + 8, lineY - 1, pageX + 10, lineY + 2, COL_GOLD_MID);
        g.fill(pageX + PAGE_W - 10, lineY - 1, pageX + PAGE_W - 8, lineY + 2, COL_GOLD_MID);

        g.fill(midX, lineY - 2, midX + 1, lineY + 3, COL_GOLD_DARK);
        g.fill(midX - 2, lineY, midX + 3, lineY + 1, COL_GOLD_DARK);
        g.fill(midX - 1, lineY - 1, midX + 2, lineY + 2, COL_GOLD_MID);
        g.fill(midX, lineY, midX + 1, lineY + 1, COL_GOLD_BRIGHT);
    }

    private void drawPageControls(GuiGraphics g, int pageX, int y, int curPage, int totalPages,
                                  double mouseX, double mouseY, Runnable onPrev, Runnable onNext) {
        int prevX = pageX + 8;
        int nextX = pageX + PAGE_W - 26;
        int bw = 18;
        int bh = 13;

        if (curPage > 0) {
            boolean hover = mouseX >= prevX && mouseX <= prevX + bw && mouseY >= y && mouseY <= y + bh;
            g.fill(prevX, y, prevX + bw, y + bh, hover ? 0xFFE6D1A5 : COL_PARCHMENT_SHADE);
            g.renderOutline(prevX, y, bw, bh, hover ? COL_GOLD_MID : COL_RULE);
            drawScaledText(g, "<", prevX + bw / 2.0f, y + 3.0f, 0.8f, COL_INK, true, false);
            clickBoxes.add(new ClickBox(prevX, y, bw, bh, onPrev));
        }

        String pageIndicator = (curPage + 1) + " / " + totalPages;
        drawScaledInk(g, pageIndicator, pageX + PAGE_W / 2.0f, y + 3.5f, 0.72f, COL_INK_MUTED, true);

        if (curPage < totalPages - 1) {
            boolean hover = mouseX >= nextX && mouseX <= nextX + bw && mouseY >= y && mouseY <= y + bh;
            g.fill(nextX, y, nextX + bw, y + bh, hover ? 0xFFE6D1A5 : COL_PARCHMENT_SHADE);
            g.renderOutline(nextX, y, bw, bh, hover ? COL_GOLD_MID : COL_RULE);
            drawScaledText(g, ">", nextX + bw / 2.0f, y + 3.0f, 0.8f, COL_INK, true, false);
            clickBoxes.add(new ClickBox(nextX, y, bw, bh, onNext));
        }
    }

    private void drawScaledInk(GuiGraphics g, String text, float x, float y, float scale, int color, boolean centered) {
        drawScaledText(g, text, x, y, scale, color, centered, false);
    }

    private void drawScaledText(GuiGraphics g, String text, float x, float y, float scale, int color, boolean centered, boolean shadow) {
        int tw = this.font.width(text);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(scale, scale, 1.0f);
        g.drawString(this.font, text, centered ? -tw / 2 : 0, 0, color, shadow);
        pose.popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            double localX = (mouseX - bookOriginX) / bookScale;
            double localY = (mouseY - bookOriginY) / bookScale;
            for (int i = clickBoxes.size() - 1; i >= 0; i--) {
                ClickBox box = clickBoxes.get(i);
                if (box.contains(localX, localY)) {
                    box.action().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (activeTab == Tab.BOSSES) {
            int totalPages = Math.max(1, (ClientHudState.getExtraBosses().size() + BOSSES_PER_PAGE - 1) / BOSSES_PER_PAGE);
            if (scrollY < 0 && extraBossPage < totalPages - 1) {
                extraBossPage++;
                playPageSound(1.05f);
                return true;
            } else if (scrollY > 0 && extraBossPage > 0) {
                extraBossPage--;
                playPageSound(0.95f);
                return true;
            }
        } else if (activeTab == Tab.PLAYERS) {
            int totalSpreads = Math.max(1, (ClientHudState.getPlayers().size() + 1) / 2);
            if (scrollY < 0 && playerSpreadPage < totalSpreads - 1) {
                playerSpreadPage++;
                playPageSound(1.05f);
                return true;
            } else if (scrollY > 0 && playerSpreadPage > 0) {
                playerSpreadPage--;
                playPageSound(0.95f);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        previewPlayers.clear();
        Minecraft.getInstance().setScreen(this.parent);
    }

    private static String formatDuration(long ticks) {
        long totalSeconds = Math.max(0L, ticks / 20L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (hours == 0L) {
            return String.format("%02d:%02d", minutes, seconds);
        }
        return String.format("%d:%02d:%02d", hours, minutes, seconds);
    }

    private static String resolveBossDisplayName(String entityId) {
        ResourceLocation rl = ResourceLocation.tryParse(entityId);
        if (rl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(rl);
            return type.getDescription().getString();
        }
        String raw = entityId.contains(":") ? entityId.substring(entityId.indexOf(':') + 1) : entityId;
        String[] parts = raw.split("_");
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }
}
