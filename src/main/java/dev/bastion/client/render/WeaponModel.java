package dev.bastion.client.render;

import dev.bastion.Bastion;
import dev.bastion.client.anim.WeaponAnimatable;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponModuleItem;
import dev.bastion.weapon.types.MissileLauncherWeapon;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;

/**
 * Weapon model files named after the item (PLAN 6.5) and the procedural bones (PLAN 6.2, 6.4): yaw_pivot and
 * pitch_pivot aim (never keyframed), the recoil spring kicks pitch_pivot, barrel_cluster spins (Machine Gun).
 * Models face north (-Z) in Blockbench.
 */
public class WeaponModel<T extends GeoAnimatable> extends GeoModel<T> {
    /** Bones whose world position the client needs for VFX: muzzles, casing port, sensor. */
    /** How far (px) a reloading rocket sits back inside its tube before it slides forward. */
    private static final float ROCKET_SLIDE = 2.6f;
    /** Railgun coil bands along the channel, breech 0 to muzzle 1 (design_weapons.py RG_COILS). */
    private static final float[] RAIL_COILS = {0.128f, 0.299f, 0.470f, 0.642f, 0.813f};
    static final String[] TRACKED = {"muzzle_0", "muzzle_1", "muzzle_2", "muzzle_3", "muzzle_4", "muzzle_5", "muzzle_6", "muzzle_7",
            "muzzle_8", "muzzle_9", "muzzle_10", "muzzle_11", "muzzle_12", "muzzle_13", "muzzle_14", "muzzle_15", "eject_0", "eject_1", "eject_2", "sensor"};
    /** How far the Javelin's blast doors swing up about their outer hinges, radians. */
    private static final float DOOR_OPEN = 115 * Mth.DEG_TO_RAD;
    /** How far the Reaper's steering vanes swing out from its barrel, radians. */
    private static final float VANE_OPEN = 34 * Mth.DEG_TO_RAD;
    /** How far the Ion Resonator's pillar heads lean back, radians. */
    private static final float HEAD_OPEN = 16 * Mth.DEG_TO_RAD;
    /** How far the flaps on the Firestorm's smokestacks swing up, radians. */
    private static final float FLAP_OPEN = 68 * Mth.DEG_TO_RAD;

    /** How far the Oblivion Rail-Cannon's claws swing out from its mouth, and the Harbinger's lids from their cells, radians. */
    private static final float CLAW_OPEN = 13 * Mth.DEG_TO_RAD, LID_OPEN = 100 * Mth.DEG_TO_RAD;
    /** The Harbinger's lids in the order they open, tower first. */
    private static final String[] LIDS = {"lid_t0", "lid_t3", "lid_t1", "lid_t2", "lid_0_1", "lid_2_1", "lid_1_1", "lid_3_1", "lid_0_0", "lid_2_0", "lid_1_0", "lid_3_0"};
    private static final String[] CELLS = {"t", "0", "2", "1", "3"};

    private static WeaponModuleItem item(GeoAnimatable animatable) {
        return animatable instanceof WeaponAnimatable weapon ? weapon.item() : (WeaponModuleItem) animatable;
    }

    /**
     * A held weapon (hand, inventory, Codex) at the rest elevation its JSON sets (rest_pitch, degrees up), level without
     * one: the Arrow Launcher 40 (a volley thrown up, not a level crossbow, user 2026-10-23), the Anti-Air 35 (pods up,
     * user 2026-11-21). One number for the placed turret and the item; fit_item_display.py reads the same field.
     */
    static float heldPitch(@Nullable WeaponData data) {
        return data == null || data.aim().restPitch() == 0 ? 0 : data.aim().rest();
    }

    private static String name(GeoAnimatable animatable) {
        return item(animatable).modelName();
    }

    @Override
    public ResourceLocation getModelResource(T animatable) {
        return Bastion.id("geo/" + name(animatable) + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return Bastion.id("textures/item/" + name(animatable) + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        return Bastion.id("animations/" + name(animatable) + ".animation.json");
    }

    // Bones are shared by every renderer of this model, so the held item resets them to rest explicitly.
    @Override
    public void setCustomAnimations(T animatable, long instanceId, AnimationState<T> animationState) {
        float yaw = 0, pitch = 0, spin = 0;
        if (animatable instanceof WeaponAnimatable weapon) {
            // Minecraft yaw 0 faces +Z; the model faces -Z, hence the 180 deg offset. Pitch > 0 looks down.
            yaw = (180f - weapon.yaw()) * Mth.DEG_TO_RAD;
            pitch = (-weapon.pitch() + weapon.recoil.sample()) * Mth.DEG_TO_RAD;
            spin = Mth.lerp(animationState.getPartialTick(), weapon.prevSpinAngle, weapon.spinAngle);
            for (String name : TRACKED) getBone(name).ifPresent(bone -> bone.setTrackingMatrices(true));
        } else {
            pitch = heldPitch(item(animatable).data()) * Mth.DEG_TO_RAD;
        }
        float focus = animatable instanceof WeaponAnimatable weapon
                ? Mth.lerp(animationState.getPartialTick(), weapon.prevFocusAngle, weapon.focusAngle) : 0;
        float yawRad = yaw, pitchRad = pitch, spinRad = spin;
        // A Mk2 module shares its Mk1's model: its mk2_* bones (armour, rank band) show only on the Mk2. Set both ways every
        // frame, since a Mk1 and a Mk2 of one model draw from the same bones.
        boolean mk2 = item(animatable).mk2();
        for (CoreGeoBone bone : getAnimationProcessor().getRegisteredBones()) if (bone.getName().startsWith("mk2_")) bone.setHidden(!mk2);
        getBone("focus_rings").ifPresent(bone -> bone.setRotZ(focus)); // Laser Rifle
        getBone("dome_ring").ifPresent(bone -> bone.setRotY(focus)); // Repulsor Dome
        boolean spent = animatable instanceof WeaponAnimatable weapon && weapon.spent;
        getBone("glow_orb").ifPresent(bone -> bone.setHidden(spent));
        for (int i = 0; i < 3; i++) { // Supernova Cannon: its rings turn against each other round the captive sun
            float turn = focus * (i % 2 == 0 ? 1 + 0.25f * i : -1.25f);
            getBone("gyro_" + i).ifPresent(bone -> bone.setRotZ(turn));
        }
        // Thunderhead: its three ion halos turn (every other one the other way) and lift as they speed up (focusSpeed).
        float lift = animatable instanceof WeaponAnimatable weapon ? Math.min(1f, weapon.focusSpeed / 0.44f) : 0;
        for (int i = 0; i < 3; i++) {
            float sign = i % 2 == 0 ? 1 : -1, rise = lift * (3 + i);
            getBone("halo_" + i).ifPresent(bone -> {
                bone.setRotY(sign * focus);
                bone.setPosY(rise);
            });
        }
        getBone("yaw_pivot").ifPresent(bone -> bone.setRotY(yawRad));
        getBone("pitch_pivot").ifPresent(bone -> bone.setRotX(pitchRad));
        // Skyguard: each pod turns on its own (PodSync, the same angles as yaw_pivot / pitch_pivot); held, in the Codex and
        // before the first sync, the geo's rest pose (set back explicitly: the bones are shared).
        WeaponAnimatable pods = animatable instanceof WeaponAnimatable weapon && weapon.podYaw != null ? weapon : null;
        float partial = animationState.getPartialTick();
        for (int i = 0; i < dev.bastion.weapon.types.SkyguardWeapon.PODS; i++) {
            int pod = i;
            getBone("pod_yaw_" + i).ifPresent(bone -> bone.setRotY(pods == null ? bone.getInitialSnapshot().getRotY()
                    : (180f - (pods.prevPodYaw[pod] + Mth.wrapDegrees(pods.podYaw[pod] - pods.prevPodYaw[pod]) * partial)) * Mth.DEG_TO_RAD));
            getBone("pod_pitch_" + i).ifPresent(bone -> bone.setRotX(pods == null ? bone.getInitialSnapshot().getRotX()
                    : -Mth.lerp(partial, pods.prevPodPitch[pod], pods.podPitch[pod]) * Mth.DEG_TO_RAD));
        }
        // Absolute, never additive (unanimated bones are not always reset per frame). Untouched until the
        // first spin, so the deploy clip's twist still plays on a fresh Machine Gun.
        if (spinRad != 0) getBone("barrel_cluster").ifPresent(bone -> bone.setRotZ(spinRad));
        // Missile Launcher: a missile shows in each loaded tube (server-synced; always full in hand).
        int missiles = animatable instanceof WeaponAnimatable weapon ? weapon.missiles : -1;
        for (int i = 0; i < MissileLauncherWeapon.MAX_TUBES; i++) {
            boolean loaded = (missiles & 1 << i) != 0;
            getBone("missile_" + i).ifPresent(bone -> bone.setHidden(!loaded));
        }
        // Javelin: the blast doors (procedural, so a launch can kick them open whatever the pose; shut in hand), eased.
        float door = animatable instanceof WeaponAnimatable weapon ? Mth.lerp(animationState.getPartialTick(), weapon.prevDoors, weapon.doors) : 0;
        float swing = door * door * (3 - 2 * door) * DOOR_OPEN;
        getBone("door_l").ifPresent(bone -> bone.setRotZ(swing));
        getBone("door_r").ifPresent(bone -> bone.setRotZ(-swing));
        // Reaper Marksman: its four steering vanes (up, down, right, left of a frame turned 45 degrees; shut in hand), eased.
        float vane = animatable instanceof WeaponAnimatable weapon ? Mth.lerp(animationState.getPartialTick(), weapon.prevVanes, weapon.vanes) : 0;
        float open = vane * vane * (3 - 2 * vane) * VANE_OPEN;
        float flap = vane * vane * (3 - 2 * vane) * FLAP_OPEN; // Cataclysm Firestorm: the same, for its smokestacks
        getBone("flap_l").ifPresent(bone -> bone.setRotZ(flap));
        getBone("flap_r").ifPresent(bone -> bone.setRotZ(-flap));
        float claw = vane * vane * (3 - 2 * vane) * CLAW_OPEN; // Oblivion Rail-Cannon: up, down, left, right of its mouth
        getBone("claw_0").ifPresent(bone -> bone.setRotX(claw));
        getBone("claw_1").ifPresent(bone -> bone.setRotX(-claw));
        getBone("claw_2").ifPresent(bone -> bone.setRotY(-claw));
        getBone("claw_3").ifPresent(bone -> bone.setRotY(claw));
        getBone("capacitor").ifPresent(bone -> bone.setRotZ(focus));
        // Phased Ion Resonator: its pillars go round the sphere, the tuning rings the other way, and the pillars' heads lean back as it charges.
        getBone("carousel").ifPresent(bone -> bone.setRotY(focus));
        getBone("cradle").ifPresent(bone -> bone.setRotY(-1.3f * focus));
        float head = -vane * vane * (3 - 2 * vane) * HEAD_OPEN;
        for (int i = 0; i < 4; i++) getBone("tip_" + i).ifPresent(bone -> bone.setRotX(head));
        for (int i = 0; i < LIDS.length; i++) { // Harbinger: row after row; the tower's two front ones fold the other way
            float t = Mth.clamp(vane * 1.7f - 0.7f * i / (LIDS.length - 1), 0, 1), lid = t * t * (3 - 2 * t) * LID_OPEN * (i == 0 || i == 2 ? 1 : -1);
            getBone(LIDS[i]).ifPresent(bone -> bone.setRotX(lid));
        }
        int launched = animatable instanceof WeaponAnimatable weapon ? weapon.cellsEmpty : 0;
        for (int i = 0; i < CELLS.length; i++) {
            boolean empty = i < launched;
            getBone("missiles_" + CELLS[i]).ifPresent(bone -> bone.setHidden(empty));
        }
        getBone("vane_0").ifPresent(bone -> bone.setRotX(-open));
        getBone("vane_1").ifPresent(bone -> bone.setRotX(open));
        getBone("vane_2").ifPresent(bone -> bone.setRotY(-open));
        getBone("vane_3").ifPresent(bone -> bone.setRotY(open));
        // Hive Carrier: as many docked drones as there are stand on the racks, pads first; over the wait between waves a
        // new drone takes shape on each empty pad: legs, body, rotors, then its lights (none in hand).
        int parked = animatable instanceof WeaponAnimatable weapon ? weapon.parked : 0;
        float build = animatable instanceof WeaponAnimatable weapon ? weapon.build : 0;
        for (int i = 0; i < 9; i++) {
            boolean docked = i < parked;
            getBone("dock_" + i).ifPresent(bone -> bone.setHidden(!docked));
        }
        for (int p = 0; p < 3; p++) {
            boolean building = build > 0 && p >= parked;
            getBone("build_" + p).ifPresent(bone -> bone.setHidden(!building)); // first: it hides or shows its parts too
            if (!building) continue;
            for (int n = 0; n < 3; n++) {
                boolean made = build >= 0.3f * n;
                getBone("build_" + p + "_" + n).ifPresent(bone -> bone.setHidden(!made));
            }
            getBone("glow_build_" + p + "_lit").ifPresent(bone -> bone.setHidden(build < 0.85f));
        }
        // Railgun: while it charges, each coil band stays dark until the light reaches it (always lit in hand).
        float coilFill = animatable instanceof WeaponAnimatable weapon ? weapon.coilFill : -1;
        boolean six = name(animatable).equals("oblivion_turret"); // its rings stand evenly
        for (int i = 0; i < (six ? 6 : RAIL_COILS.length); i++) {
            boolean dark = coilFill >= 0 && coilFill < (six ? (i + 0.5f) / 6 : RAIL_COILS[i]);
            getBone("glow_coil_" + i).ifPresent(bone -> bone.setHidden(dark));
        }
        // Rocket Launcher: each tube shows its own rocket, slid back into the pod while it reloads (always full in hand).
        for (int i = 0; i < 4; i++) {
            float load = animatable instanceof WeaponAnimatable weapon ? weapon.tubeLoad[i] : 1;
            getBone("rocket_" + i).ifPresent(bone -> {
                bone.setHidden(load < 0.02f);
                bone.setPosZ((1 - load) * ROCKET_SLIDE);
            });
        }
    }

}