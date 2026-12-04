package net.arammis.nationsmod;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;

public class ModDataComponents {
	public static final DeferredRegister.DataComponents DATA_COMPONENTS= DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, NationsMod.MOD_ID);
	public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> NATION_ID =
			DATA_COMPONENTS.register("nation_id", () -> DataComponentType.<UUID>builder().persistent(UUIDUtil.CODEC).networkSynchronized(ByteBufCodecs.fromCodec(UUIDUtil.CODEC)).build());
}
