package net.arammis.nationsmod.item;

import net.arammis.nationsmod.NationsMod;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;


//Creates the class to create new items
public class ModItems {
	//creates the variable ITEMS that will inform the minecraft register of the created items
	public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NationsMod.MOD_ID);

	//creates the variable DATA_COMPONENTS that will inform the minecraft register of the item's data component, which is the extra data field for items.
	public static final DeferredRegister.DataComponents DATA_COMPONENTS =
			DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, NationsMod.MOD_ID);

	//fills the previously made DATA_COMPONENTS variable with objects.  the persistent makes it save when the server restarts, and the network has it send data to clients.
	public static final Supplier<DataComponentType<NationBound>> NATION_BOUND =
			DATA_COMPONENTS.registerComponentType("nation_bound", builder -> builder
			.persistent(NationBound.CODEC)
			.networkSynchronized(NationBound.STREAM_CODEC)
	);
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
		DATA_COMPONENTS.register(eventbus);
	}
}