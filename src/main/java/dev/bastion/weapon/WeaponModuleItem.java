package dev.bastion.weapon;

import dev.bastion.client.render.WeaponItemRenderer;
import dev.bastion.registry.BastionWeaponTypes;
import dev.bastion.turret.BaseKind;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;
import java.util.function.Consumer;

/**
 * A weapon module, PLAN 4.3: does nothing in hand, works only mounted on a turret base. Its stats
 * come from the weapon JSON named by {@code weaponId}; its model files are named after the item id.
 */
public class WeaponModuleItem extends Item implements GeoItem {
    private final ResourceLocation weaponId;
    private final BaseKind kind;
    /** A Mk2 module draws its Mk1's model (that file name), with the mk2_* bones shown; null for every other module. */
    @Nullable
    private final String mk1Model;
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);

    public WeaponModuleItem(Properties properties, ResourceLocation weaponId) {
        this(properties, weaponId, BaseKind.STANDARD);
    }

    /** @param large a big module that mounts only on a Large Turret Base (and nothing small fits there) */
    public WeaponModuleItem(Properties properties, ResourceLocation weaponId, boolean large) {
        this(properties, weaponId, large ? BaseKind.LARGE : BaseKind.STANDARD);
    }

    /** @param kind the only kind of base this module mounts on */
    public WeaponModuleItem(Properties properties, ResourceLocation weaponId, BaseKind kind) {
        this(properties, weaponId, kind, null);
    }

    /** @param mk1Model for a Mk2 module: the model, texture and animation file name of the Mk1 it upgrades */
    public WeaponModuleItem(Properties properties, ResourceLocation weaponId, BaseKind kind, @Nullable String mk1Model) {
        super(properties);
        this.weaponId = weaponId;
        this.kind = kind;
        this.mk1Model = mk1Model;
    }

    /** A Mk2 module: its Mk1's model with the mk2_* bones (armour, rank stripe) shown. */
    public boolean mk2() {
        return mk1Model != null;
    }

    public BaseKind kind() {
        return kind;
    }

    /**
     * Lobs on an arc (Arrow Launcher, Mortar): its arrows would fly sideways off a wall base, so on a makeshift base it fits
     * the floor only (user 2026-10-22). The large and fortress bases are floor-only anyway.
     */
    public boolean ballistic() {
        WeaponData data = data();
        WeaponType type = data == null ? null : BastionWeaponTypes.REGISTRY.get().getValue(data.type());
        return type != null && type.ballistic();
    }

    /** Mounts on a floor base only (the 2x2 and 3x3 bases, and an arcing weapon on a makeshift one). */
    public boolean floorOnly() {
        return kind == BaseKind.LARGE || kind == BaseKind.FORTRESS || ballistic();
    }

    public ResourceLocation weaponId() {
        return weaponId;
    }

    @Nullable
    public WeaponData data() {
        return WeaponDataLoader.get(weaponId);
    }

    /**
     * What this weapon fires (JEI's weapon page): its ammo tag, or nothing for weapons that only run on FE or have no data
     * yet. An empty tag counts as nothing: Forge would show it as a barrier named "Empty Tag".
     */
    public Ingredient ammo() {
        WeaponData data = data();
        return data == null || !BuiltInRegistries.ITEM.getTagOrEmpty(data.ammo()).iterator().hasNext() ? Ingredient.EMPTY : Ingredient.of(data.ammo());
    }

    /** Model, texture and animation file name: the item id path, e.g. gun_turret (a Mk2: its Mk1's). */
    public String modelName() {
        return mk1Model != null ? mk1Model : BuiltInRegistries.ITEM.getKey(this).getPath();
    }

    /** Lang key of the one-line ability text, after the item id (a Mk2 has its own line). */
    public String abilityKey() {
        return "tooltip.bastion.weapon." + BuiltInRegistries.ITEM.getKey(this).getPath() + ".ability";
    }

    /** Its ability line, with the numbers its weapon type fills in (see WeaponType#abilityArgs). */
    public net.minecraft.network.chat.MutableComponent ability() {
        WeaponData data = data();
        WeaponType type = data == null ? null : BastionWeaponTypes.REGISTRY.get().getValue(data.type());
        return type == null ? Component.translatable(abilityKey()) : Component.translatable(abilityKey(), type.abilityArgs(data));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        WeaponData data = data();
        if (data == null) return;
        tooltip.add(Component.translatable("tooltip.bastion.weapon.damage", fmt(data.damage())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.bastion.weapon.fire_rate", fmt(20f / data.fireInterval())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.bastion.weapon.range", fmt(data.range())).withStyle(ChatFormatting.GRAY));
        tooltip.add(ability().withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable(switch (kind) {
            case STANDARD -> "tooltip.bastion.weapon.fits_small";
            case LARGE -> "tooltip.bastion.weapon.fits_large";
            case FORTRESS -> "tooltip.bastion.weapon.fits_fortress";
            case MAKESHIFT -> "tooltip.bastion.weapon.fits_makeshift";
        }).withStyle(ChatFormatting.DARK_GRAY));
        // 0.6.x only (naming overhaul): the name a 0.5 player knew; drop in 0.7.0
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(this);
        String formerly = "tooltip." + id.getNamespace() + ".formerly." + id.getPath();
        if (Language.getInstance().has(formerly)) tooltip.add(Component.translatable(formerly).withStyle(ChatFormatting.DARK_GRAY));
    }

    public static String fmt(float value) {
        return value == (int) value ? Integer.toString((int) value) : String.format("%.1f", value);
    }

    // Only ever called on the client, so the client-package renderer is never loaded on a server.
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(WeaponItemRenderer.extensions());
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation heldIdle = RawAnimation.begin().thenLoop("animation." + modelName() + ".held_idle");
        controllers.add(new AnimationController<>(this, "held", 0, state -> state.setAndContinue(heldIdle)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animations;
    }
}