package dev.bastion.network;

import dev.bastion.modifier.ModifierDataLoader;
import dev.bastion.modifier.ModifierEffect;
import dev.bastion.turret.Superheat;
import dev.bastion.weapon.WeaponData;
import dev.bastion.weapon.WeaponDataLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.Map;
import java.util.function.Supplier;

/** S->C copy of every turret weapon and modifier JSON and of the shared Superheated numbers (config), sent on login and after /reload. */
public record WeaponDataSync(Map<ResourceLocation, WeaponData> weapons, Map<ResourceLocation, ModifierEffect> modifiers, Superheat.Numbers superheat) {
    /** Everything clients need right now: the effective weapons and the modifiers. */
    public static WeaponDataSync current() {
        return new WeaponDataSync(WeaponDataLoader.all(), ModifierDataLoader.all(), Superheat.Numbers.config());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeMap(weapons, FriendlyByteBuf::writeResourceLocation, (b, data) -> b.writeJsonWithCodec(WeaponData.CODEC, data));
        buf.writeMap(modifiers, FriendlyByteBuf::writeResourceLocation, (b, effect) -> b.writeJsonWithCodec(ModifierEffect.CODEC, effect));
        buf.writeDouble(superheat.armor()).writeDouble(superheat.maxArmorLoss()).writeDouble(superheat.damage());
        buf.writeVarInt(superheat.ticks()).writeVarInt(superheat.slowStacks()).writeVarInt(superheat.heavySlowStacks());
    }

    public static WeaponDataSync decode(FriendlyByteBuf buf) {
        return new WeaponDataSync(buf.readMap(FriendlyByteBuf::readResourceLocation, b -> b.readJsonWithCodec(WeaponData.CODEC)),
                buf.readMap(FriendlyByteBuf::readResourceLocation, b -> b.readJsonWithCodec(ModifierEffect.CODEC)),
                new Superheat.Numbers(buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));
    }

    public void handle(Supplier<NetworkEvent.Context> context) {
        // On an integrated server both sides share this map already; replacing it with an equal copy is harmless.
        WeaponDataLoader.accept(weapons);
        ModifierDataLoader.accept(modifiers);
        Superheat.accept(ServerLifecycleHooks.getCurrentServer() == null ? superheat : null); // in singleplayer the config is right here, and may change
        context.get().setPacketHandled(true);
    }
}
