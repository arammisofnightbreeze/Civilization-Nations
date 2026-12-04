package net.arammis.nationsmod;

import net.neoforged.neoforge.common.ModConfigSpec;
//this is the config file.  Enjoy.
public class NationsConfig {
	private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
	//True if you want users to have an item in their inventory to create a nation, False is otherwise.  default is true.
	public static final ModConfigSpec.BooleanValue REQUIRE_FOUNDING_ITEM =
			BUILDER.comment("Enables or disables the item payment to create a nation.  True enables, false disables.").define("requireFoundingItem", true);
	//Give the item id of the item you want the mod to check for before allowing nation creation
	public static final ModConfigSpec.ConfigValue<String> FOUNDING_ITEM_ID =
			BUILDER.comment("Give the item ID that you want to be required for payment when creating a nation.  The default is a Minecraft diamond.").define("foundingItemID", "minecraft:diamond");
	//give the amount of the item the mod should check for and remove from the player's inventory
	public static final ModConfigSpec.IntValue FOUNDING_ITEM_AMOUNT =
			BUILDER.comment("Give the amount of that item that is required and will be consumed as payment, from 1-64.").defineInRange("foundingItemAmount", 1, 1, 64);
	public static final ModConfigSpec SPEC = BUILDER.build();
}
