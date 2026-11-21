package dev.bastion.api;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.Event;
import org.jetbrains.annotations.Nullable;

/**
 * A turret hit with a real impact point, posted on the Forge event bus (server side) right before the target is hurt:
 * every bullet, pellet, beam, bolt and slug, and a rocket's, capsule's or drone bullet's direct hit. Splash, fire,
 * burning and Tesla chains have no such point and post nothing. Body-part mods resolve the part from here: the
 * {@link #getSource() source} is the very instance the following {@code hurt()} gets.
 * <p>
 * Multipart mobs (Forge {@code PartEntity}, since 0.5.2): a shot that meets a pickable part of a valid target hits the
 * part's parent. {@link #getTarget()} is the parent (it takes the damage), {@link #getHitPos()} the point on the part,
 * {@link #getHitPart()} the part. One shot hits a mob once, at the first of its boxes it meets.
 */
public class TurretHitEvent extends Event {
    private final Entity target;
    private final Vec3 hitPos;
    private final Vec3 direction;
    @Nullable
    private final ResourceLocation weapon;
    private final DamageSource source;
    @Nullable
    private final Entity hitPart;

    public TurretHitEvent(Entity target, Vec3 hitPos, Vec3 direction, @Nullable ResourceLocation weapon, DamageSource source) {
        this(target, hitPos, direction, weapon, source, null);
    }

    public TurretHitEvent(Entity target, Vec3 hitPos, Vec3 direction, @Nullable ResourceLocation weapon, DamageSource source,
                          @Nullable Entity hitPart) {
        this.target = target;
        this.hitPos = hitPos;
        this.direction = direction.normalize();
        this.weapon = weapon;
        this.source = source;
        this.hitPart = hitPart;
    }

    /** The mob hit and hurt; for a multipart mob the parent, never the part. */
    public Entity getTarget() {
        return target;
    }

    /** Where the shot met the target's (slightly grown) bounding box, or the box of the {@link #getHitPart() part} it met. */
    public Vec3 getHitPos() {
        return hitPos;
    }

    /** Unit vector the shot travelled along. */
    public Vec3 getDirection() {
        return direction;
    }

    /**
     * The weapon type for turret weapons ({@code bastion:gun}, {@code bastion:railgun}...), the entity type for
     * projectiles and units ({@code bastion:turret_rocket}, {@code bastion:hive_drone}...). Null only for a bullet
     * made outside a turret shot (GameTests).
     */
    @Nullable
    public ResourceLocation getWeapon() {
        return weapon;
    }

    public DamageSource getSource() {
        return source;
    }

    /**
     * The part of a multipart mob (Forge {@code PartEntity}, its parent is {@link #getTarget()}) the shot met first; null when
     * it met the mob's own box or the mob has no parts. Since 0.5.2.
     */
    @Nullable
    public Entity getHitPart() {
        return hitPart;
    }
}
