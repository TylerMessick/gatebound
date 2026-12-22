package com.messickmedia.gatebound;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import com.messickmedia.gatebound.entity.Bolt;
import com.messickmedia.gatebound.entity.EvalStone;
import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.Sentinel;
import com.messickmedia.gatebound.entity.TownFolk;
import com.messickmedia.gatebound.entity.Gloomfang;
import com.messickmedia.gatebound.entity.Arbiter;
import com.messickmedia.gatebound.entity.Hollowmaw;

public final class Reg {
    private Reg() {}

    public static final ResourceKey<Level> GATE_DIM = ResourceKey.create(Registries.DIMENSION, id("gate"));

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Gatebound.ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Gatebound.ID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Gatebound.ID);
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Gatebound.ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Gatebound.ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Hunter>> HUNTER = ATTACHMENTS.register("hunter",
            () -> AttachmentType.builder(Hunter::new).serialize(Hunter.CODEC).copyOnDeath().build());

    public static final DeferredHolder<EntityType<?>, EntityType<Gloomfang>> GLOOMFANG = ENTITIES.register("gloomfang",
            () -> EntityType.Builder.of(Gloomfang::new, MobCategory.MONSTER).sized(0.9F, 1.0F).clientTrackingRange(10).build("gloomfang"));
    public static final DeferredHolder<EntityType<?>, EntityType<Hollowmaw>> HOLLOWMAW = ENTITIES.register("hollowmaw",
            () -> EntityType.Builder.of(Hollowmaw::new, MobCategory.MONSTER).sized(1.9F, 2.6F).clientTrackingRange(12).build("hollowmaw"));
    public static final DeferredHolder<EntityType<?>, EntityType<Arbiter>> ARBITER = ENTITIES.register("arbiter",
            () -> EntityType.Builder.of(Arbiter::new, MobCategory.MISC).sized(6.0F, 14.0F).clientTrackingRange(12).fireImmune().build("arbiter"));
    public static final DeferredHolder<EntityType<?>, EntityType<GateEntity>> GATE = ENTITIES.register("gate",
            () -> EntityType.Builder.of(GateEntity::new, MobCategory.MISC).sized(2.2F, 3.4F).clientTrackingRange(12).fireImmune().build("gate"));

    public static final DeferredHolder<EntityType<?>, EntityType<TownFolk>> TOWNFOLK = ENTITIES.register("townfolk",
            () -> EntityType.Builder.of(TownFolk::new, MobCategory.MISC).sized(0.6F, 1.95F).clientTrackingRange(10).fireImmune().build("townfolk"));
    public static final DeferredHolder<EntityType<?>, EntityType<EvalStone>> EVAL_STONE = ENTITIES.register("eval_stone",
            () -> EntityType.Builder.of(EvalStone::new, MobCategory.MISC).sized(0.9F, 1.6F).clientTrackingRange(10).fireImmune().build("eval_stone"));
    public static final DeferredHolder<EntityType<?>, EntityType<Sentinel>> SENTINEL = ENTITIES.register("sentinel",
            () -> EntityType.Builder.of(Sentinel::new, MobCategory.MISC).sized(1.3F, 3.8F).clientTrackingRange(12).fireImmune().build("sentinel"));
    public static final DeferredHolder<EntityType<?>, EntityType<Bolt>> BOLT = ENTITIES.register("bolt",
            () -> EntityType.Builder.<Bolt>of(Bolt::new, MobCategory.MISC).sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(1).noSave().build("bolt"));

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Gatebound.ID);
    /** Mined from dungeon walls and floors; worth less than an essence stone. */
    public static final DeferredBlock<Block> MANA_CRYSTAL_BLOCK = BLOCKS.registerSimpleBlock("mana_crystal", BlockBehaviour.Properties.of()
            .strength(1.2F, 3.0F).sound(SoundType.AMETHYST_CLUSTER).noOcclusion().lightLevel(s -> 9).requiresCorrectToolForDrops());

    private static final Map<HunterClass, DeferredItem<? extends Item>> WEAPONS = new EnumMap<>(HunterClass.class);

    static {
        for (HunterClass c : HunterClass.values()) {
            WEAPONS.put(c, ITEMS.register(c.weapon, () -> new HunterWeapon(c, new Item.Properties().stacksTo(1).durability(700))));
        }
    }

    public static final DeferredItem<Item> ESSENCE = ITEMS.register("essence_stone", () -> new EssenceItem(40, new Item.Properties()));
    public static final DeferredItem<Item> ESSENCE_BOSS = ITEMS.register("essence_stone_boss",
            () -> new EssenceItem(1000, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<BlockItem> MANA_CRYSTAL = ITEMS.registerSimpleBlockItem("mana_crystal", MANA_CRYSTAL_BLOCK);
    public static final DeferredItem<Item> LICENSE = ITEMS.registerSimpleItem("hunter_license", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> WHETSTONE = ITEMS.register("mana_whetstone", () -> new WhetstoneItem(new Item.Properties()));
    public static final DeferredItem<Item> TONIC = ITEMS.register("mana_tonic", () -> new EssenceItem(80, new Item.Properties().stacksTo(16)));
    public static final DeferredItem<Item> RING = artifact("ring_of_focus", "+20% skill damage");
    public static final DeferredItem<Item> PENDANT = artifact("mana_pendant", "Mana returns twice as fast");
    public static final DeferredItem<Item> BAND = artifact("band_of_vigor", "+3 hearts");
    public static final DeferredItem<Item> CHARM = artifact("swift_charm", "+8% speed");

    private static DeferredItem<Item> artifact(String id, String effect) {
        return ITEMS.register(id, () -> new ArtifactItem(effect, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    }

    /** Artifacts work while carried; a second copy of the same one does nothing. */
    public static boolean wears(Player p, Item artifact) {
        return p.getInventory().contains(new ItemStack(artifact));
    }

    public static Item weapon(HunterClass c) {
        return WEAPONS.get(c).get();
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.literal("Gatebound")).icon(() -> new ItemStack(ESSENCE_BOSS.get()))
            .displayItems((p, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get()))).build());

    public static final String[] SOUND_NAMES = {"chime", "level_up", "gate_open", "gate_hum", "swing", "hit", "dodge", "growl",
            "hurt", "death", "roar", "slam", "boss_theme", "cast", "flame", "frost", "heal", "summon", "measure"};
    private static final java.util.Map<String, Supplier<SoundEvent>> SOUND_MAP = new java.util.HashMap<>();

    static {
        for (String s : SOUND_NAMES) {
            SOUND_MAP.put(s, SOUNDS.register(s, () -> SoundEvent.createVariableRangeEvent(id(s))));
        }
    }

    public static SoundEvent sound(String name) {
        return SOUND_MAP.get(name).get();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Gatebound.ID, path);
    }
}
