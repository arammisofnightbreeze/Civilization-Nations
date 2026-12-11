package net.arammis.nationsmod;

import com.google.common.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.*;
import java.nio.file.Files;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

//creates the nation JSON storage file so its human-readable and editable if needed.
public class NationDataStorage {
	private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

	//allows the file to be created if it has not been already
	public void load() {
		nationDataStorage.clear();
		if (Files.notExists(storageFilePath)) {
			save();
			return;
		}
		try {
			String json = Files.readString(storageFilePath);
			Type mapType = new TypeToken<Map<UUID, NationData>>() {}.getType();
			Map<UUID, NationData> loaded = gson.fromJson(json, mapType);
			if (loaded != null){
				nationDataStorage.putAll(loaded);
			}
		}
		catch (IOException e) {
			NationsMod.LOGGER.error("Failed to load nation data to {}", storageFilePath, e);
		}
	}
	public Collection<NationData> getAllNations(){
		return nationDataStorage.values();
	}

	//Saves the file to the set storage path
	public void save() {
		String json = gson.toJson(nationDataStorage);
		try {
			Files.writeString(storageFilePath, json);
		}
		catch (IOException e) {
			NationsMod.LOGGER.error("Failed to save nation data to {}", storageFilePath, e);
		}
	}

	//creating the variables to be called later
	private final Map<UUID, NationData> nationDataStorage = new HashMap<>();
	private final Path storageFilePath;
	private static NationManager nationManager;
	public static NationManager getNationManager(){
		return nationManager;
	}

	//Sets the storage file path
	public NationDataStorage(MinecraftServer server) {
		this.storageFilePath = server.getWorldPath(LevelResource.ROOT).resolve("nation_leaders.json");
	}
	//Used to determine if a player is a nation member or not
	public boolean isMember(UUID playerUuid, UUID nationID){
		NationData data = nationDataStorage.get(nationID);
		if (data == null || data.members == null){
			return false;
		}
		return data.members.contains(playerUuid);
	}

	//used to determine if a player is a nation leader or not
	public boolean isLeader(UUID playerUuid, UUID nationID) {
		NationData data = nationDataStorage.get(nationID);
		if (data == null || data.members == null) {
			return false;
		}
		return data.leaders.contains(playerUuid);

	}

	//saves related information in each nation's own container
	public static class NationData{
		public Set<UUID> members = new HashSet<>();
		public Set<UUID> leaders = new HashSet<>();
		public String name;
		public String prefix;
		public Set<UUID> allies = new HashSet<>();
		public Set<UUID> enemies = new HashSet<>();
		public Set<UUID> pendingAllies = new HashSet<>();
		public Set<UUID> pendingSurrender = new HashSet<>();
		public UUID pendingCrownRecipientPlayerID = null;
		UUID crownWielder = null;
		boolean isCaptured = false;
	}
	//used to determine if a given nation name is already in use.
	public boolean hasNationName(String nation_name){
		if (nation_name == null){
			return false;
		}
		for (NationData data : nationDataStorage.values()){
			if (data == null){
				continue;
			}
			if (data.name != null && data.name.equalsIgnoreCase(nation_name)){
				return true;
			}
		}
		return false;
	}
	public boolean hasNationPrefix(String nation_prefix){
		if (nation_prefix == null){
			return false;
		}
		for (NationData data : nationDataStorage.values()){
			if (data == null){
				continue;
			}
			if (data.prefix != null && data.prefix.equalsIgnoreCase(nation_prefix)){
				return true;
			}
		}
		return false;
	}
	public void putNation(UUID nationID, NationData data){
		if (nationID != null && data != null){
			nationDataStorage.put(nationID,data);
		}
	}
	public void removeNation(UUID nationID){
		if (nationID != null){
			nationDataStorage.remove(nationID);
			for (NationData data : nationDataStorage.values()){
				if (data.allies != null){
					data.allies.remove(nationID);
				}
				if (data.enemies != null){
					data.enemies.remove(nationID);
				}
				if (data.pendingSurrender != null){
					data.pendingSurrender.remove(nationID);
				}
				if (data.pendingAllies != null){
					data.pendingAllies.remove(nationID);
				}
			}
			if (claimedChunks != null){
				Iterator<Map.Entry<String, List<UUID>>> iterator = claimedChunks.entrySet().iterator();
				while (iterator.hasNext()){
					Map.Entry<String, List<UUID>> entry = iterator.next();
					List<UUID> claimants = entry.getValue();
					if (claimants != null){
						claimants.remove(nationID);
						if (claimants.isEmpty()){
							iterator.remove();
						}
					}
				}
			}
			save();
		}
	}
	public UUID findPlayerNation(UUID playerID){
		if (playerID != null){
			for (Map.Entry<UUID, NationData> entry : nationDataStorage.entrySet()){
				NationData data = entry.getValue();
				if (data != null && data.members != null && data.members.contains(playerID)){
					return entry.getKey();
				}
			}
		}
		return null;
	}
	public String findNationName(UUID nationID){
		if (nationID != null){
			NationData data = nationDataStorage.get(nationID);
			if (data != null){
				return data.name;
			}
		}
		return null;
	}

	public NationData getNation(UUID nationID){
		if (nationID == null){
			return null;
		}
		return nationDataStorage.get(nationID);
	}
	public UUID findNationID(String nationName){
		if (nationName != null && !nationName.isBlank()){
			for (Map.Entry<UUID, NationData> entry : nationDataStorage.entrySet()){
				if (entry.getValue().name != null && entry.getValue().name.equalsIgnoreCase(nationName.trim())){
					return entry.getKey();
				}
			}
		}
		return null;
	}
	public boolean isAlly(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null){
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				return (data1.allies.contains(nation2));
			}
		}
		return false;
	}
	public boolean isPendingAlly(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null){
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				return (data1.pendingAllies.contains(nation2) || data2.pendingAllies.contains(nation1));
			}
		}
		return false;
	}
	public boolean isPendingSurrender(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null){
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				return (data1.allies.contains(nation2));
			}
		}
		return false;
	}
	public boolean isEnemy(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null){
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				return (data1.enemies.contains(nation2) || data2.enemies.contains(nation1));
			}
		}
		return false;
	}
	//returns the isCaptured boolean of the requested nation;
	public boolean isCaptured(UUID nation){
		if (nation != null){
    		NationData data = getNation(nation);
			if (data != null){
				return data.isCaptured;
			}
		}
		return false;
	}
	public void setEnemies(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null) {
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				data1.enemies.add(nation2);
				data2.enemies.add(nation1);
				save();
			}
		}
	}
	public void setAllies(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null) {
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				data1.allies.add(nation2);
				data2.allies.add(nation1);
				data1.pendingAllies.remove(nation2);
				data2.pendingAllies.remove(nation1);
				save();
			}
		}
	}
	public void setPendingAllies(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null) {
			NationData data2 = nationDataStorage.get(nation2);
			if (data2 != null){
				data2.pendingAllies.add(nation1);
				save();
			}
		}
	}
	public void setPendingSurrender(UUID nation1, UUID nation2){ //nation1 surrendering to nation2
		if (nation1 != null && nation2 != null) {
			NationData data2 = nationDataStorage.get(nation2);
			if (data2 != null){
				data2.pendingSurrender.add(nation1);
				save();
			}
		}
	}
	public void removeEnemies(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null) {
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				data1.enemies.remove(nation2);
				data2.enemies.remove(nation1);
				data1.pendingSurrender.remove(nation2);
				data2.pendingSurrender.remove(nation1);
				save();
			}
		}
	}
	public void removeAllies(UUID nation1, UUID nation2){
		if (nation1 != null && nation2 != null) {
			NationData data1 = nationDataStorage.get(nation1);
			NationData data2 = nationDataStorage.get(nation2);
			if (data1 != null && data2 != null){
				data1.allies.remove(nation2);
				data2.allies.remove(nation1);
				data1.pendingSurrender.remove(nation2);
				data2.pendingSurrender.remove(nation1);
				save();
			}
		}
	}
	public void transferCrown(UUID playerID, UUID playerID1, ItemStack crown, MinecraftServer server){
		if (playerID != null && playerID1 != null && crown != null  && !crown.isEmpty() && server != null){
			ServerPlayer fromPlayer = server.getPlayerList().getPlayer(playerID);
			ServerPlayer toPlayer = server.getPlayerList().getPlayer(playerID1);
			if (fromPlayer != null && toPlayer != null){
				fromPlayer.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				toPlayer.getInventory().add(crown);
				UUID crownNationID = crown.get(ModDataComponents.NATION_ID.get());
				changeWielder(playerID1, crownNationID);
				save();
			}
		}
	}
	public void changeWielder(UUID newWielderID, UUID nationID) {
		NationData data = getNation(nationID);
		if (data == null) {
			return;
		}
		UUID oldWielderID = data.crownWielder;
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server == null) {
			return;
		}
		ServerPlayer oldWielderPlayer = oldWielderID != null ? server.getPlayerList().getPlayer(oldWielderID) : null;
		ServerPlayer newWielderPlayer = newWielderID != null ? server.getPlayerList().getPlayer(newWielderID) : null;
		data.crownWielder = newWielderID;
		if (newWielderID != null) {
			data.isCaptured = !isMember(newWielderID, nationID);
		}
		data.isCaptured = !isMember(newWielderID, nationID);
		if (nationManager != null){
			if (oldWielderPlayer != null){
				nationManager.SyncDisplayNameForTarget(oldWielderPlayer);
				nationManager.SyncDisplayNameForViewer(oldWielderPlayer);
			}
			if (newWielderPlayer != null){
				nationManager.SyncDisplayNameForViewer(newWielderPlayer);
				nationManager.SyncDisplayNameForTarget(newWielderPlayer);
			}
		}
		save();
	}
	public void queuePendingCrown(UUID owningNationID, UUID recipientPlayerID){
		if (owningNationID != null && recipientPlayerID != null) {
			NationData data = getNation(owningNationID);
			if (data != null) {
				data.pendingCrownRecipientPlayerID = recipientPlayerID;
				data.isCaptured = !isMember(recipientPlayerID, owningNationID);
				changeWielder(null, owningNationID);
				save();
			}
		}
	}
	public void clearPendingCrown(UUID owningNationID){
		if (owningNationID != null){
			NationData data = getNation(owningNationID);
			if (data != null){
				data.pendingCrownRecipientPlayerID = null;
				save();
			}
		}
	}
	public List<NationData> getPendingCrownRecipients(UUID recipientPlayerID){
		List<NationData> pendingCrown = new ArrayList<>();
		if (recipientPlayerID != null) {
			for (NationData data : nationDataStorage.values()) {
				if (recipientPlayerID.equals(data.pendingCrownRecipientPlayerID)) {
					pendingCrown.add(data);
				}
			}
		}
		return pendingCrown;
	}
	public Map<String, List<UUID>> claimedChunks = new HashMap<>();
}
