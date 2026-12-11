package net.arammis.nationsmod.item;

import net.arammis.nationsmod.ModDataComponents;
import net.arammis.nationsmod.NationDataStorage;
import net.arammis.nationsmod.ServerEvents;
import net.minecraft.client.resources.model.Material;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

//creating the actual CrownItem subclass of the parent class Item in minecraft
public class CrownItem extends ArmorItem {
	//defining the CrownItem properties and sending them to the Item class in minecraft.
	public CrownItem(Properties properties) {
		super(ModArmorMaterials.CROWN, Type.HELMET, properties);
	}

	//override tells minecraft to use this instead of its default.  Setting the boolean variable if something is equipable.
	@Override
	public boolean canEquip(ItemStack stackSize, EquipmentSlot armorType, LivingEntity entityType) {
		NationDataStorage storage = ServerEvents.getNationStorage();
		//Can only be equipped on the head slot
		if (armorType != EquipmentSlot.HEAD) {
			return false;
		}
		//Has the client default to not equipable until the server verifies
		if (entityType.level().isClientSide()) {
			return true;
		}
		if (!(entityType instanceof ServerPlayer player)) {
			return false;
		}
		//defines boundNationID as a UUID type variable and fills it with the data component and component type.
		UUID boundNationID = stackSize.get(ModDataComponents.NATION_ID.get());
		if (boundNationID == null){
			return false;
		}
		if (storage.isCaptured(boundNationID)){
			return false;
		}
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			return false;
		}
		if (!nationID.equals(boundNationID)){
			return false;
		}

		//returns if the player is a leader
		return storage.isLeader(playerID, boundNationID);
	}
}
