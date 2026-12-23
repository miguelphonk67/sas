package com.meliutils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Servidor -> cliente: palabras a buscar + politica del guard. intervalSeconds = 0 desactiva el guard. */
public class ScanRequestPacket {
    private final List<String> keywords;
    private final String action;
    private final int intervalSeconds;
    private final List<String> allowedAgents;

    public ScanRequestPacket(List<String> keywords, String action, int intervalSeconds, List<String> allowedAgents) {
        this.keywords = keywords;
        this.action = action;
        this.intervalSeconds = intervalSeconds;
        this.allowedAgents = allowedAgents;
    }

    public static void encode(ScanRequestPacket p, FriendlyByteBuf b) {
        b.writeCollection(p.keywords, (buf, s) -> buf.writeUtf(s, 64));
        b.writeUtf(p.action, 16);
        b.writeVarInt(p.intervalSeconds);
        b.writeCollection(p.allowedAgents, (buf, s) -> buf.writeUtf(s, 64));
    }

    public static ScanRequestPacket decode(FriendlyByteBuf b) {
        List<String> kws = b.readCollection(ArrayList::new, buf -> buf.readUtf(64));
        String action = b.readUtf(16);
        int interval = b.readVarInt();
        List<String> agents = b.readCollection(ArrayList::new, buf -> buf.readUtf(64));
        return new ScanRequestPacket(kws, action, interval, agents);
    }

    public static void handle(ScanRequestPacket p, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            ClientScanner.handle(p.keywords);
            if (p.intervalSeconds > 0) {
                ClientGuard.start(p.keywords, p.action, p.intervalSeconds, p.allowedAgents);
            }
        }));
        ctx.get().setPacketHandled(true);
    }
}
