package com.meliutils;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Cliente -> servidor. loaded = "jar|ids|sha256", extra = "jar|sha256". */
public class ModsReportPacket {
    private static final int MAX = 600; // antes 300: ahora cada linea lleva un hash de 64 caracteres
    private final List<String> loaded;
    private final List<String> extra;

    public ModsReportPacket(List<String> loaded, List<String> extra) {
        this.loaded = loaded;
        this.extra = extra;
    }

    public static void encode(ModsReportPacket p, FriendlyByteBuf b) {
        b.writeCollection(p.loaded, (buf, s) -> buf.writeUtf(s, MAX));
        b.writeCollection(p.extra, (buf, s) -> buf.writeUtf(s, MAX));
    }

    public static ModsReportPacket decode(FriendlyByteBuf b) {
        List<String> l = b.readCollection(ArrayList::new, buf -> buf.readUtf(MAX));
        List<String> e = b.readCollection(ArrayList::new, buf -> buf.readUtf(MAX));
        return new ModsReportPacket(l, e);
    }

    public static void handle(ModsReportPacket p, Supplier<NetworkEvent.Context> ctx) {
        ServerPlayer sender = ctx.get().getSender();
        ctx.get().enqueueWork(() -> {
            if (sender != null) {
                ModsCheck.onReport(sender, p.loaded, p.extra);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
