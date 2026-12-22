package com.messickmedia.gatebound.entity;

import java.util.Optional;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import com.messickmedia.gatebound.HunterClass;
import com.messickmedia.gatebound.Net;
import com.messickmedia.gatebound.Progress;
import com.messickmedia.gatebound.Reg;

/** The three people every town has: the Association's assessor, the weaponsmith and the artificer. */
public class TownFolk extends PathfinderMob implements GeoEntity, Merchant {
    public static final int ASSESSOR = 0, SMITH = 1, ARTIFICER = 2;
    private static final String[] MODEL = {"assessor", "smith", "artificer"};
    private static final String[] TITLE = {"Association Assessor", "Weaponsmith", "Artificer"};
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(TownFolk.class, EntityDataSerializers.INT);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private Player customer;
    private MerchantOffers offers;

    public TownFolk(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ROLE, ASSESSOR);
    }

    public void setRole(int role) {
        entityData.set(ROLE, role);
        setCustomName(Component.literal(TITLE[role]));
        setCustomNameVisible(true);
    }

    public int role() {
        return Math.floorMod(entityData.get(ROLE), 3);
    }

    public String model() {
        return MODEL[role()];
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("role", role());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setRole(tag.getInt("role"));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        Player near = level().getNearestPlayer(this, 7);
        if (near == null) return;
        float want = (float) Math.toDegrees(Math.atan2(-(near.getX() - getX()), near.getZ() - getZ()));
        float yaw = getYRot() + net.minecraft.util.Mth.wrapDegrees(want - getYRot()) * 0.2F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!(p instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (role() == ASSESSOR) {
            triggerAnim("act", "present");
            boolean known = Progress.of(sp).awakened();
            String line = !known ? "Put your hand on the black stone. It will read your mana."
                    : Progress.of(sp).player ? "Odd. Your reading keeps going up." : "Your rank will not change. Pick your gates carefully.";
            Net.notice(sp, Net.INFO, "Assessor", line);
            return InteractionResult.CONSUME;
        }
        if (customer == null || !customer.isAlive()) {
            setTradingPlayer(p);
            openTradingScreen(p, getDisplayName(), 1);
        }
        return InteractionResult.CONSUME;
    }

    // ------------------------------------------------------------------ trading

    private void sell(Item item, int count, int emeralds) {
        offers.add(new MerchantOffer(new ItemCost(item, count), new ItemStack(Items.EMERALD, emeralds), 9999, 0, 0));
    }

    private void buy(int emeralds, ItemStack item) {
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, emeralds), item, 9999, 0, 0));
    }

    @Override
    public MerchantOffers getOffers() {
        if (offers != null) return offers;
        offers = new MerchantOffers();
        if (role() == SMITH) {
            for (HunterClass c : HunterClass.values()) buy(18, new ItemStack(Reg.weapon(c)));
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 10), Optional.of(new ItemCost(Reg.ESSENCE.get(), 2)),
                    new ItemStack(Reg.WHETSTONE.get()), 9999, 0, 0));
            buy(6, new ItemStack(Items.IRON_PICKAXE));
            for (HunterClass c : HunterClass.values()) sell(Reg.weapon(c), 1, 7);
        } else {
            sell(Reg.ESSENCE.get(), 1, 3);
            sell(Reg.ESSENCE_BOSS.get(), 1, 24);
            sell(Reg.MANA_CRYSTAL.get(), 4, 1);
            buy(3, new ItemStack(Reg.TONIC.get()));
            buy(30, new ItemStack(Reg.RING.get()));
            buy(30, new ItemStack(Reg.PENDANT.get()));
            buy(26, new ItemStack(Reg.BAND.get()));
            buy(22, new ItemStack(Reg.CHARM.get()));
            buy(12, new ItemStack(Reg.ESSENCE.get(), 3));
        }
        return offers;
    }

    @Override
    public void setTradingPlayer(Player p) {
        customer = p;
    }

    @Override
    public Player getTradingPlayer() {
        return customer;
    }

    @Override
    public void overrideOffers(MerchantOffers o) {
        offers = o;
    }

    @Override
    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        playSound(SoundEvents.VILLAGER_YES, 0.6F, 0.9F);
    }

    @Override
    public void notifyTradeUpdated(ItemStack stack) {}

    @Override
    public int getVillagerXp() {
        return 0;
    }

    @Override
    public void overrideXp(int xp) {}

    @Override
    public boolean showProgressBar() {
        return false;
    }

    @Override
    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    @Override
    public boolean isClientSide() {
        return level().isClientSide;
    }

    // ------------------------------------------------------------------ body

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return !s.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "base", 4, s -> s.setAndContinue(RawAnimation.begin().thenLoop("idle"))));
        c.add(new AnimationController<>(this, "act", 4, s -> software.bernie.geckolib.animation.PlayState.STOP)
                .triggerableAnim("present", RawAnimation.begin().thenPlay("present")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
