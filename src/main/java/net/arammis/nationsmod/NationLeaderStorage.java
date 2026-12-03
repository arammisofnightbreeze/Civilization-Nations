package net.arammis.nationsmod;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

//creates the nation leader JSON storage file so its human readable and editable if needed.
public class NationLeaderStorage {
	private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

	//alows the file to be created if it has not been already
	public void load() {
		nationLeaders.clear();
		if (Files.notExists(storageFilePath)){
			save();
			return;
		}
	}

	//creating the variables to be called later
	private final Map<UUID, Set<UUID>> nationLeaders = new HashMap<>();
	private final Path storageFilePath;

	//filling the storage file with the nation leader information
	public NationLeaderStorage(MinecraftServer server) {
		this.storageFilePath = server.getWorldPath(LevelResource.ROOT).resolve("nation_leaders.json");
	}

	//used to determine if a player is a nation leader or not
	public boolean isLeader(UUID playerUuid, UUID nationID) {
		Set<UUID> leaders = nationLeaders.get(nationID);
		if (leaders == null) {
			return false;
		} else return leaders.contains(playerUuid);

	}
}
