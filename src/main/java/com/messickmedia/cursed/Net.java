package com.messickmedia.cursed;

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

    /** SLASH a roll b size c yaw n life. RING a radius n life. SHAKE a. BURST a power n cubes. FRAME a ticks n dark. STOP id n ticks.
     *  SPARK a size n style (0 blow, 1 the late one, 2 dying curse). FLASH a size. */
    public static final int SLASH = 0, RING = 1, SHAKE = 2, BURST = 3, FRAME = 4, STOP = 5, SPARK = 6, FLASH = 7, WEB = 8, BLAST = 9, DOMAIN = 10, RIPPLE = 11, BLINK = 12, VANISH = 13, CHAIN = 14, DOOR = 15, WARP = 16, REPEL = 17, GATE = 18, SWARM = 19, SERPENT = 20, RELIC = 21, EAT = 22, VORTEX = 23, WAVE = 24, JET = 25, SHELL = 26, TOW = 27, SURGE = 28, BEAST = 29, BOLTS = 30, SPIKES = 31;
    public static final int STRIKE = 0, HEAVY = 1, LAUNCH = 2, DASH = 3, STEP = 4, BLOCK = 5, FLOW = 6, SPEND = 7, TECH = 8, CHOOSE = 9;

    public record Cue(int kind, int id, double x, double y, double z, float a, float b, float c, int n, int color) implements CustomPacketPayload {
        public static final Type<Cue> TYPE = new Type<>(CursedFlow.id("cue"));
        public static final StreamCodec<FriendlyByteBuf, Cue> CODEC = StreamCodec.of((b, q) -> b.writeByte(q.kind).writeInt(q.id).writeDouble(q.x).writeDouble(q.y).writeDouble(q.z).writeFloat(q.a).writeFloat(q.b).writeFloat(q.c).writeInt(q.n).writeInt(q.color),
                b -> new Cue(b.readByte(), b.readInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readInt(), b.readInt()));

        public Type<Cue> type() { return TYPE; }
    }

    /** Somebody starts a move ("" ends it). */
    public record Pose(int id, String move) implements CustomPacketPayload {
        public static final Type<Pose> TYPE = new Type<>(CursedFlow.id("pose"));
        public static final StreamCodec<FriendlyByteBuf, Pose> CODEC = StreamCodec.of((b, q) -> { b.writeInt(q.id); b.writeUtf(q.move); }, b -> new Pose(b.readInt(), b.readUtf()));

        public Type<Pose> type() { return TYPE; }
    }

    /** What others can see of a sorcerer. */
    public record Look(int id, int flow, int color, int flags) implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(CursedFlow.id("look"));
        public static final StreamCodec<FriendlyByteBuf, Look> CODEC = StreamCodec.of((b, q) -> b.writeInt(q.id).writeByte(q.flow).writeInt(q.color).writeShort(q.flags), b -> new Look(b.readInt(), b.readByte(), b.readInt(), b.readShort()));

        public boolean zone() { return (flags & 1) != 0; }
        public boolean eyes() { return (flags & 2) != 0; }
        public boolean infinity() { return (flags & 4) != 0; }
        public boolean form() { return (flags & 64) != 0; }
        public boolean jackpot() { return (flags & 16) != 0; }
        public boolean rough() { return (flags & 32) != 0; }
        public boolean empty() { return (flags & 8) != 0; }

        public Type<Look> type() { return TYPE; }
    }

    /** Everything he knows about himself. */
    public record Self(int level, int xp, int points, int reserves, int output, int control, float energy, int flow, int color, int zone) implements CustomPacketPayload {
        public static final Type<Self> TYPE = new Type<>(CursedFlow.id("self"));
        public static final StreamCodec<FriendlyByteBuf, Self> CODEC = StreamCodec.of((b, q) -> { b.writeVarInt(q.level); b.writeVarInt(q.xp); b.writeVarInt(q.points); b.writeVarInt(q.reserves); b.writeVarInt(q.output); b.writeVarInt(q.control); b.writeFloat(q.energy); b.writeByte(q.flow); b.writeInt(q.color); b.writeVarInt(q.zone); },
                b -> new Self(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readFloat(), b.readByte(), b.readInt(), b.readVarInt()));

        public Type<Self> type() { return TYPE; }
    }

    /** How far he has come. Asks for his choice if he has not made it. */
    public record Way(boolean chosen, int technique, int rank, int[] feats, int[] kits, int[] mastery) implements CustomPacketPayload {
        public static final Type<Way> TYPE = new Type<>(CursedFlow.id("way"));
        public static final StreamCodec<FriendlyByteBuf, Way> CODEC = StreamCodec.of((b, q) -> { b.writeBoolean(q.chosen); b.writeVarInt(q.technique + 1); b.writeByte(q.rank); b.writeVarIntArray(q.feats); b.writeVarIntArray(q.kits); b.writeVarIntArray(q.mastery); },
                b -> new Way(b.readBoolean(), b.readVarInt() - 1, b.readByte(), b.readVarIntArray(), b.readVarIntArray(), b.readVarIntArray()));

        /** 1 to 5, or 0 if it is not one of his. */
        public int level(Kit k, int slot) {
            for (int i = 0; i < kits.length; i++) if (kits[i] == k.ordinal()) return Path.level(mastery[i * Kit.COUNT + slot]);
            return 0;
        }

        public Type<Way> type() { return TYPE; }
    }

    /** A straight cut: where it is, which way it faces and leans, and how fast it flies. */
    public record Cut(double x, double y, double z, float yaw, float pitch, float roll, float len, float width, float speed, int life, int color) implements CustomPacketPayload {
        public static final Type<Cut> TYPE = new Type<>(CursedFlow.id("cut"));
        public static final StreamCodec<FriendlyByteBuf, Cut> CODEC = StreamCodec.of((b, q) -> { b.writeDouble(q.x); b.writeDouble(q.y); b.writeDouble(q.z); b.writeFloat(q.yaw); b.writeFloat(q.pitch); b.writeFloat(q.roll); b.writeFloat(q.len); b.writeFloat(q.width); b.writeFloat(q.speed); b.writeByte(q.life); b.writeInt(q.color); },
                b -> new Cut(b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(), b.readByte(), b.readInt()));

        public Type<Cut> type() { return TYPE; }
    }

    /** The arrow of fire, from the hand until the BLAST that ends it. */
    public record Bolt(int id, double x, double y, double z, float vx, float vy, float vz, int life) implements CustomPacketPayload {
        public static final Type<Bolt> TYPE = new Type<>(CursedFlow.id("bolt"));
        public static final StreamCodec<FriendlyByteBuf, Bolt> CODEC = StreamCodec.of((b, q) -> { b.writeInt(q.id); b.writeDouble(q.x); b.writeDouble(q.y); b.writeDouble(q.z); b.writeFloat(q.vx); b.writeFloat(q.vy); b.writeFloat(q.vz); b.writeByte(q.life); },
                b -> new Bolt(b.readInt(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readFloat(), b.readFloat(), b.readByte()));

        public Type<Bolt> type() { return TYPE; }
    }

    /** What his technique can do right now. */
    public record Tech(int kit, int[] left, int[] full, int shut, int burnt, int chant, boolean infinity, int air, int jackpot, int souls) implements CustomPacketPayload {
        public static final Type<Tech> TYPE = new Type<>(CursedFlow.id("tech"));
        public static final StreamCodec<FriendlyByteBuf, Tech> CODEC = StreamCodec.of((b, q) -> { b.writeByte(q.kit); b.writeVarIntArray(q.left); b.writeVarIntArray(q.full); b.writeByte(q.shut); b.writeVarInt(q.burnt); b.writeVarInt(q.chant); b.writeBoolean(q.infinity); b.writeShort(q.air); b.writeVarInt(q.jackpot); b.writeVarInt(q.souls); },
                b -> new Tech(b.readByte(), b.readVarIntArray(), b.readVarIntArray(), b.readByte(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readShort(), b.readVarInt(), b.readVarInt()));

        public Kit moves() { return kit < 0 ? null : Kit.values()[kit]; }

        public Type<Tech> type() { return TYPE; }
    }

    /** What the machine shows. Phase 0 only changes the light; see Gamble for the others. */
    public record Reel(int phase, int[] digits, int ticks, int color, int scene, boolean win, int left, int boost) implements CustomPacketPayload {
        public static final Type<Reel> TYPE = new Type<>(CursedFlow.id("reel"));
        public static final StreamCodec<FriendlyByteBuf, Reel> CODEC = StreamCodec.of((b, q) -> { b.writeByte(q.phase); b.writeVarIntArray(q.digits); b.writeVarInt(q.ticks); b.writeByte(q.color); b.writeByte(q.scene); b.writeBoolean(q.win); b.writeByte(q.left); b.writeByte(q.boost); },
                b -> new Reel(b.readByte(), b.readVarIntArray(), b.readVarInt(), b.readByte(), b.readByte(), b.readBoolean(), b.readByte(), b.readByte()));

        public Type<Reel> type() { return TYPE; }
    }

    /** A sphere of Limitless, wherever it is this tick. Kind: 0 Blue, 1 Red, 2 Purple. */
    public record Orb(int id, int kind, double x, double y, double z, float size, boolean over) implements CustomPacketPayload {
        public static final Type<Orb> TYPE = new Type<>(CursedFlow.id("orb"));
        public static final StreamCodec<FriendlyByteBuf, Orb> CODEC = StreamCodec.of((b, q) -> { b.writeInt(q.id); b.writeByte(q.kind); b.writeDouble(q.x); b.writeDouble(q.y); b.writeDouble(q.z); b.writeFloat(q.size); b.writeBoolean(q.over); },
                b -> new Orb(b.readInt(), b.readByte(), b.readDouble(), b.readDouble(), b.readDouble(), b.readFloat(), b.readBoolean()));

        public Type<Orb> type() { return TYPE; }
    }

    public record Act(int what, int arg) implements CustomPacketPayload {
        public static final Type<Act> TYPE = new Type<>(CursedFlow.id("act"));
        public static final StreamCodec<FriendlyByteBuf, Act> CODEC = StreamCodec.of((b, q) -> b.writeByte(q.what).writeInt(q.arg), b -> new Act(b.readByte(), b.readInt()));

        public Type<Act> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("10");
        r.playToClient(Cue.TYPE, Cue.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.cue(q)));
        r.playToClient(Pose.TYPE, Pose.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.pose(q)));
        r.playToClient(Look.TYPE, Look.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.look(q)));
        r.playToClient(Self.TYPE, Self.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.self(q)));
        r.playToClient(Cut.TYPE, Cut.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.cut(q)));
        r.playToClient(Bolt.TYPE, Bolt.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.bolt(q)));
        r.playToClient(Reel.TYPE, Reel.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.reel(q)));
        r.playToClient(Orb.TYPE, Orb.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.orb(q)));
        r.playToClient(Way.TYPE, Way.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.way(q)));
        r.playToClient(Tech.TYPE, Tech.CODEC, (q, c) -> c.enqueueWork(() -> com.messickmedia.cursed.client.Fx.tech(q)));
        r.playToServer(Act.TYPE, Act.CODEC, (q, c) -> c.enqueueWork(() -> { if (c.player() instanceof ServerPlayer p) Fight.act(p, q.what(), q.arg()); }));
    }

    static void cue(ServerLevel l, int kind, int id, Vec3 at, double a, double b, double c, int n, int color) {
        PacketDistributor.sendToPlayersNear(l, null, at.x, at.y, at.z, 80, new Cue(kind, id, at.x, at.y, at.z, (float) a, (float) b, (float) c, n, color));
    }

    static void pose(ServerPlayer p, String move) { PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Pose(p.getId(), move)); }

    static Look look(ServerPlayer p, Sorcerer s) { return new Look(p.getId(), s.flow, s.color, (s.zone > 0 ? 1 : 0) | (s.eyes ? 2 : 0) | (com.messickmedia.cursed.Tech.state(p).infinity ? 4 : 0) | (Heaven.ID.equals(s.technique) ? 8 : 0) | (s.jackpot > 0 ? 16 : 0) | (Gamble.ID.equals(s.technique) ? 32 : 0) | (s.form > 0 ? 64 : 0)); }
}
