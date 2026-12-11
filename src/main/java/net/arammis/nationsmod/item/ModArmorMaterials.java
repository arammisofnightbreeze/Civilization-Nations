package net.arammis.nationsmod.item;

import net.arammis.nationsmod.NationsMod;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.EnumMap;
import java.util.List;

public class ModArmorMaterials {
	public static final Holder<ArmorMaterial> CROWN = Registry.registerForHolder(
			BuiltInRegistries.ARMOR_MATERIAL,
			ResourceLocation.fromNamespaceAndPath(NationsMod.MOD_ID, "crown"),
			new ArmorMaterial(
					Util.make(new EnumMap<>(ArmorItem.Type.class), map -> {
						map.put(ArmorItem.Type.HELMET, 3);
					}),
					0,
					SoundEvents.ARMOR_EQUIP_GOLD,
					() -> Ingredient.EMPTY,
					List.of(new ArmorMaterial.Layer(
							ResourceLocation.fromNamespaceAndPath(NationsMod.MOD_ID, "crown")
					)),
					3.0F,
					0.1F
			)
	);
}
