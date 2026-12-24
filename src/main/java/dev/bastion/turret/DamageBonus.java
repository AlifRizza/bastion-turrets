package dev.bastion.turret;

import dev.bastion.Bastion;
import net.minecraft.tags.DamageTypeTags;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What turrets left on an entity raises the damage it takes: Superheated, Hunter's Mark and Fractured add up, they do not multiply. */
@Mod.EventBusSubscriber(modid = Bastion.MOD_ID)
public final class DamageBonus {
    private DamageBonus() {
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        double bonus = Superheat.bonus(event.getEntity()) + HuntersMark.bonus(event.getEntity(), event.getSource()) + Fracture.bonus(event.getEntity());
        if (bonus != 0) event.setAmount(event.getAmount() * (float) (1 + bonus));
    }
}
