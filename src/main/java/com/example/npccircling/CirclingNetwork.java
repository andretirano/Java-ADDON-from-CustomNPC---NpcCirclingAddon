package com.example.npccircling;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CirclingNetwork {
    private static final String PROTOCOL = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(NpcCirclingMod.MODID, "main"),
            () -> PROTOCOL,
            NetworkRegistry.acceptMissingOr(PROTOCOL),
            NetworkRegistry.acceptMissingOr(PROTOCOL));

    private CirclingNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(0, CirclingPacket.class,
                CirclingPacket::encode, CirclingPacket::decode, CirclingPacket::handle);
    }
}
