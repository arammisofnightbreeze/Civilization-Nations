package net.arammis.nationsmod;

import com.mojang.authlib.GameProfile;
import net.arammis.nationsmod.item.CrownHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.*;

public class AdminNationManager {
	NationDataStorage storage = ServerEvents.getNationStorage();
private void syncStorage(){
	NationDataStorage current = ServerEvents.getNationStorage();
	if (current != null){
		this.storage = current;
	}
}
	private static NationManager nationManager;
	public static NationManager getNationManager(){
		return nationManager;
	}
	public boolean crownLocator(ServerPlayer admin, String nationName){
		syncStorage();
		if (nationName == null || nationName.isEmpty() || admin == null) {
			return false;
		}
		UUID nationID = storage.findNationID(nationName.trim());
		if (nationID == null){
			admin.sendSystemMessage(Component.literal("That nation was not found."));
			return false;
		}
		UUID crownWielder = storage.getNation(nationID).crownWielder;
		admin.sendSystemMessage(Component.literal("The crown wielder is: "+crownWielder));
		return true;
	}
	public boolean crownTransfer(ServerPlayer admin, String nationName, String targetName){
		syncStorage();
		if (nationName == null || nationName.isEmpty() || targetName == null || targetName.isEmpty() || admin == null){
			return false;
		}
		UUID nationID = storage.findNationID(nationName);
		MinecraftServer server = admin.getServer();
		if (server == null){
			admin.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		Path playerDataDir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
		if (nationID == null){
			admin.sendSystemMessage(Component.literal("The nation is invalid."));
			return false;
		}
		ServerPlayer online = server.getPlayerList().getPlayerByName(targetName);
		UUID playerID = null;
		if (online != null){
			playerID = online.getUUID();
		}
		else{
			GameProfileCache cache = server.getProfileCache();
			if (cache != null){
				Optional<GameProfile> cached = cache.get(targetName);
				if (cached.isPresent() && cached.get().getId() != null){
					playerID = cached.get().getId();
				}
			}
		}
		if (playerID == null){
			admin.sendSystemMessage(Component.literal("That player is not found."));
			return false;
		}
		NationDataStorage.NationData nationData = storage.getNation(storage.findNationID(nationName));
		if (nationData == null){
			admin.sendSystemMessage(Component.literal("The nation is invalid."));
			return false;
		}
		storage.clearPendingCrown(nationID);
		if (nationData.crownWielder != null){
			UUID crownWielder = nationData.crownWielder;
			CrownHelper.removeCrownFromPlayer(server, playerDataDir, crownWielder, nationID);
		}
		if (online != null){
			ItemStack crown = nationManager.createCrown(nationID, nationData.name);
			if (online.getInventory().add(crown)){
				storage.changeWielder(playerID, nationID);
				admin.sendSystemMessage(Component.literal("Crown successfully sent!"));
				online.sendSystemMessage(Component.literal("Crown successfully received!"));
			}
			else{
				storage.queuePendingCrown(nationID, playerID);
				admin.sendSystemMessage(Component.literal("Target player's inventory was full, so crown was queued."));
				online.sendSystemMessage(Component.literal("Your inventory was full, so the crown can be retrieved via /nation claimcrown"));
			}
		}
		else{
			storage.queuePendingCrown(nationID, playerID);
			admin.sendSystemMessage(Component.literal("Crown successfully queued!"));
		}
		return true;
	}
	public boolean storageSave(){
		syncStorage();
		storage.save();
		return true;
	}
	public boolean setLeader(ServerPlayer admin, String targetName){
		syncStorage();
		if (targetName == null || targetName.isBlank()){
			admin.sendSystemMessage(Component.literal("You need to give the player name to be promoted!"));
			return false;
		}
		MinecraftServer server = admin.getServer();
		if (server == null){
			admin.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		net.minecraft.server.players.GameProfileCache cache = server.getProfileCache();
		if (cache == null){
			admin.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		UUID targetID = cache.get(targetName).map(GameProfile::getId).orElse(null);
		if (targetID == null){
			admin.sendSystemMessage(Component.literal("Player "+targetName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(targetID);
		if (nationID == null){
			admin.sendSystemMessage(Component.literal("The player you want to promote has to be in a nation!"));
			return false;
		}
		if (storage.isLeader(targetID, nationID)){
			admin.sendSystemMessage(Component.literal("That player is already a leader!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		if (data != null && data.leaders != null){
			data.leaders.add(targetID);
			storage.save();
			admin.sendSystemMessage(Component.literal(targetName+" has been promoted to leader!"));
			return true;
		}
		return false;
	}
	public boolean setMember(ServerPlayer admin, String nationName, String targetName){
		syncStorage();
		if (targetName == null || targetName.isBlank()){
			admin.sendSystemMessage(Component.literal("You need to give the player name to be added as a member!"));
			return false;
		}
		MinecraftServer server = admin.getServer();
		if (server == null){
			admin.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		GameProfileCache cache = server.getProfileCache();
		if (cache == null){
			admin.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID = cache.get(targetName).map(GameProfile::getId).orElse(null);
		if (playerID == null){
			admin.sendSystemMessage(Component.literal("Player "+targetName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID != null){
			admin.sendSystemMessage(Component.literal(targetName+" is already in a nation!"));
			return false;
		}
		UUID targetNationID = storage.findNationID(nationName);
		if (targetNationID == null){
			admin.sendSystemMessage(Component.literal("Nation "+nationName+" could not be found."));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(targetNationID);
		if (data != null && data.members != null){
			data.members.add(playerID);
			storage.save();
			admin.sendSystemMessage(Component.literal(targetName+" has been added to the nation!"));
			nationManager.SyncDisplayNameForTarget(server.getPlayerList().getPlayerByName(targetName));
			nationManager.SyncDisplayNameForViewer(server.getPlayerList().getPlayerByName(targetName));
			return true;
		}
		return false;
	}
	public boolean removeMember(ServerPlayer admin, String targetName){
		syncStorage();
		if (targetName == null || targetName.isBlank()){
			admin.sendSystemMessage(Component.literal("You need to give the player name to be removed from the nation!"));
			return false;
		}
		MinecraftServer server = admin.getServer();
		if (server == null){
			admin.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID = admin.getServer().getProfileCache().get(targetName).map(GameProfile::getId).orElse(null);
		if (playerID == null){
			admin.sendSystemMessage(Component.literal("Player "+targetName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			admin.sendSystemMessage(Component.literal(targetName+" is not in a nation!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		if (data != null && data.members != null){
			if (storage.isLeader(playerID, nationID)){
				if (data.leaders.size() <= 1){
					admin.sendSystemMessage(Component.literal("You cannot remove the last leader, try disbanding instead."));
					return false;
				}
			}
			if (data.members.size()<=5){
				admin.sendSystemMessage(Component.literal("Nations must have a minimum of 5 members, try disbanding instead."));
				return false;
			}
			data.members.remove(playerID);
			data.leaders.remove(playerID);
			storage.save();
			admin.sendSystemMessage(Component.literal(targetName+" has left the nation!"));
			nationManager.SyncDisplayNameForViewer(server.getPlayerList().getPlayerByName(targetName));
			nationManager.SyncDisplayNameForTarget(server.getPlayerList().getPlayerByName(targetName));
			return true;
		}
		return false;
	}
	public boolean removeLeader(ServerPlayer admin, String targetName){
		syncStorage();
		if (targetName == null || targetName.isBlank()){
			admin.sendSystemMessage(Component.literal("You need to give the player name to be demoted!"));
			return false;
		}
		MinecraftServer server = admin.getServer();
		if (server == null){
			admin.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		GameProfileCache cache = server.getProfileCache();
		if (cache == null){
			admin.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID = cache.get(targetName).map(GameProfile::getId).orElse(null);
		if (playerID == null){
			admin.sendSystemMessage(Component.literal("Player "+targetName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			admin.sendSystemMessage(Component.literal("The player you want to demote has to be in a nation!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			admin.sendSystemMessage(Component.literal("That player is not a leader!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			admin.sendSystemMessage(Component.literal("You have to be a leader to demote someone!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		if (data != null && data.leaders != null){
			if (data.leaders.size() <= 1){
				admin.sendSystemMessage(Component.literal("You cannot demote the last leader, try disbanding instead."));
				return false;
			}
			data.leaders.remove(playerID);
			storage.save();
			admin.sendSystemMessage(Component.literal(targetName+" has been demoted as a leader!"));
			return true;
		}
		return false;
	}
	public boolean disbandNation(ServerPlayer admin, String nationName){
		syncStorage();
		if (storage == null){
			return false;
		}
		UUID nationID = storage.findNationID(nationName);
		if (nationID == null){
			admin.sendSystemMessage(Component.literal(nationName+" could not be found!"));
			return false;
		}
		NationDataStorage.NationData nationData = storage.getNation(nationID);
		MinecraftServer server = admin.getServer();
		if (nationData == null || server == null){
			admin.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
				return false;
			}
			Path playerDataDir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
			if (nationData.crownWielder != null){
				CrownHelper.removeCrownFromPlayer(server, playerDataDir, nationData.crownWielder, nationID);
			}
			storage.clearPendingCrown(nationID);
			Set<UUID> otherNationIDs = new HashSet<>();
			if (nationData.allies != null){
				otherNationIDs.addAll(nationData.allies);
			}
			if (nationData.enemies != null){
				otherNationIDs.addAll(nationData.enemies);
			}
			if (nationData.pendingAllies != null){
				otherNationIDs.addAll(nationData.pendingAllies);
			}
			if (nationData.pendingSurrender != null){
				otherNationIDs.addAll(nationData.pendingSurrender);
			}
			for (UUID otherID : otherNationIDs){
				storage.removeAllies(nationID, otherID);
				storage.removeEnemies(nationID, otherID);
			}
			Set<UUID> nationMembers = new HashSet<>(nationData.members);
			storage.removeNation(nationID);
			storage.save();
			for (ServerPlayer onlinePlayer : server.getPlayerList().getPlayers()){
				UUID ID = onlinePlayer.getUUID();
				if (nationMembers.contains(ID)){
					nationManager.SyncDisplayNameForTarget(onlinePlayer);
					nationManager.SyncDisplayNameForViewer(onlinePlayer);
				}
			}
			if (admin.getServer() != null) {
				admin.getServer().getPlayerList().broadcastSystemMessage(Component.literal(nationName + " has officially been disbanded!"), false);
			}
			return true;
	}
	public boolean nationInfo(ServerPlayer admin, String nationName){
		syncStorage();
		if (nationName == null || nationName.isBlank()){
			admin.sendSystemMessage(Component.literal("You must provide a nation name to give you the info for that nation!"));
			return false;
		}
		UUID nationID = storage.findNationID(nationName.trim());
		if (nationID == null){
			admin.sendSystemMessage(Component.literal(nationName+" could not be found!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		if (data == null){
			admin.sendSystemMessage(Component.literal(nationName+"'s data could not be loaded!"));
			return false;
		}
		admin.sendSystemMessage(Component.literal("The nation information is as follows: "));
		admin.sendSystemMessage(Component.literal("The nation name is: "+data.name));
		admin.sendSystemMessage(Component.literal("The nation crown is currently held by: "+data.crownWielder));
		admin.sendSystemMessage(Component.literal("The nation prefix is: "+data.prefix));
		admin.sendSystemMessage(Component.literal("The nation's allies are: "+data.allies));
		admin.sendSystemMessage(Component.literal("The nation's enemies are: "+data.enemies));
		admin.sendSystemMessage(Component.literal("The nation's pending crown recipient is: "+data.pendingCrownRecipientPlayerID));
		admin.sendSystemMessage(Component.literal("The nation's pending allies are: "+data.pendingAllies));
		admin.sendSystemMessage(Component.literal("The nation's pending surrenders are: "+data.pendingSurrender));
		admin.sendSystemMessage(Component.literal("The nation's members are: "+data.members));
		admin.sendSystemMessage(Component.literal("The nation's leaders are: "+data.leaders));
		return true;
	}

}
