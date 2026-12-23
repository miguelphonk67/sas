package com.meliutils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cliente -> servidor: latido periodico del guard. Lista vacia = todo limpio. */
public class GuardReportPacket {
    private final List<String> findings;

    public GuardReportPacket(List<String> findings) {
        this.findings = findings;
    }

    public static void encode(GuardReportPacket p, FriendlyByteBuf b) {
        b.writeCollection(p.findings, (buf, s) -> buf.writeUtf(s, 120));
    }

    public static GuardReportPacket decode(FriendlyByteBuf b) {
        return new GuardReportPacket(b.readCollection(ArrayList::new, buf -> buf.readUtf(120)));
    }

    public static void handle(GuardReportPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (sender != null) {
                GuardMonitor.onReport(sender, p.findings);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
