package com.messickmedia.drownedmoon;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class Net {
    private Net() {}

    /** SLASH: a angle, b length, c width. RING: a radius. SHAKE: a trauma. POSE: id entity, n pose. BURST: a power, n cubes.
     *  DOMAIN: id caster, a yaw. FRAME: a ink frame ticks. */
    public static final int SLASH = 0, RING = 1, SHAKE = 2, POSE = 3, BURST = 4, DOMAIN = 5, FRAME = 6, COOLDOWN = 7;

    public record Cue(int kind, int id, double x, double y, double z, float a, float b, float c, int n) implements CustomPacketPayload {
        public static final Type<Cue> TYPE = new Type<>(DrownedMoon.id("cue"));
        public static final StreamCodec<FriendlyByteBuf, Cue> CODEC = StreamCodec.of((buf, q) -> {
            buf.writeByte(q.kind).writeInt(q.id).writeDouble(q.x).writeDouble(q.y).writeDouble(q.z).writeFloat(q.a).writeFloat(q.b).writeFloat(q.c).writeInt(q.n);
        }, buf -> new Cue(buf.readByte(), buf.readInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readInt()));

        public Type<Cue> type() {
            return TYPE;
        }
    }

    public record Cast(int slot) implements CustomPacketPayload {
        public static final Type<Cast> TYPE = new Type<>(DrownedMoon.id("cast"));
        public static final StreamCodec<FriendlyByteBuf, Cast> CODEC = StreamCodec.of((buf, q) -> buf.writeByte(q.slot), buf -> new Cast(buf.readByte()));

        public Type<Cast> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1");
        r.playToClient(Cue.TYPE, Cue.CODEC, (q, ctx) -> ctx.enqueueWork(() -> com.messickmedia.drownedmoon.client.Fx.cue(q)));
        r.playToServer(Cast.TYPE, Cast.CODEC, (q, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) Power.cast(p, q.slot());
        }));
    }

    static void send(ServerLevel l, int kind, int id, Vec3 at, double a, double b, double c, int n) {
        PacketDistributor.sendToPlayersNear(l, null, at.x, at.y, at.z, 96, new Cue(kind, id, at.x, at.y, at.z, (float) a, (float) b, (float) c, n));
    }
}
