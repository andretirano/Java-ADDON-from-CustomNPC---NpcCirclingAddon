package com.example.npccircling;

import com.example.npccircling.client.ClientHooks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/** REQUEST (client->server), SAVE (client->server), DATA (server->client). */
public class CirclingPacket {

    public enum Type { REQUEST, SAVE, DATA }

    public final Type type;
    public final int entityId;
    public final CompoundTag data;

    public CirclingPacket(Type type, int entityId, CompoundTag data) {
        this.type = type;
        this.entityId = entityId;
        this.data = data;
    }

    public static void encode(CirclingPacket p, FriendlyByteBuf buf) {
        buf.writeEnum(p.type);
        buf.writeVarInt(p.entityId);
        buf.writeNbt(p.data);
    }

    public static CirclingPacket decode(FriendlyByteBuf buf) {
        Type type = buf.readEnum(Type.class);
        int id = buf.readVarInt();
        CompoundTag tag = buf.readNbt();
        return new CirclingPacket(type, id, tag == null ? new CompoundTag() : tag);
    }

    public static void handle(CirclingPacket p, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            boolean onServer = ctx.getDirection().getReceptionSide().isServer();
            if (onServer && p.type != Type.DATA) {
                handleOnServer(p, ctx.getSender());
            } else if (!onServer && p.type == Type.DATA) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onData(p.entityId, p.data));
            }
        });
        ctx.setPacketHandled(true);
    }

    private static void handleOnServer(CirclingPacket p, ServerPlayer sender) {
        if (sender == null) return;
        Entity entity = sender.level().getEntity(p.entityId);
        if (entity == null || !NpcCompat.isNpc(entity)) return;
        if (sender.distanceToSqr(entity) > 128.0D * 128.0D) return;
        if (!(sender.isCreative() || sender.hasPermissions(2))) return;   // same spirit as the CustomNPCs wand

        if (p.type == Type.REQUEST) {
            CirclingSettings s = CirclingSettings.read(entity);
            CirclingNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sender),
                    new CirclingPacket(Type.DATA, p.entityId, s.toTag()));
        } else if (p.type == Type.SAVE) {
            CirclingSettings.fromTag(p.data).write(entity);
        }
    }
}
