package com.example.npccircling;

import com.example.npccircling.ai.AttackSlotManager;
import com.example.npccircling.client.ClientHooks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(NpcCirclingMod.MODID)
public class NpcCirclingMod {
    public static final String MODID = "npccircling";

    public NpcCirclingMod() {
        CirclingNetwork.register();
        MinecraftForge.EVENT_BUS.register(new NpcGoalInjector());
        MinecraftForge.EVENT_BUS.addListener(AttackSlotManager::onServerStopped);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientHooks.init();
        }
    }
}
