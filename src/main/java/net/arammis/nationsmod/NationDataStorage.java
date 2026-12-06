package net.arammis.nationsmod;

import com.google.common.reflect.TypeToken;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.util.*;
import java.nio.file.Files;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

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

	public Map<String, List<UUID>> claimedChunks = new HashMap<>();
}
