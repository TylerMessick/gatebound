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
        s.dirty = true;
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
                    s.xp = 0;
                }))))
                .then(literal("points").then(literal("reset").executes(c -> on(c.getSource(), "Points given back", (p, s) -> { s.reserves = s.output = s.control = 0; s.points = s.level - 1; }))))
                .then(literal("technique").then(literal("none").executes(c -> on(c.getSource(), "No technique", (p, s) -> { s.technique = "none"; Shrine.refresh(p); })))
                        .then(literal("reroll").executes(c -> on(c.getSource(), "A new roll", (p, s) -> { s.technique = Techniques.roll(p.getRandom()); Shrine.refresh(p); })))
                        .then(argument("name", com.mojang.brigadier.arguments.StringArgumentType.word()).suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(Techniques.ALL, b)).executes(c -> on(c.getSource(), "Technique set", (p, s) -> {
                            String n = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "name");
                            if (Techniques.ALL.contains(n)) s.technique = n;
                            Shrine.refresh(p);
                        }))))
                .then(literal("cooldowns").executes(c -> on(c.getSource(), "Ready", (p, s) -> Shrine.ready(p))))
                .then(literal("energy").executes(c -> on(c.getSource(), "Full", (p, s) -> s.energy = s.max())))
                .then(literal("flash").executes(c -> on(c.getSource(), "The next charged hit is a Black Flash", (p, s) -> s.forceFlash = true)))
                .then(literal("color").then(literal("reroll").executes(c -> on(c.getSource(), "A new color", (p, s) -> s.color = Sorcerer.randomColor(p.getRandom()))))
                        .then(argument("red", IntegerArgumentType.integer(0, 255)).then(argument("green", IntegerArgumentType.integer(0, 255)).then(argument("blue", IntegerArgumentType.integer(0, 255)).executes(c -> on(c.getSource(), "Color set", (p, s) ->
                                s.color = Math.max(1, IntegerArgumentType.getInteger(c, "red") << 16 | IntegerArgumentType.getInteger(c, "green") << 8 | IntegerArgumentType.getInteger(c, "blue")))))))));
    }
}
