package com.messickmedia.cursed;

import java.util.function.Supplier;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import com.messickmedia.cursed.curse.Curse;

@Mod(CursedFlow.ID)
public final class CursedFlow {
    public static final String ID = "cursedflow";
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ID);
    private static final DeferredRegister<AttachmentType<?>> DATA = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);

    public static final Supplier<AttachmentType<Sorcerer>> SORCERER = DATA.register("sorcerer", () -> AttachmentType.builder(Sorcerer::new).serialize(Sorcerer.SAVE).copyOnDeath().build());

    public static final DeferredHolder<EntityType<?>, EntityType<Curse>> WRETCH = curse("wretch", 0.9F, 0.9F), GAUNT = curse("gaunt", 0.8F, 2.7F), BELLOWS = curse("bellows", 1.7F, 2.2F);

    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.cursed.curse.Remade>> REMADE = ENTITIES.register("remade", () -> EntityType.Builder.<com.messickmedia.cursed.curse.Remade>of(com.messickmedia.cursed.curse.Remade::new, MobCategory.MISC).sized(0.8F, 1.6F).clientTrackingRange(8).noSave().build("remade"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.cursed.curse.Ray>> RAY = ENTITIES.register("ray", () -> EntityType.Builder.<com.messickmedia.cursed.curse.Ray>of(com.messickmedia.cursed.curse.Ray::new, MobCategory.MISC).sized(1.7F, 0.6F).clientTrackingRange(10).updateInterval(2).noSave().build("ray"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.messickmedia.cursed.curse.Shade>> SHADE = ENTITIES.register("shade", () -> EntityType.Builder.<com.messickmedia.cursed.curse.Shade>of(com.messickmedia.cursed.curse.Shade::new, MobCategory.MISC).sized(0.8F, 1.1F).clientTrackingRange(10).noSave().build("shade"));

    public static final DeferredItem<Item> KATANA = ITEMS.register("cursed_katana", () -> new Item(new Item.Properties().stacksTo(1).durability(900).rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> CLOUD = tool("playful_cloud", 1600), SOUL = tool("split_soul_katana", 1300), SPEAR = tool("inverted_spear", 1100), CHAIN = tool("thousand_mile_chain", 0);

    private static DeferredItem<Item> tool(String n, int lasts) {
        return ITEMS.register(n, () -> {
            var p = new Item.Properties().stacksTo(1).rarity(Rarity.EPIC);
            return new Item(lasts > 0 ? p.durability(lasts) : p) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack s, TooltipContext c, java.util.List<net.minecraft.network.chat.Component> l, net.minecraft.world.item.TooltipFlag f) {
                    for (int i = 0; i < 2; i++) l.add(net.minecraft.network.chat.Component.translatable("item.cursedflow." + n + "." + i).withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            };
        });
    }

    public static final DeferredItem<Item> SHARD = ITEMS.registerSimpleItem("residue");
    static {
        ITEMS.register("wretch_spawn_egg", () -> new DeferredSpawnEggItem(WRETCH, 0x2B2433, 0xD8C7A0, new Item.Properties()));
        ITEMS.register("gaunt_spawn_egg", () -> new DeferredSpawnEggItem(GAUNT, 0xD9D2C3, 0x5A1E2A, new Item.Properties()));
        ITEMS.register("bellows_spawn_egg", () -> new DeferredSpawnEggItem(BELLOWS, 0x4A5A48, 0xE8D9B5, new Item.Properties()));
        for (String s : new String[]{"whoosh", "whoosh_heavy", "hit", "hit_heavy", "divergent", "black_flash", "ignite", "fade", "block", "parry", "step", "slam", "cut", "level", "curse_idle", "curse_hurt", "curse_die", "curse_roar", "windup", "dash", "slice", "cleave", "web", "fire_draw", "fire_loose", "fire_blast", "chant", "world", "still", "orb", "ring", "drone", "rise", "bell", "storm", "silence", "last", "blue", "blue_end", "blue_max", "red_charge", "red", "red_blast", "purple_charge", "purple", "infinity", "ripple", "blink", "void", "void_hum", "staff", "undo", "links", "swap", "ball", "ball_hit", "ball_shot", "payout", "scrape", "door", "door_hit", "door_slam", "machine", "reels", "riichi", "tension", "fail", "jackpot", "song", "soul_touch", "soul_break", "flesh", "repel_wind", "repel", "palms", "heart", "gate", "swarm", "bite", "gulp", "dragon", "wings", "uzumaki", "uzumaki_go", "splash", "jet", "wave", "undertow", "surf", "shade", "dogs", "owl", "thunder", "toad", "elephant", "hooves", "wheel", "general", "heal", "vow", "rika", "word", "ice", "beam_charge", "beam", "ladder", "swords", "wood", "bud", "bloom"})
            SOUNDS.register(s, () -> SoundEvent.createVariableRangeEvent(id(s)));
    }

    private static DeferredHolder<EntityType<?>, EntityType<Curse>> curse(String name, float w, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.<Curse>of(Curse::new, MobCategory.MONSTER).sized(w, h).clientTrackingRange(8).build(name));
    }

    public CursedFlow(IEventBus bus, net.neoforged.fml.ModContainer mod) {
        if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) mod.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.messickmedia.cursed.client.Settings.SPEC);
        SOUNDS.register(bus);
        DATA.register(bus);
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener(Net::register);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(REMADE.get(), com.messickmedia.cursed.curse.Remade.attributes().build());
            e.put(SHADE.get(), com.messickmedia.cursed.curse.Shade.attributes().build());
            e.put(RAY.get(), com.messickmedia.cursed.curse.Ray.attributes().build());
            e.put(WRETCH.get(), Curse.attributes(16, 0.34, 3, 0).build());
            e.put(GAUNT.get(), Curse.attributes(38, 0.25, 8, 0.4).build());
            e.put(BELLOWS.get(), Curse.attributes(110, 0.22, 11, 0.9).build());
        });
        bus.addListener((RegisterSpawnPlacementsEvent e) -> {
            for (var t : java.util.List.of(WRETCH, GAUNT, BELLOWS)) e.register(t.get(), SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        });
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.COMBAT) for (var i : ITEMS.getEntries()) e.accept(i.get());
        });
        NeoForge.EVENT_BUS.register(new Fight());
        NeoForge.EVENT_BUS.addListener(Commands::register);
    }

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ID, path); }

    public static SoundEvent sound(String name) { return BuiltInRegistries.SOUND_EVENT.get(id(name)); }
}
