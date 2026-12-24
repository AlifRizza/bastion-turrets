package dev.bastion.dev;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.bastion.Bastion;
import dev.bastion.config.BastionConfig;
import dev.bastion.registry.BastionItems;
import dev.bastion.turret.BaseKind;
import dev.bastion.turret.TurretBaseItem;
import dev.bastion.turret.TurretInventory;
import dev.bastion.turret.TurretTier;
import dev.bastion.weapon.WeaponModuleItem;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Dev-only test helpers (src/dev; in the release jar never, in the -PwithDevCommands test jar yes). {@code /bastiondev zombie|skeleton|ravager [health] [count]} spawns
 * tanky, sunlight-proof mobs where you look (up to 200, up to 5,000 HP), to watch turret damage numbers;
 * {@code /bastiondev spawn <mob> [health] [count]} the same for any mob, vanilla or modded (user 2026-10-27). With Spore in the
 * run (-PwithCompatMods) also {@code busser}, its flying ranged mob. {@code /bastiondev automation} builds the
 * Create belt/arm/funnel test rig next to you, {@code /bastiondev automation report} shows what reached each turret.
 * {@code /bastiondev turrets [t1|t2|t3] [unlimitedHealth]} gives every weapon on its base with Creative Ammo, ready to place (T3
 * by default); with {@code true} the turrets take no damage (user 2026-10-27).
 * {@code /bastiondev turret <name> [t1|t2|t3] [unlimitedHealth]} gives just that one, by its name in the game
 * ({@code supernova_cannon}): there are more turrets than inventory slots (user 2026-12-24).
 * {@code /bastiondev ai true|false}: the test mobs walk and attack (the default) or stand still with no AI, and
 * {@code /bastiondev knockbackimmune true|false}: they take no knockback; both apply to the mobs already out and every new one
 * (user 2026-10-20). Repulsors still shove mobs on the server config's heavy list by its heavy push.
 */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class DevCommands {
    private static final String DUMMY_TAG = "bastion_dummy";
    private static final float DEFAULT_HEALTH = 500, MAX_HEALTH = 5000;
    private static final int MAX_COUNT = 200;
    /** Spore's BusserVariants in order (setVariant takes the index): only noxious (TOXIC) shoots stingers. */
    private static final List<String> BUSSER_VARIANTS = List.of("default", "kidnapper", "kamikaze", "noxious", "transporter");
    /** /bastiondev ai and knockbackimmune: what every test mob gets (until the server restarts). */
    private static boolean dummyAi = true, dummyKnockbackImmune;

    static { // vanilla caps max_health at 1,024; dev runs and the -PwithDevCommands test jar only
        try {
            // By its SRG name (maxValue), so the field is found in a dev run and in a reobfuscated jar alike.
            Field max = ObfuscationReflectionHelper.findField(RangedAttribute.class, "f_22308_");
            max.setDouble(Attributes.MAX_HEALTH, Math.max(max.getDouble(Attributes.MAX_HEALTH), MAX_HEALTH));
        } catch (ReflectiveOperationException | ObfuscationReflectionHelper.UnableToFindFieldException e) {
            throw new IllegalStateException("could not raise the max_health cap", e);
        }
    }

    private DevCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("bastiondev");
        // Compat mobs, only when their mod is in the run (-PwithCompatMods): Spore's flying Busser shoots stingers.
        EntityType<? extends Mob> busser = modMob("spore", "busser");
        if (busser != null) root.then(mob("busser", busser, BUSSER_VARIANTS));
        // The rig is built from Create's classes: without Create (the test jar on another PC) the command would crash the game.
        if (ModList.get().isLoaded("create")) {
            root.then(Commands.literal("automation")
                    .executes(c -> {
                        BlockPos origin = BlockPos.containing(c.getSource().getPosition()).east(3);
                        int lanes = AutomationRig.build(c.getSource().getLevel(), origin);
                        c.getSource().sendSuccess(() -> Component.literal("Built " + lanes + " Create automation lanes east of you. "
                                + "Check with /bastiondev automation report"), true);
                        return lanes;
                    })
                    .then(Commands.literal("report").executes(c -> {
                        List<String> lines = AutomationRig.report(c.getSource().getLevel());
                        lines.forEach(line -> c.getSource().sendSuccess(() -> Component.literal(line), false));
                        return lines.size();
                    })));
        }
        event.getDispatcher().register(root.requires(source -> source.hasPermission(2))
                .then(Commands.literal("owndamage") // testing only: owners and trusted players can hurt their own turrets
                        .then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                            boolean on = BoolArgumentType.getBool(c, "on");
                            BastionConfig.TRUSTED_CAN_DAMAGE.set(on);
                            c.getSource().sendSuccess(() -> Component.literal("Own turrets " + (on ? "CAN" : "can no longer")
                                    + " be damaged by their owner and trusted players (server config trustedCanDamage = " + on + ")"), true);
                            return 1;
                        })))
                .then(Commands.literal("ai") // testing only: test mobs walk and attack, or stand still (user 10-20)
                        .then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                            dummyAi = BoolArgumentType.getBool(c, "on");
                            int mobs = applyToDummies(c.getSource());
                            c.getSource().sendSuccess(() -> Component.literal("Test mobs " + (dummyAi ? "walk and attack" : "stand still (no AI)")
                                    + ": " + mobs + " now, and every new one"), true);
                            return mobs;
                        })))
                .then(Commands.literal("knockbackimmune") // testing only: test mobs take no knockback (user 10-20)
                        .then(Commands.argument("on", BoolArgumentType.bool()).executes(c -> {
                            dummyKnockbackImmune = BoolArgumentType.getBool(c, "on");
                            int mobs = applyToDummies(c.getSource());
                            c.getSource().sendSuccess(() -> Component.literal("Test mobs " + (dummyKnockbackImmune ? "take no knockback" : "take knockback again")
                                    + ": " + mobs + " now, and every new one"), true);
                            return mobs;
                        })))
                .then(armed(Commands.literal("turrets"), c -> null)) // every weapon, ready to place: no assembling for tests (user 10-10)
                .then(Commands.literal("turret") // one of them, picked by name (user 12-24)
                        .then(armed(Commands.argument("turret", StringArgumentType.word())
                                .suggests((c, builder) -> SharedSuggestionProvider.suggest(modules().map(DevCommands::commandName), builder)),
                                c -> StringArgumentType.getString(c, "turret"))))
                .then(Commands.literal("spawn") // any mob by its id, vanilla or modded, as /summon lists them (user 10-27)
                        .then(Commands.argument("mob", ResourceArgument.resource(event.getBuildContext(), Registries.ENTITY_TYPE))
                                .suggests(SuggestionProviders.SUMMONABLE_ENTITIES)
                                .executes(c -> spawn(c.getSource(), anyMob(c), DEFAULT_HEALTH, 1, -1, true))
                                .then(Commands.argument("health", FloatArgumentType.floatArg(1, MAX_HEALTH))
                                        .executes(c -> spawn(c.getSource(), anyMob(c), FloatArgumentType.getFloat(c, "health"), 1, -1, true))
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                                                .executes(c -> spawn(c.getSource(), anyMob(c), FloatArgumentType.getFloat(c, "health"),
                                                        IntegerArgumentType.getInteger(c, "count"), -1, true))))))
                .then(mob("zombie", EntityType.ZOMBIE, null))
                .then(mob("skeleton", EntityType.SKELETON, null))
                .then(mob("ravager", EntityType.RAVAGER, null)));
    }

    /** {@code [t1|t2|t3] [unlimitedHealth]} after {@code node}; {@code name} reads the turret asked for, null for all of them. */
    private static <T extends ArgumentBuilder<CommandSourceStack, T>> T armed(T node, Function<CommandContext<CommandSourceStack>, String> name) {
        return node.executes(c -> giveTurrets(c.getSource(), name.apply(c), TurretTier.T3, false))
                .then(Commands.argument("tier", StringArgumentType.word())
                        .suggests((c, builder) -> SharedSuggestionProvider.suggest(List.of("t1", "t2", "t3"), builder))
                        .executes(c -> giveTurrets(c.getSource(), name.apply(c), tier(c), false))
                        .then(Commands.argument("unlimitedHealth", BoolArgumentType.bool())
                                .executes(c -> giveTurrets(c.getSource(), name.apply(c), tier(c), BoolArgumentType.getBool(c, "unlimitedHealth")))));
    }

    private static Stream<WeaponModuleItem> modules() {
        return BastionItems.REGISTER.getEntries().stream().map(RegistryObject::get)
                .filter(WeaponModuleItem.class::isInstance).map(WeaponModuleItem.class::cast);
    }

    /** The name the player sees, as one word: "Salvo Pod Mk2" is salvo_pod_mk2 (its id still says rocket_launcher). */
    private static String commandName(WeaponModuleItem module) {
        return module.getDescription().getString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
    }

    /**
     * One base per weapon module, or only the one called {@code name} (a Large Turret Base for the big ones, a Fortress for the huge ones, a tierless Makeshift
     * Turret Base for the early ones)
     * at {@code tier}, holding the weapon and Creative Ammo (which also pays energy weapons' shots), into the player's
     * inventory: placed, it fires; {@code unlimited}, it takes no damage.
     */
    private static int giveTurrets(CommandSourceStack source, @Nullable String name, TurretTier tier, boolean unlimited) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        List<WeaponModuleItem> picked = modules().filter(module -> name == null || commandName(module).equals(name)).toList();
        if (picked.isEmpty()) throw new SimpleCommandExceptionType(Component.literal("No turret is called " + name + ": press Tab for the names")).create();
        int dropped = 0;
        for (WeaponModuleItem module : picked) {
            boolean early = module.kind() == BaseKind.MAKESHIFT;
            ItemStack base = switch (module.kind()) {
                case MAKESHIFT -> new ItemStack(BastionItems.MAKESHIFT_TURRET_BASE.get());
                case LARGE -> TurretBaseItem.withTier(BastionItems.LARGE_TURRET_BASE.get(), tier);
                case FORTRESS -> TurretBaseItem.withTier(BastionItems.FORTRESS_TURRET_BASE.get(), tier);
                case STANDARD -> TurretBaseItem.withTier(BastionItems.TURRET_BASE.get(), tier);
            };
            TurretInventory inventory = new TurretInventory(() -> tier, module::kind, () -> true, slot -> {});
            inventory.setStackInSlot(TurretInventory.WEAPON, new ItemStack(module));
            inventory.setStackInSlot(TurretInventory.AMMO_START, new ItemStack(BastionItems.CREATIVE_AMMO.get()));
            base.getOrCreateTagElement("BlockEntityTag").put("Inventory", inventory.serializeNBT());
            if (unlimited) base.getOrCreateTagElement("BlockEntityTag").putBoolean("Invulnerable", true);
            base.setHoverName(Component.empty().append(module.getDescription()).append(early ? "" : " " + tier.name())
                    .append(unlimited ? " (unlimited HP)" : ""));
            // Checked first: in creative, add() to a full inventory says yes and deletes the item.
            if (player.getInventory().getFreeSlot() < 0) {
                player.drop(base, false);
                dropped++;
            } else {
                player.getInventory().add(base);
            }
        }
        String what = name == null ? picked.size() + " armed " + tier.name() + " turrets"
                : picked.get(0).getDescription().getString() + (picked.get(0).kind() == BaseKind.MAKESHIFT ? "" : " " + tier.name());
        String floor = dropped == 0 ? "" : ", " + dropped + " at your feet: the inventory is full";
        source.sendSuccess(() -> Component.literal("Gave " + what + " (Creative Ammo inside" + (unlimited ? ", unlimited HP" : "") + ")" + floor), true);
        return picked.size();
    }

    private static TurretTier tier(CommandContext<CommandSourceStack> c) {
        return TurretTier.byName(StringArgumentType.getString(c, "tier").toUpperCase(Locale.ROOT));
    }

    /** Another mod's mob type, or null when that mod is not loaded. */
    @Nullable
    @SuppressWarnings("unchecked")
    private static EntityType<? extends Mob> modMob(String namespace, String path) {
        ResourceLocation id = new ResourceLocation(namespace, path);
        return ForgeRegistries.ENTITY_TYPES.containsKey(id) ? (EntityType<? extends Mob>) ForgeRegistries.ENTITY_TYPES.getValue(id) : null;
    }

    /** {@code <name> [health] [count]}, plus {@code [variant]} for mobs whose mod picks a variant at spawn (setVariant(int)). */
    private static LiteralArgumentBuilder<CommandSourceStack> mob(String name, EntityType<? extends Mob> type, @Nullable List<String> variants) {
        var count = Commands.argument("count", IntegerArgumentType.integer(1, MAX_COUNT))
                .executes(c -> spawn(c.getSource(), type, FloatArgumentType.getFloat(c, "health"), IntegerArgumentType.getInteger(c, "count"), -1, false));
        if (variants != null) {
            count.then(Commands.argument("variant", StringArgumentType.word())
                    .suggests((c, builder) -> SharedSuggestionProvider.suggest(variants, builder))
                    .executes(c -> {
                        int variant = variants.indexOf(StringArgumentType.getString(c, "variant"));
                        if (variant < 0) throw new SimpleCommandExceptionType(Component.literal("Variants: " + String.join(", ", variants))).create();
                        return spawn(c.getSource(), type, FloatArgumentType.getFloat(c, "health"), IntegerArgumentType.getInteger(c, "count"), variant, false);
                    }));
        }
        return Commands.literal(name)
                .executes(c -> spawn(c.getSource(), type, DEFAULT_HEALTH, 1, -1, false))
                .then(Commands.argument("health", FloatArgumentType.floatArg(1, MAX_HEALTH))
                        .executes(c -> spawn(c.getSource(), type, FloatArgumentType.getFloat(c, "health"), 1, -1, false))
                        .then(count));
    }

    /** The /bastiondev spawn argument: any summonable entity type; spawn() turns down what is not a mob. */
    private static EntityType<?> anyMob(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return ResourceArgument.getSummonableEntityType(c, "mob").value();
    }

    /**
     * @param variant index for the mob's own setVariant(int) (its mod adds that variant's AI), or -1 to leave it
     * @param equip   set up as /summon does (finalizeSpawn: a pillager's crossbow, a modded mob's own start), then
     *                stripped of what would change the damage taken or the count: armour, baby, riders, effects,
     *                reinforcements. Off for the named shortcuts, which never had it.
     */
    private static int spawn(CommandSourceStack source, EntityType<?> type, float health, int count, int variant, boolean equip)
            throws CommandSyntaxException {
        ServerLevel level = source.getLevel();
        Vec3 at = lookTarget(source);
        for (int i = 0; i < count; i++) {
            if (!(type.create(level) instanceof Mob mob)) {
                if (i == 0) throw new SimpleCommandExceptionType(Component.literal(type.getDescription().getString() + " is not a mob")).create();
                return i;
            }
            // A sunflower spiral one body apart, so 200 of them stand side by side (ponytail: assumes flat ground).
            double angle = i * 2.4, radius = mob.getBbWidth() * 1.1 * Math.sqrt(i);
            mob.moveTo(at.x + Math.cos(angle) * radius, at.y, at.z + Math.sin(angle) * radius, level.random.nextFloat() * 360, 0);
            // The shortcuts skip finalizeSpawn: no random armour (it would change the damage taken), no baby, no reinforcements.
            if (equip) equip(level, mob);
            mob.getAttribute(Attributes.MAX_HEALTH).removeModifiers(); // a zombie leader's bonus would lift it over health
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            mob.setHealth(health);
            if (mob instanceof AbstractSkeleton skeleton) { // the bow finalizeSpawn would give, so it shoots back
                skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                skeleton.setDropChance(EquipmentSlot.MAINHAND, 0);
                skeleton.reassessWeaponGoal();
            }
            if (variant >= 0) {
                try {
                    mob.getClass().getMethod("setVariant", int.class).invoke(mob, variant);
                } catch (ReflectiveOperationException e) {
                    source.sendFailure(Component.literal(type.getDescription().getString() + " has no setVariant(int): " + e));
                    return i;
                }
            }
            mob.setPersistenceRequired();
            mob.addTag(DUMMY_TAG);
            applyToggles(mob);
            level.addFreshEntity(mob);
        }
        source.sendSuccess(() -> Component.literal("Spawned " + count + " sunlight-proof " + type.getDescription().getString()
                + "(s) with " + health + " HP"), true);
        return count;
    }

    /** finalizeSpawn as /summon runs it, then no armour, no baby, no riders, no effects, no reinforcements. */
    private static void equip(ServerLevel level, Mob mob) {
        ForgeEventFactory.onFinalizeSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.COMMAND, null, null);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ARMOR) mob.setItemSlot(slot, ItemStack.EMPTY);
            mob.setDropChance(slot, 0);
        }
        mob.setBaby(false);
        mob.ejectPassengers(); // a spider jockey's skeleton was never added to the level
        mob.removeAllEffects(); // a hard-difficulty spider's speed or regeneration
        AttributeInstance reinforcements = mob.getAttribute(Attributes.SPAWN_REINFORCEMENTS_CHANCE);
        if (reinforcements != null) {
            reinforcements.removeModifiers();
            reinforcements.setBaseValue(0);
        }
    }

    /** The ai and knockbackimmune settings on one test mob; knockback back to its type's own resistance when off. */
    @SuppressWarnings("unchecked")
    private static void applyToggles(Mob mob) {
        mob.setNoAi(!dummyAi);
        AttributeInstance resistance = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (resistance == null) return;
        AttributeSupplier defaults = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) mob.getType());
        resistance.setBaseValue(dummyKnockbackImmune ? 1 : defaults.getBaseValue(Attributes.KNOCKBACK_RESISTANCE));
    }

    /** Applies the toggles to every test mob in every loaded level; returns how many. */
    private static int applyToDummies(CommandSourceStack source) {
        int count = 0;
        for (ServerLevel level : source.getServer().getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob && mob.getTags().contains(DUMMY_TAG)) {
                    applyToggles(mob);
                    count++;
                }
            }
        }
        return count;
    }

    /** The block face you look at (64 blocks), else 5 blocks ahead; the command position for consoles. */
    private static Vec3 lookTarget(CommandSourceStack source) {
        Entity entity = source.getEntity();
        if (entity == null) return source.getPosition();
        Vec3 eye = entity.getEyePosition();
        Vec3 look = entity.getViewVector(1);
        BlockHitResult hit = source.getLevel().clip(new ClipContext(eye, eye.add(look.scale(64)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, entity));
        if (hit.getType() == HitResult.Type.MISS) return eye.add(look.scale(5));
        return Vec3.atBottomCenterOf(hit.getBlockPos().relative(hit.getDirection()));
    }

    /**
     * Zombies and skeletons set themselves alight in aiStep when the sun hits them; this runs at the start of the next tick,
     * before the fire deals damage or shows flames. Only while in sunlight; lava still burns.
     */
    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || entity.getRemainingFireTicks() <= 0 || !entity.getTags().contains(DUMMY_TAG)) return;
        boolean inSun = entity.level().isDay() && entity.level().canSeeSky(BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ()));
        if (inSun && !entity.isInLava()) entity.clearFire();
    }
}
