package com.cursedtech.net;

import com.cursedtech.CursedTech;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

import java.util.ArrayList;
import java.util.List;

/** Full list of active domains in the receiver's world, with the receiver's trapped flag; exempt = barriers don't apply to the receiver. */
public record DomainStatePayload(List<Entry> domains, boolean exempt) implements CustomPayload {
    public record Entry(int id, double x, double y, double z, float radius, int type, boolean trapped, float hp) {}

    public static final CustomPayload.Id<DomainStatePayload> ID = new CustomPayload.Id<>(CursedTech.id("domains"));
    public static final PacketCodec<RegistryByteBuf, DomainStatePayload> CODEC = PacketCodec.of(DomainStatePayload::write, DomainStatePayload::read);

    private void write(RegistryByteBuf buf) {
        buf.writeVarInt(domains.size());
        for (Entry e : domains) {
            buf.writeVarInt(e.id());
            buf.writeDouble(e.x());
            buf.writeDouble(e.y());
            buf.writeDouble(e.z());
            buf.writeFloat(e.radius());
            buf.writeVarInt(e.type());
            buf.writeBoolean(e.trapped());
            buf.writeFloat(e.hp());
        }
        buf.writeBoolean(exempt);
    }

    private static DomainStatePayload read(RegistryByteBuf buf) {
        int n = buf.readVarInt();
        List<Entry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new Entry(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(),
                buf.readVarInt(), buf.readBoolean(), buf.readFloat()));
        }
        boolean exempt = buf.readBoolean();
        return new DomainStatePayload(list, exempt);
    }

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return ID;
    }
}
