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

	//saves members and leaders in each nation's own container
	public static class NationData{
		public Set<UUID> members = new HashSet<>();
		public Set<UUID> leaders = new HashSet<>();
	}
}
