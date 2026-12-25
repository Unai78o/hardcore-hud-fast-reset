package com.hardcoreduohud;

import com.hardcoreduohud.client.HardcoreDuoHudClient;
import com.hardcoreduohud.config.ModConfig;
import com.hardcoreduohud.network.HudNet;
import com.hardcoreduohud.server.HudCommands;
import com.hardcoreduohud.server.RunTracker;
import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(HardcoreDuoHudMod.MOD_ID)
public class HardcoreDuoHudMod {

    public static final String MOD_ID = "hardcoreduohud";
    public static final Logger LOGGER = LogUtils.getLogger();

    public HardcoreDuoHudMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON, ModConfig.COMMON_SPEC);
        ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.CLIENT, ModConfig.CLIENT_SPEC);

        HudNet.register();

        MinecraftForge.EVENT_BUS.register(new RunTracker());
        MinecraftForge.EVENT_BUS.addListener(HudCommands::onRegisterCommands);

        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> HardcoreDuoHudClient.init(modEventBus));
    }
}
