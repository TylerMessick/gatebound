package com.messickmedia.cursed;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

final class Commands {
    private Commands() {}

    private interface Do { void run(ServerPlayer p, Sorcerer s); }

    private static int on(CommandSourceStack c, String said, Do d) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = c.getPlayerOrException();
        Sorcerer s = Fight.data(p);
        d.run(p, s);
        if (Heaven.has(p)) s.flow = 0;
        s.dirty = s.path = true;
        Fight.body(p, s);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, Net.look(p, s));
        c.sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(literal("cursed").requires(c -> c.hasPermission(2))
                .then(literal("level").then(argument("n", IntegerArgumentType.integer(1, 100)).executes(c -> on(c.getSource(), "Level set", (p, s) -> {
                    int n = IntegerArgumentType.getInteger(c, "n");
                    s.points = Math.max(0, n - 1 - s.reserves - s.output - s.control);
                    if (n - 1 < s.reserves + s.output + s.control) { s.reserves = s.output = s.control = 0; s.points = n - 1; }
                    s.level = n;
                    s.rank = Sorcerer.rankFor(n);
                    s.path = true;
                    s.xp = 0;
                }))))
                .then(literal("points").then(literal("reset").executes(c -> on(c.getSource(), "Points given back", (p, s) -> { s.reserves = s.output = s.control = 0; s.points = s.level - 1; }))))
                .then(literal("technique").then(literal("none").executes(c -> on(c.getSource(), "No technique", (p, s) -> { s.technique = "none"; Tech.refresh(p); })))
                        .then(literal("reroll").executes(c -> on(c.getSource(), "A new roll", (p, s) -> { Techniques.roll(s, p.getRandom()); Tech.refresh(p); })))
                        .then(argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Techniques.ALL, b)).executes(c -> on(c.getSource(), "Technique set", (p, s) -> {
                            String n = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name");
                            if (Techniques.ALL.contains(n)) {
                                s.technique = n;
                                s.chosen = true;
                                s.eyes &= n.equals(Limitless.ID);
                            }
                            Tech.refresh(p);
                        }))))
                .then(literal("sixeyes").then(literal("on").executes(c -> on(c.getSource(), "Six Eyes", (p, s) -> { s.technique = Limitless.ID; s.eyes = true; Tech.refresh(p); })))
                        .then(literal("off").executes(c -> on(c.getSource(), "No Six Eyes", (p, s) -> { s.eyes = false; Tech.refresh(p); }))))
                .then(literal("jackpot").executes(c -> on(c.getSource(), "Jackpot", (p, s) -> { s.technique = Gamble.ID; s.eyes = false; Gamble.jackpot(p, 7); Tech.refresh(p); }))
                        .then(literal("off").executes(c -> on(c.getSource(), "The music stops", (p, s) -> { if (s.jackpot > 1) s.jackpot = 1; }))))
                .then(literal("curses").then(argument("wretch", IntegerArgumentType.integer(0, 40)).then(argument("gaunt", IntegerArgumentType.integer(0, 40)).then(argument("bellows", IntegerArgumentType.integer(0, 40)).executes(c -> on(c.getSource(), "Curses set", (p, s) -> { s.curses[0] = IntegerArgumentType.getInteger(c, "wretch"); s.curses[1] = IntegerArgumentType.getInteger(c, "gaunt"); s.curses[2] = IntegerArgumentType.getInteger(c, "bellows"); Tech.refresh(p); }))))))
                .then(literal("general").then(literal("tamed").executes(c -> on(c.getSource(), "The General answers to him", (p, s) -> s.tamed = true))).then(literal("wild").executes(c -> on(c.getSource(), "The General is nobody's", (p, s) -> s.tamed = false))))
                .then(literal("choose").executes(c -> on(c.getSource(), "Choose again", (p, s) -> s.chosen = false)))
                .then(literal("mastery").then(argument("level", IntegerArgumentType.integer(1, 5)).executes(c -> on(c.getSource(), "Mastery set", (p, s) -> { int n = IntegerArgumentType.getInteger(c, "level"); for (Kit k : Path.kits(s.technique)) java.util.Arrays.fill(s.mastery[k.ordinal()], n == 1 ? 0 : Path.NEEDS[n - 2]); Tech.refresh(p); }))))
                .then(literal("rank").then(argument("n", IntegerArgumentType.integer(0, 4)).executes(c -> on(c.getSource(), "Rank set", (p, s) -> s.rank = IntegerArgumentType.getInteger(c, "n")))))
                .then(literal("copied").then(literal("all").executes(c -> on(c.getSource(), "Rika has a piece of everything", (p, s) -> { s.copied.clear(); s.copied.addAll(Vow.LENT.keySet()); s.pick = 0; Tech.refresh(p); }))).then(literal("none").executes(c -> on(c.getSource(), "Nothing copied", (p, s) -> { s.copied.clear(); Tech.refresh(p); }))))
                .then(literal("souls").then(argument("n", IntegerArgumentType.integer(0, 10)).executes(c -> on(c.getSource(), "Souls set", (p, s) -> { s.souls = IntegerArgumentType.getInteger(c, "n"); Tech.refresh(p); }))))
                .then(literal("cooldowns").executes(c -> on(c.getSource(), "Ready", (p, s) -> Tech.ready(p))))
                .then(literal("energy").executes(c -> on(c.getSource(), "Full", (p, s) -> s.energy = s.max())))
                .then(literal("flash").executes(c -> on(c.getSource(), "The next charged hit is a Black Flash", (p, s) -> s.forceFlash = true)))
                .then(literal("color").then(literal("reroll").executes(c -> on(c.getSource(), "A new color", (p, s) -> s.color = Sorcerer.randomColor(p.getRandom()))))
                        .then(argument("red", IntegerArgumentType.integer(0, 255)).then(argument("green", IntegerArgumentType.integer(0, 255)).then(argument("blue", IntegerArgumentType.integer(0, 255)).executes(c -> on(c.getSource(), "Color set", (p, s) ->
                                s.color = Math.max(1, IntegerArgumentType.getInteger(c, "red") << 16 | IntegerArgumentType.getInteger(c, "green") << 8 | IntegerArgumentType.getInteger(c, "blue")))))))));
    }
}
