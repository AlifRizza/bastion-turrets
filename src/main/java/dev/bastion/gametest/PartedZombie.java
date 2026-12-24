package dev.bastion.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

/**
 * GameTest-only multipart mob: a plain zombie (type {@code minecraft:zombie}, no entity type of its own) with one 1x1x1
 * Forge part at {@code offset} from its feet, outside its own box, like a body-part library's head or tail. Server side
 * only (clients get a plain zombie), never saved.
 */
public class PartedZombie extends Zombie {
    public final Piece piece;
    private final Vec3 offset;

    public PartedZombie(Level level, Vec3 offset) {
        super(EntityType.ZOMBIE, level);
        this.offset = offset;
        this.piece = new Piece(this);
    }

    /** A no-AI parted zombie standing on {@code at}, its part already in place. */
    public static PartedZombie spawn(GameTestHelper helper, BlockPos at, Vec3 offset) {
        PartedZombie zombie = new PartedZombie(helper.getLevel(), offset);
        Vec3 feet = helper.absoluteVec(Vec3.atBottomCenterOf(at));
        zombie.moveTo(feet.x, feet.y, feet.z, 0, 0);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        zombie.place();
        helper.getLevel().addFreshEntity(zombie);
        Loaded.await(helper, feet);
        return zombie;
    }

    private void place() {
        Vec3 at = position().add(offset);
        piece.setPos(at.x, at.y, at.z);
        piece.setBoundingBox(new AABB(at.x - 0.5, at.y, at.z - 0.5, at.x + 0.5, at.y + 1, at.z + 0.5));
    }

    @Override
    public void tick() {
        super.tick();
        place();
    }

    /** False stands for a mob whose own body is not pickable, as the ender dragon's is not (its parts are). */
    public boolean bodyPickable = true;

    @Override
    public boolean isPickable() {
        return bodyPickable && super.isPickable();
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return new PartEntity<?>[]{piece};
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    public static class Piece extends PartEntity<PartedZombie> {
        /** False stands for a body part that is gone (Anatomy: a severed limb is not pickable). */
        public boolean pickable = true;

        Piece(PartedZombie parent) {
            super(parent);
        }

        @Override
        public boolean isPickable() {
            return pickable;
        }

        /** Hurt through to the parent, as the ender dragon's parts and Anatomy's do (Bastion itself never hurts a part). */
        @Override
        public boolean hurt(DamageSource source, float amount) {
            return getParent().hurt(source, amount);
        }

        @Override
        protected void defineSynchedData() {
        }

        @Override
        protected void readAdditionalSaveData(CompoundTag tag) {
        }

        @Override
        protected void addAdditionalSaveData(CompoundTag tag) {
        }
    }
}
