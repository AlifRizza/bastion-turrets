package dev.bastion.turret;

import dev.bastion.Bastion;
import dev.bastion.compat.AnatomyCompat;
import dev.bastion.damage.BastionDamageTypes;
import net.minecraft.tags.DamageTypeTags;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/** What turrets left on an entity raises the damage it takes: Superheated, Hunter's Mark and Fractured add up, they do not multiply. */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class DamageBonus {
    private DamageBonus() {
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setAmount(event.getAmount() * factor(event));
    }

    private static float factor(LivingHurtEvent event) {
        return (float) (1 + Superheat.bonus(event.getEntity()) + HuntersMark.bonus(event.getEntity(), event.getSource()) + Fracture.bonus(event.getEntity()));
    }

    /** The slug going into a mob with body parts right now, and what it came in with. */
    @Nullable
    private static LivingHurtEvent slug;
    private static float carried;

    /**
     * A slug (every Railgun, the Rail-Cannon) goes through a body part into the body: the part takes the hit and breaks, and the
     * body takes it whole too. A body-part library otherwise leaves the mob next to nothing of a hit on a limb, and nothing of one
     * on a shell (Anatomy; user 2026-12-25). A part that makes it worse (a head) still does.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onSlug(LivingHurtEvent event) {
        if (!event.getSource().is(BastionDamageTypes.TURRET_RAIL) || !AnatomyCompat.hasParts(event.getEntity())) return; // a hurt inside the slug's leaves it be
        slug = event;
        carried = event.getAmount();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSlugThrough(LivingHurtEvent event) {
        if (event != slug) return;
        slug = null;
        event.setAmount(Math.max(event.getAmount(), carried * factor(event)));
    }
}
