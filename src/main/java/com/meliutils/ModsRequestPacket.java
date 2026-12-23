package com.meliutils;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public class ModsRequestPacket {
    public static void encode(ModsRequestPacket p, FriendlyByteBuf b) {
    }

    public static ModsRequestPacket decode(FriendlyByteBuf b) {
        return new ModsRequestPacket();
    }

    public static void handle(ModsRequestPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientMods.handle()));
        ctx.get().setPacketHandled(true);
    }
}
