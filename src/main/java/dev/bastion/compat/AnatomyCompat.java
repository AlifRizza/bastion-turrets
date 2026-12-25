package dev.bastion.compat;

import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Anatomy, the body-part library of Xersian's mobs (same author): no dependency, only whether a mob is one of its hosts. */
public final class AnatomyCompat {
    @Nullable
    private static final Class<?> HOST = find();

    private AnatomyCompat() {
    }

    @Nullable
    private static Class<?> find() {
        try {
            return Class.forName("dev.anatomy.AnatomyHost", false, AnatomyCompat.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError absent) {
            return null;
        }
    }

    /** Whether hits on {@code entity} land on parts that break, with or without hitboxes of their own. */
    public static boolean hasParts(Entity entity) {
        return entity.isMultipartEntity() || HOST != null && HOST.isInstance(entity);
    }
}
