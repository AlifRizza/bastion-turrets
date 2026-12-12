package dev.bastion.weapon.types;

/**
 * Autocannon (0.6.0, Mk3 of the Machine Gun, Large Turret Base): the Machine Gun's spin-up, heat and slowing hits with
 * heavy rounds (numbers in autocannon.json); three barrels, so three muzzles fire in turn.
 */
public class AutocannonWeapon extends MachineGunWeapon {
    @Override
    protected int muzzles() {
        return 3;
    }
}
