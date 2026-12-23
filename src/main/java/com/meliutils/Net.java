package com.meliutils;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class Net {
    // Subido a "2": los paquetes cambiaron, asi un cliente con el mod viejo no puede entrar.
    private static final String V = "2";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("meliutils", "main"), () -> V, V::equals, V::equals);

    public static void register() {
        CH.messageBuilder(LockPacket.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(LockPacket::encode).decoder(LockPacket::decode).consumerMainThread(LockPacket::handle).add();
        CH.messageBuilder(ScanRequestPacket.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ScanRequestPacket::encode).decoder(ScanRequestPacket::decode).consumerMainThread(ScanRequestPacket::handle).add();
        CH.messageBuilder(ScanReportPacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ScanReportPacket::encode).decoder(ScanReportPacket::decode).consumerMainThread(ScanReportPacket::handle).add();
        CH.messageBuilder(ModsRequestPacket.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(ModsRequestPacket::encode).decoder(ModsRequestPacket::decode).consumerMainThread(ModsRequestPacket::handle).add();
        CH.messageBuilder(ModsReportPacket.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder(ModsReportPacket::encode).decoder(ModsReportPacket::decode).consumerMainThread(ModsReportPacket::handle).add();
        // nuevo
        CH.messageBuilder(GuardReportPacket.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder(GuardReportPacket::encode).decoder(GuardReportPacket::decode).consumerMainThread(GuardReportPacket::handle).add();
    }
}
