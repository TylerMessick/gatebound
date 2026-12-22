package com.messickmedia.gatebound;

import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Net {
    private Net() {}

    public static final int AWAKEN = 0, LEVEL = 1, QUEST = 2, INFO = 3, SHAKE = 4, EVALUATE = 5, OFFER = 6;
    public static final int SPEND = 0, DODGE = 1, SKILL = 2, OFFER_REPLY = 3;

    /** Server to client: this player's hunter data. */
    public record Sync(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(Reg.id("sync"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = ByteBufCodecs.COMPOUND_TAG.map(Sync::new, Sync::data);

        public Type<Sync> type() {
            return TYPE;
        }
    }

    /** Server to client: a System window or banner. */
    public record Notice(int kind, String title, String body) implements CustomPacketPayload {
        public static final Type<Notice> TYPE = new Type<>(Reg.id("notice"));
        public static final StreamCodec<ByteBuf, Notice> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Notice::kind,
                ByteBufCodecs.STRING_UTF8, Notice::title, ByteBufCodecs.STRING_UTF8, Notice::body, Notice::new);

        public Type<Notice> type() {
            return TYPE;
        }
    }

    /** Server to client: mana and the two skill cooldowns, in ticks left. */
    public record Mana(int mana, int cd1, int cd2) implements CustomPacketPayload {
        public static final Type<Mana> TYPE = new Type<>(Reg.id("mana"));
        public static final StreamCodec<ByteBuf, Mana> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Mana::mana,
                ByteBufCodecs.VAR_INT, Mana::cd1, ByteBufCodecs.VAR_INT, Mana::cd2, Mana::new);

        public Type<Mana> type() {
            return TYPE;
        }
    }

    /** Client to server: spend a stat point, or dodge toward a yaw. */
    public record Action(int kind, int arg) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(Reg.id("action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::kind,
                ByteBufCodecs.VAR_INT, Action::arg, Action::new);

        public Type<Action> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToClient(Sync.TYPE, Sync.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.messickmedia.gatebound.client.ClientState.sync(p.data())));
        r.playToClient(Notice.TYPE, Notice.CODEC,
                (p, ctx) -> ctx.enqueueWork(() -> com.messickmedia.gatebound.client.ClientState.notice(p)));
        r.playToClient(Mana.TYPE, Mana.CODEC, (p, ctx) -> ctx.enqueueWork(() -> com.messickmedia.gatebound.client.ClientState.mana(p)));
        r.playToServer(Action.TYPE, Action.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (p.kind() == SPEND) Progress.spend(sp, p.arg());
            else if (p.kind() == DODGE) Combat.dodge(sp, p.arg());
            else if (p.kind() == SKILL) Skills.cast(sp, p.arg());
            else if (p.kind() == OFFER_REPLY) com.messickmedia.gatebound.world.Temple.reply(sp, p.arg() == 1);
        }));
    }

    public static void sync(ServerPlayer p) {
        CompoundTag tag = (CompoundTag) Hunter.CODEC.encodeStart(NbtOps.INSTANCE, Progress.of(p)).getOrThrow();
        PacketDistributor.sendToPlayer(p, new Sync(tag));
    }

    public static void shake(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.Vec3 at, double range) {
        for (ServerPlayer p : level.players()) if (p.position().distanceTo(at) < range) notice(p, SHAKE, "", "");
    }

    public static void notice(ServerPlayer p, int kind, String title, String body) {
        PacketDistributor.sendToPlayer(p, new Notice(kind, title, body));
    }
}
