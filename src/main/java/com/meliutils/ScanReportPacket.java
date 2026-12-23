package com.meliutils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public class ScanReportPacket {
    private final List<String> findings;

    public ScanReportPacket(List<String> findings) {
        this.findings = findings;
    }

    public static void encode(ScanReportPacket p, FriendlyByteBuf b) {
        b.writeCollection(p.findings, (buf, s) -> buf.writeUtf(s, 120));
    }

    public static ScanReportPacket decode(FriendlyByteBuf b) {
        return new ScanReportPacket(b.readCollection(ArrayList::new, buf -> buf.readUtf(120)));
    }

    public static void handle(ScanReportPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (sender != null) {
                AntiCheat.onReport(sender, p.findings);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
