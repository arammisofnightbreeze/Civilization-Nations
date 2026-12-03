package net.arammis.nationsmod.item;

import net.arammis.nationsmod.NationDataStorage;
import net.arammis.nationsmod.ServerEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

//creating the actual CrownItem subclass of the parent class Item in minecraft
public class CrownItem extends Item {
	//defining the CrownItem properties and sending them to the Item class in minecraft.
	public CrownItem(Properties properties) {
		super(properties);
	}
	public boolean isCaptured(ServerPlayer player, UUID NationID){
		NationDataStorage storage = ServerEvents.getNationStorage();
		if (storage == null){
			return true;
		}
		return !storage.isMember(player.getUUID(), NationID);
	}
	//override tells minecraft to use this instead of its default.  Setting the boolean variable if something is equipable.
	@Override
	public boolean canEquip(ItemStack stackSize, EquipmentSlot armorType, LivingEntity entityType) {
		//Can only be equipped on the head slot
		if (armorType != EquipmentSlot.HEAD) {
			return false;
		}
		//Has the client default to not equipable until the server verifies
		if (entityType.level().isClientSide()) {
			return true;
		}
		if (!(entityType instanceof ServerPlayer playerID)) {
			return false;
		}
		//defines setNation as a NationBound type variable and fills it with the data component and component type.
		NationBound setNation = stackSize.get(ModItems.NATION_BOUND.get());
		//if the crown does not have a nation linked to it, prevents a crash and just stops it there.
		if (setNation == null){
			return false;
		}
		if (isCaptured(playerID, setNation.nationID())){
			return false;
		}
		//returns if the player is a leader
		return isNationLeader(playerID, setNation.nationID());
	}
	//decides if a player on the server side is a defined leader of the nation type of the crown they are trying to equip
	private boolean isNationLeader(ServerPlayer playerID, UUID nationID){
		NationDataStorage data = ServerEvents.getNationStorage();
		if (data == null){
			return false;
		}
		return data.isLeader(playerID.getUUID(), nationID);
	}
}
