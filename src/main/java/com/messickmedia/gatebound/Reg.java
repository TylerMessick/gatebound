package com.messickmedia.gatebound;

import java.util.function.Supplier;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import com.messickmedia.gatebound.entity.GateEntity;
import com.messickmedia.gatebound.entity.Gloomfang;
import com.messickmedia.gatebound.entity.Hollowmaw;
import com.messickmedia.gatebound.entity.Warden;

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
    public static final DeferredHolder<EntityType<?>, EntityType<Warden>> WARDEN = ENTITIES.register("gatewarden",
            () -> EntityType.Builder.of(Warden::new, MobCategory.MISC).sized(2.6F, 6.5F).clientTrackingRange(12).fireImmune().build("gatewarden"));
    public static final DeferredHolder<EntityType<?>, EntityType<GateEntity>> GATE = ENTITIES.register("gate",
            () -> EntityType.Builder.of(GateEntity::new, MobCategory.MISC).sized(2.2F, 3.4F).clientTrackingRange(12).fireImmune().build("gate"));

    public static final DeferredItem<DaggerItem> DAGGER = ITEMS.register("gate_dagger",
            () -> new DaggerItem(new Item.Properties().stacksTo(1).durability(600)));
    public static final DeferredItem<Item> CORE = ITEMS.registerSimpleItem("gate_core", new Item.Properties());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.literal("Gatebound")).icon(() -> new ItemStack(DAGGER.get()))
            .displayItems((p, out) -> {
                out.accept(DAGGER.get());
                out.accept(CORE.get());
            }).build());

    public static final String[] SOUND_NAMES = {"chime", "level_up", "gate_open", "gate_hum", "swing", "hit", "dodge", "growl",
            "hurt", "death", "roar", "slam", "boss_theme"};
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
