package net.arammis.nationsmod.item;

import net.arammis.nationsmod.NationsMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;


//Creates the class to create new items
public class ModItems {
	//creates the variable ITEMS that will inform the minecraft register of the created items
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NationsMod.MOD_ID);

	//creates the item entry that contains the crown item, names it and gives it a few of its properties.
	public static final DeferredItem<Item> NATION_CROWN = ITEMS.register("crown",
			() -> new CrownItem(new Item.Properties()
					.stacksTo(1)
					.setNoRepair()
					.component(DataComponents.UNBREAKABLE, new Unbreakable(true))
					.rarity(Rarity.EPIC)
			)
	);
	//adds the previously created and filled variables to the register event so they can be used by neoforge
	public static void register(IEventBus eventbus) {
		ITEMS.register(eventbus);
	}
}