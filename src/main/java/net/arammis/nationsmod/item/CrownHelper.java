package net.arammis.nationsmod.item;


import net.arammis.nationsmod.ModDataComponents;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
//Methods related to the crown's special item functionality.
public final class CrownHelper {
	private CrownHelper() {};
	//Deletes the crown from an specified player, either online or offline.
	public static boolean removeCrownFromPlayer(MinecraftServer server, Path playerData, UUID playerID, UUID nationID){
    	if (server == null || playerID == null || nationID == null || playerData == null){
			return false;
		}
		ServerPlayer onlinePlayer = server.getPlayerList().getPlayer(playerID);
		if (onlinePlayer != null){
			Inventory inv = onlinePlayer.getInventory();
			for (int i = 0; i < inv.getContainerSize(); i++){
				if (isNationCrown(inv.getItem(i), nationID)){
					inv.setItem(i, ItemStack.EMPTY);
					return true;
				}
			}
			return false;
		}
		Path datFile = playerData.resolve(playerID + ".dat");
		if (!Files.isRegularFile(datFile)){
			return false;
		}
		try {
			CompoundTag rootTag = NbtIo.readCompressed(datFile, NbtAccounter.unlimitedHeap());
			ListTag inventoryTag = rootTag.getList("Inventory", ListTag.TAG_COMPOUND);
			for (int i = inventoryTag.size()-1; i >= 0; i--){
				CompoundTag slotTag = inventoryTag.getCompound(i);
				ItemStack stack = ItemStack.parse(server.registryAccess(), slotTag).orElse(ItemStack.EMPTY);
				if (isNationCrown(stack, nationID)){
					inventoryTag.remove(i);
					NbtIo.writeCompressed(rootTag, datFile);
					return true;
				}
			}
		}
		catch (IOException e) {
			e.printStackTrace();
		}
		return false;
	}
	//Checks if the current inventory slot contains the specified crown.
	private static boolean isNationCrown(ItemStack stack, UUID nationID){
		if (stack != null && !stack.isEmpty() && nationID != null){
			if (!stack.is(ModItems.NATION_CROWN.get())) {
				return false;
			}
			UUID boundNationID = stack.get(ModDataComponents.NATION_ID.get());
			return nationID.equals(boundNationID);
		}
		return false;
	}
}
