package com.hardcoreduohud.client;

import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.HudSyncPayload;
import com.hardcoreduohud.network.ToggleBossPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Scrollable in-game Boss Checklist screen (opened with F8).
 * Shows the 4 main HUD bosses and all extra modpack/BetterMC bosses so players can
 * track progress and manually check/uncheck bosses at any time.
 */
public class BossChecklistScreen extends Screen {

    private static final int ROW_HEIGHT = 24;
    private static final int LIST_WIDTH = 280;

    private final Screen parent;
    private double scrollOffset = 0.0;

    private record DisplayRow(boolean isHeader, String headerText, HudSyncPayload.BossEntry boss) {}

    private List<DisplayRow> rows = List.of();

    public BossChecklistScreen(Screen parent) {
        super(Component.translatable("screen.hardcoreduohud.boss_checklist.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        rebuildRows();
        int btnY = this.height - 28;
        this.addRenderableWidget(Button.builder(getHudToggleLabel(), b -> {
                    HardcoreDuoHudClient.toggleHudEnabled(Minecraft.getInstance());
                    b.setMessage(getHudToggleLabel());
                })
                .bounds(this.width / 2 - 140, btnY, 134, 20)
                .build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(this.width / 2 + 6, btnY, 134, 20)
                .build());
    }

    private static Component getHudToggleLabel() {
        boolean enabled = ModConfig.CLIENT.hudEnabled.get();
        return Component.translatable(enabled
                ? "screen.hardcoreduohud.boss_checklist.hud_on"
                : "screen.hardcoreduohud.boss_checklist.hud_off");
    }

    private void rebuildRows() {
        List<DisplayRow> built = new ArrayList<>();
        List<HudSyncPayload.BossEntry> mainBosses = ClientHudState.getHudBosses();
        List<HudSyncPayload.BossEntry> extraBosses = ClientHudState.getExtraBosses();

        built.add(new DisplayRow(true, Component.translatable("screen.hardcoreduohud.boss_checklist.main_section").getString(), null));
        for (HudSyncPayload.BossEntry b : mainBosses) {
            built.add(new DisplayRow(false, null, b));
        }

        if (!extraBosses.isEmpty()) {
            built.add(new DisplayRow(true, Component.translatable("screen.hardcoreduohud.boss_checklist.extra_section").getString(), null));
            for (HudSyncPayload.BossEntry b : extraBosses) {
                built.add(new DisplayRow(false, null, b));
            }
        }
        this.rows = built;
    }

    private int getListTop() {
        return 42;
    }

    private int getListBottom() {
        return this.height - 36;
    }

    private int getListLeft() {
        return (this.width - LIST_WIDTH) / 2;
    }

    private int getMaxScroll() {
        int contentHeight = rows.size() * ROW_HEIGHT + 8;
        int visibleHeight = Math.max(1, getListBottom() - getListTop());
        return Math.max(0, contentHeight - visibleHeight);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        rebuildRows();
        super.render(g, mouseX, mouseY, partialTick);

        // Title & Progress Summary
        g.drawCenteredString(this.font, this.title, this.width / 2, 12, 0xFFFFFF);

        int total = ClientHudState.getHudBosses().size() + ClientHudState.getExtraBosses().size();
        int defeated = 0;
        for (HudSyncPayload.BossEntry b : ClientHudState.getHudBosses()) if (b.defeated()) defeated++;
        for (HudSyncPayload.BossEntry b : ClientHudState.getExtraBosses()) if (b.defeated()) defeated++;

        Component summary = Component.translatable("screen.hardcoreduohud.boss_checklist.progress", defeated, total)
                .withStyle(defeated == total && total > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW);
        g.drawCenteredString(this.font, summary, this.width / 2, 26, 0xFFFF55);

        int listLeft = getListLeft();
        int listRight = listLeft + LIST_WIDTH;
        int listTop = getListTop();
        int listBottom = getListBottom();

        // List container background
        g.fill(listLeft - 4, listTop - 2, listRight + 4, listBottom + 2, 0xAA101010);
        g.renderOutline(listLeft - 4, listTop - 2, LIST_WIDTH + 8, (listBottom - listTop) + 4, 0xFF555555);

        scrollOffset = Mth.clamp(scrollOffset, 0.0, getMaxScroll());

        g.enableScissor(listLeft - 2, listTop, listRight + 2, listBottom);

        int y = listTop + 4 - (int) scrollOffset;
        for (DisplayRow row : rows) {
            if (y + ROW_HEIGHT >= listTop && y <= listBottom) {
                if (row.isHeader()) {
                    g.drawString(this.font, row.headerText(), listLeft + 4, y + 7, 0xFFFFAA00, true);
                    g.fill(listLeft + 4, y + 18, listRight - 4, y + 19, 0x66FFFFFF);
                } else {
                    HudSyncPayload.BossEntry boss = row.boss();
                    boolean hovered = mouseX >= listLeft && mouseX <= listRight
                            && mouseY >= Math.max(listTop, y) && mouseY <= Math.min(listBottom, y + ROW_HEIGHT - 2);

                    int bgColor = boss.defeated()
                            ? (hovered ? 0xCC224A22 : 0xAA1A3A1A)
                            : (hovered ? 0xCC3A3A3A : 0xAA252525);
                    g.fill(listLeft + 2, y, listRight - 2, y + ROW_HEIGHT - 2, bgColor);
                    g.renderOutline(listLeft + 2, y, LIST_WIDTH - 4, ROW_HEIGHT - 2,
                            boss.defeated() ? 0xFF55FF55 : 0xFF555555);

                    // Checkbox box
                    int cbX = listLeft + 8;
                    int cbY = y + 5;
                    g.fill(cbX, cbY, cbX + 12, cbY + 12, 0xFF1A1A1A);
                    g.renderOutline(cbX, cbY, 12, 12, boss.defeated() ? 0xFF55FF55 : 0xFFAAAAAA);
                    if (boss.defeated()) {
                        g.drawCenteredString(this.font, "✔", cbX + 6, cbY + 2, 0xFF55FF55);
                    }

                    // Boss name + subtle ID
                    String displayName = resolveBossDisplayName(boss.entityId());
                    Component nameComp = boss.defeated()
                            ? Component.literal(displayName).withStyle(ChatFormatting.GREEN, ChatFormatting.STRIKETHROUGH)
                            : Component.literal(displayName).withStyle(ChatFormatting.WHITE);
                    g.drawString(this.font, nameComp, cbX + 18, y + 4, 0xFFFFFF, true);

                    String modTag = boss.entityId();
                    g.drawString(this.font, modTag, cbX + 18, y + 13, 0xFF888888, false);
                }
            }
            y += ROW_HEIGHT;
        }

        g.disableScissor();

        // Scrollbar if needed
        int maxScroll = getMaxScroll();
        if (maxScroll > 0) {
            int barHeight = Math.max(20, (listBottom - listTop) * (listBottom - listTop) / (rows.size() * ROW_HEIGHT + 8));
            int barY = listTop + (int) ((scrollOffset / maxScroll) * ((listBottom - listTop) - barHeight));
            g.fill(listRight + 6, listTop, listRight + 10, listBottom, 0x88000000);
            g.fill(listRight + 6, barY, listRight + 10, barY + barHeight, 0xFFCCCCCC);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int listLeft = getListLeft();
            int listRight = listLeft + LIST_WIDTH;
            int listTop = getListTop();
            int listBottom = getListBottom();

            if (mouseX >= listLeft && mouseX <= listRight && mouseY >= listTop && mouseY <= listBottom) {
                int y = listTop + 4 - (int) scrollOffset;
                for (DisplayRow row : rows) {
                    if (!row.isHeader() && mouseY >= y && mouseY <= y + ROW_HEIGHT - 2) {
                        HudSyncPayload.BossEntry boss = row.boss();
                        PacketDistributor.sendToServer(new ToggleBossPayload(boss.entityId(), !boss.defeated()));
                        return true;
                    }
                    y += ROW_HEIGHT;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scrollOffset = Mth.clamp(scrollOffset - scrollY * 18.0, 0.0, getMaxScroll());
        return true;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.parent);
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
