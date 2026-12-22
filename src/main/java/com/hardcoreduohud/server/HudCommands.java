package com.hardcoreduohud.server;

import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.data.PersistentRunState;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Locale;

public class HudCommands {

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(buildRoot("hardcorehud"));
        dispatcher.register(buildRoot("hdh"));
    }

    private LiteralArgumentBuilder<CommandSourceStack> buildRoot(String name) {
        return Commands.literal(name)
                .requires(source -> source.hasPermission(ModConfig.COMMON.commandPermissionLevel.get()))
                .then(Commands.literal("attempts")
                        .then(Commands.literal("set")
                                .then(Commands.argument("count", IntegerArgumentType.integer(1))
                                        .executes(ctx -> {
                                            int count = IntegerArgumentType.getInteger(ctx, "count");
                                            PersistentRunState s = RunTracker.getState();
                                            s.attempts = count;
                                            s.save();
                                            RunTracker.broadcastState(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(() -> Component.literal("Intentos establecidos en " + count), true);
                                            return 1;
                                        })))
                        .then(Commands.literal("add")
                                .then(Commands.argument("delta", IntegerArgumentType.integer())
                                        .executes(ctx -> {
                                            int delta = IntegerArgumentType.getInteger(ctx, "delta");
                                            PersistentRunState s = RunTracker.getState();
                                            s.attempts = Math.max(1, s.attempts + delta);
                                            s.save();
                                            RunTracker.broadcastState(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(() -> Component.literal("Intentos actualizados a " + s.attempts), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("timer")
                        .then(Commands.literal("start")
                                .executes(ctx -> {
                                    PersistentRunState s = RunTracker.getState();
                                    s.timerRunning = true;
                                    s.save();
                                    RunTracker.broadcastState(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Temporizador reanudado."), true);
                                    return 1;
                                }))
                        .then(Commands.literal("pause")
                                .executes(ctx -> {
                                    PersistentRunState s = RunTracker.getState();
                                    s.timerRunning = false;
                                    s.save();
                                    RunTracker.broadcastState(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Temporizador pausado."), true);
                                    return 1;
                                }))
                        .then(Commands.literal("reset")
                                .executes(ctx -> {
                                    PersistentRunState s = RunTracker.getState();
                                    s.elapsedTicks = 0;
                                    s.save();
                                    RunTracker.broadcastState(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Temporizador reiniciado a 0:00:00."), true);
                                    return 1;
                                }))
                        .then(Commands.literal("set")
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(0))
                                        .executes(ctx -> {
                                            int seconds = IntegerArgumentType.getInteger(ctx, "seconds");
                                            PersistentRunState s = RunTracker.getState();
                                            s.elapsedTicks = seconds * 20L;
                                            s.save();
                                            RunTracker.broadcastState(ctx.getSource().getServer());
                                            ctx.getSource().sendSuccess(() -> Component.literal("Temporizador establecido en " + seconds + " segundos."), true);
                                            return 1;
                                        }))))
                .then(Commands.literal("boss")
                        .then(Commands.literal("set")
                                .then(Commands.argument("entityId", StringArgumentType.string())
                                        .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                RunTracker.getAllConfiguredBosses().stream().map(RunTracker.ParsedBossConfig::entityId),
                                                builder))
                                        .then(Commands.argument("defeated", BoolArgumentType.bool())
                                                .executes(ctx -> {
                                                    String id = StringArgumentType.getString(ctx, "entityId").toLowerCase(Locale.ROOT);
                                                    boolean defeated = BoolArgumentType.getBool(ctx, "defeated");
                                                    PersistentRunState s = RunTracker.getState();
                                                    if (defeated) {
                                                        s.defeatedBosses.add(id);
                                                    } else {
                                                        s.defeatedBosses.remove(id);
                                                    }
                                                    s.save();
                                                    RunTracker.broadcastState(ctx.getSource().getServer());
                                                    ctx.getSource().sendSuccess(() -> Component.literal("Jefe " + id + " marcado como " + (defeated ? "derrotado" : "pendiente")), true);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("reset")
                                .executes(ctx -> {
                                    PersistentRunState s = RunTracker.getState();
                                    s.defeatedBosses.clear();
                                    s.save();
                                    RunTracker.broadcastState(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Todos los jefes reiniciados a pendiente."), true);
                                    return 1;
                                })))
                .then(Commands.literal("players")
                        .then(Commands.literal("set")
                                .then(Commands.argument("slot", IntegerArgumentType.integer(1, PersistentRunState.MAX_PLAYERS))
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .executes(ctx -> {
                                                    int slot = IntegerArgumentType.getInteger(ctx, "slot");
                                                    ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                                                    PersistentRunState s = RunTracker.getState();
                                                    while (s.players.size() < slot) {
                                                        s.players.add(new PersistentRunState.PlayerSlot("", ""));
                                                    }
                                                    s.players.set(slot - 1, new PersistentRunState.PlayerSlot(
                                                            p.getGameProfile().getName(),
                                                            p.getUUID().toString()
                                                    ));
                                                    s.save();
                                                    RunTracker.broadcastState(ctx.getSource().getServer());
                                                    ctx.getSource().sendSuccess(() -> Component.literal("Slot " + slot + " asignado a " + p.getGameProfile().getName()), true);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("swap")
                                .executes(ctx -> {
                                    PersistentRunState s = RunTracker.getState();
                                    if (s.players.size() >= 2) {
                                        PersistentRunState.PlayerSlot tmp = s.players.get(0);
                                        s.players.set(0, s.players.get(1));
                                        s.players.set(1, tmp);
                                        s.save();
                                        RunTracker.broadcastState(ctx.getSource().getServer());
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal("Posiciones de jugadores 1 y 2 intercambiadas."), true);
                                    return 1;
                                }))
                        .then(Commands.literal("clear")
                                .executes(ctx -> {
                                    PersistentRunState s = RunTracker.getState();
                                    s.players.clear();
                                    s.save();
                                    RunTracker.broadcastState(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Slots de jugadores vaciados. Se rellenarán automáticamente al entrar."), true);
                                    return 1;
                                })))
                .then(Commands.literal("newattempt")
                        .executes(ctx -> {
                            PersistentRunState s = RunTracker.getState();
                            s.attempts += 1;
                            s.elapsedTicks = 0;
                            s.defeatedBosses.clear();
                            s.timerRunning = true;
                            s.save();
                            RunTracker.broadcastState(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal("¡Nuevo intento #" + s.attempts + " iniciado!"), true);
                            return 1;
                        }))
                .then(Commands.literal("resetall")
                        .executes(ctx -> {
                            PersistentRunState s = RunTracker.getState();
                            s.attempts = 1;
                            s.elapsedTicks = 0;
                            s.defeatedBosses.clear();
                            for (PersistentRunState.PlayerSlot slot : s.players) {
                                slot.deaths = 0;
                                slot.bossesKilled = 0;
                                slot.mobsKilled = 0;
                                slot.timePlayedTicks = 0;
                                slot.bestRunTicks = 0;
                            }
                            s.timerRunning = true;
                            s.save();
                            RunTracker.broadcastState(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal("Progreso reiniciado por completo (Intento #1, 00:00, 0 muertes)."), true);
                            return 1;
                        }))
                .then(Commands.literal("resetworld")
                        .executes(ctx -> {
                            String triggerBy = ctx.getSource().getTextName();
                            RunTracker.scheduleWorldReset(ctx.getSource().getServer(), triggerBy);
                            return 1;
                        }))
                .then(Commands.literal("sync")
                        .executes(ctx -> {
                            RunTracker.broadcastState(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.literal("HUD sincronizado con todos los jugadores."), true);
                            return 1;
                        }));
    }
}
