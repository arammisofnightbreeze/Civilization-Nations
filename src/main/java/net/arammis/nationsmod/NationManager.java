package net.arammis.nationsmod;

import com.mojang.authlib.GameProfile;
import net.arammis.nationsmod.item.CrownHelper;
import net.arammis.nationsmod.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.Optional;
//For the commands that let you use the mod.
public class NationManager {
	NationDataStorage storage = ServerEvents.getNationStorage();
	//Method that creates a nation.
	public boolean createNation(ServerPlayer player, String nation_name, String nation_prefix, List<String> initial_members) {
		Set<String> seenNames = new HashSet<>();
		Set<UUID> seenUUIDs = new HashSet<>();
		seenUUIDs.add(player.getUUID());
		List<UUID> resolvedMemberUUIDs = new ArrayList<>();
		//ensures player names are actually given
		if (initial_members == null || initial_members.size() != 4) {
			player.sendSystemMessage(Component.literal("You must give 4 other player names to found the nation!"));
			return false;
		}
		//Searches each of the given strings for player names.
		for (String rawName : initial_members) {
			String trimmed = rawName == null ? "" : rawName.trim();
			String lowerName = trimmed.toLowerCase(Locale.ROOT);
			//Handles if the player did not give a name
			if (trimmed.isEmpty()){
				player.sendSystemMessage(Component.literal("You must give 4 other player names to found the nation!"));
				return false;
			}
			//Handles if the player listed themselves
			if (trimmed.equalsIgnoreCase(player.getGameProfile().getName())){
				player.sendSystemMessage(Component.literal("You cannot list yourself as one of the other 4 players!"));
				return false;
			}
			if (!seenNames.add(lowerName)){
				player.sendSystemMessage(Component.literal("You cannot list duplicate players!"));
				return false;
			}
			MinecraftServer server = player.getServer();
			if (server == null){
				return false;
			}
			GameProfileCache profileCache = server.getProfileCache();
			if (profileCache == null){
				player.sendSystemMessage(Component.literal(trimmed+" is not a recognized player!"));
				return false;
			}
			Optional<GameProfile> profileOpt = server.getProfileCache().get(trimmed);

			if (profileOpt.isEmpty()){
				player.sendSystemMessage(Component.literal(trimmed+" is not a recognized player!"));
				return false;
			}
			//If the UUID looked up does not match a player
			UUID targetUUID = profileOpt.get().getId();
			if (!seenUUIDs.add(targetUUID)){
				player.sendSystemMessage(Component.literal(trimmed+" is not a recognized player!"));
				return false;
			}
			resolvedMemberUUIDs.add(targetUUID);
		}
		String trimmedName = nation_name.trim();
		String trimmedPrefix = nation_prefix.trim();
		if (trimmedName.isEmpty()){
			player.sendSystemMessage(Component.literal("You must give a nation name!"));
			return false;
		}
		if (trimmedName.length() > 32){
			player.sendSystemMessage(Component.literal("That nation name is too long, limit is 32 characters."));
			return false;
		}
		if (trimmedPrefix.isEmpty()){
			player.sendSystemMessage(Component.literal("You must give a nation prefix!"));
			return false;
		}
		if (trimmedPrefix.length() > 8){
			player.sendSystemMessage(Component.literal("That nation prefix is too long, limit is 8 characters."));
			return false;
		}
		if (storage.hasNationName(trimmedName)){
			player.sendSystemMessage(Component.literal("That nation name is already in use."));
			return false;
		}
		if (storage.hasNationPrefix(trimmedPrefix)){
			player.sendSystemMessage(Component.literal("That nation prefix is already in use."));
			return false;
		}
		boolean hasEmptySlot = false;
		for (ItemStack slotStack : player.getInventory().items){
			if (slotStack.isEmpty()){
				hasEmptySlot = true;
				break;
			}
		}
		if (!hasEmptySlot){
			player.sendSystemMessage(Component.literal("You must have the inventory space for the crown item!"));
			return false;
		}
		//The code that handles the configured item being consumed to create the nation.  Code is skipped if in config it is false.
		if (NationsConfig.REQUIRE_FOUNDING_ITEM.get()){
			String rawItemID = NationsConfig.FOUNDING_ITEM_ID.get();
			 ResourceLocation itemLocation = ResourceLocation.tryParse(rawItemID);
			 if (itemLocation == null){
				 player.sendSystemMessage(Component.literal("The configured item ID to setup the nation is invalid, please check the config file."));
				 return false;
			 }
			 var itemOpt = BuiltInRegistries.ITEM.getOptional(itemLocation);
			 if (itemOpt.isEmpty() || itemOpt.get() == Items.AIR){
				 player.sendSystemMessage(Component.literal("You must have the configured item to create a nation!"));
				return false;
			}
			 Item targetItem = itemOpt.get();
			 int requiredAmount = NationsConfig.FOUNDING_ITEM_AMOUNT.get();
			 int totalCount = 0;
			 for (ItemStack stack : player.getInventory().items){
				 if (!stack.isEmpty() && stack.is(targetItem)){
					 totalCount = stack.getCount()+totalCount;
				 }
			 }
			 //Checks if the user has enough of the item
			 if (totalCount < requiredAmount){
				 player.sendSystemMessage(Component.literal("You dont have enough of the required item to create a nation!"));
				 return false;
			 }
			 int remainingToRemove = requiredAmount;
			 //Removes the item amount from the users inventory
			 for (ItemStack stack : player.getInventory().items){
				 if (!stack.isEmpty() && stack.is(targetItem)){
					 int toRemove = Math.min(remainingToRemove, stack.getCount());
					 stack.shrink(toRemove);
					 remainingToRemove = remainingToRemove - toRemove;
					 if (remainingToRemove <= 0){break;}
				 }
			 }
		}
		UUID nationID = UUID.randomUUID();
		NationDataStorage.NationData newNation = new NationDataStorage.NationData();
		newNation.name = trimmedName;
		newNation.prefix = trimmedPrefix;
		newNation.leaders.add(player.getUUID());
		newNation.members.add(player.getUUID());
		newNation.members.addAll(resolvedMemberUUIDs);
		storage.putNation(nationID, newNation);
		storage.save();
		ItemStack crownStack = new ItemStack(ModItems.NATION_CROWN.get());
		var protectionHolder = player.serverLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
		crownStack.enchant(protectionHolder, 10);
		crownStack.set(ModDataComponents.NATION_ID.get(), nationID);
		crownStack.set(DataComponents.CUSTOM_NAME, Component.literal("Crown of "+trimmedName));
		player.getInventory().add(crownStack);
		if (player.getServer() != null) {
			player.getServer().getPlayerList().broadcastSystemMessage(Component.literal(trimmedName + " has officially been founded!"), false);
		}
		return true;
	}

	//Method that disbands a nation.
	public boolean disbandNation(ServerPlayer player){
		if (storage == null){
			return false;
		}
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You are not part of a nation!"));
			return false;
		}
		String nationName = storage.findNationName(nationID);
		if (storage.isLeader(playerID, nationID)){
			NationDataStorage.NationData nationData = storage.getNation(nationID);
			MinecraftServer server = player.getServer();
			boolean crownRemoved = false;
			if (nationData == null || server == null){
				player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
				return false;
			}
			Path playerDataDir = server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
			//Checks the crown's nation leaders for the crown item first.
			for (UUID leaderID : nationData.leaders){
				if (CrownHelper.removeCrownFromPlayer(server, playerDataDir, leaderID, nationID)){
					crownRemoved = true;
					break;
				}
			}
			//Checks the rest of the online players for the ID.
			if (!crownRemoved){
				Set<UUID> candidateIDs = new LinkedHashSet<>();
				Set<UUID> checkedIDs = new LinkedHashSet<>(nationData.leaders);
				for (ServerPlayer onlinePlayer:server.getPlayerList().getPlayers()){
					UUID onlineID = onlinePlayer.getUUID();
					if (checkedIDs.add(onlineID)){
						candidateIDs.add(onlineID);
					}
				}
				if (Files.isDirectory(playerDataDir)){
					try (DirectoryStream<Path> stream = Files.newDirectoryStream(playerDataDir, "*.dat")) {
						for (Path file : stream) {
							String fileName = file.getFileName().toString();
							String uuidStr = null;
							if (fileName.endsWith(".dat")) {
								uuidStr = fileName.substring(0, fileName.length() - 4);
								try {
									UUID offlineID = UUID.fromString(uuidStr);
									if (checkedIDs.add(offlineID)) {
										candidateIDs.add(offlineID);
									}
								} catch (IllegalArgumentException ignored) {}
							}
						}
					}
					catch (IOException e){
						e.printStackTrace();
					}
				}
				for (UUID candidateID : candidateIDs){
					if (CrownHelper.removeCrownFromPlayer(server, playerDataDir, candidateID, nationID)){
						break;
					}
				}
			}
			storage.removeNation(nationID);
			storage.save();
			if (player.getServer() != null) {
				player.getServer().getPlayerList().broadcastSystemMessage(Component.literal(nationName + " has officially been disbanded!"), false);
			}
			return true;
		}
		player.sendSystemMessage(Component.literal("You are not a leader of the nation!"));
		return false;
	}
	//Method that adds a leader.
	public boolean addLeader(ServerPlayer player, String playerName){
		if (playerName == null || playerName.isBlank()){
			player.sendSystemMessage(Component.literal("You need to give the player name to be promoted!"));
			return false;
		}
		UUID playerID = player.getUUID();
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID2 = player.getServer().getProfileCache().get(playerName).map(GameProfile::getId).orElse(null);
		if (playerID2 == null){
			player.sendSystemMessage(Component.literal("Player "+playerName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(playerID);
		UUID nationID2 = storage.findPlayerNation(playerID2);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You have to be in a nation to use that command!"));
			return false;
		}
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("The player you want to promote has to be in a nation!"));
			return false;
		}
		if (!nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You must both be in the same nation!"));
			return false;
		}
		if (playerID.equals(playerID2)){
			player.sendSystemMessage(Component.literal("You cannot promote yourself!"));
			return false;
		}
		if (storage.isLeader(playerID2, nationID)){
			player.sendSystemMessage(Component.literal("That player is already a leader!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You have to be a leader to promote someone!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		if (data != null && data.leaders != null){
			data.leaders.add(playerID2);
			storage.save();
			player.sendSystemMessage(Component.literal(playerName+" has been promoted to leader!"));
			return true;
		}
		return false;
	}
	//Method that removes a leader.
	public boolean removeLeader(ServerPlayer player, String playerName){
		if (playerName == null || playerName.isBlank()){
			player.sendSystemMessage(Component.literal("You need to give the player name to be demoted!"));
			return false;
		}
		UUID playerID = player.getUUID();
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID2 = player.getServer().getProfileCache().get(playerName).map(GameProfile::getId).orElse(null);
		if (playerID2 == null){
			player.sendSystemMessage(Component.literal("Player "+playerName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(playerID);
		UUID nationID2 = storage.findPlayerNation(playerID2);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You have to be in a nation to use that command!"));
			return false;
		}
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("The player you want to demote has to be in a nation!"));
			return false;
		}
		if (!nationID.equals(nationID2)) {
			player.sendSystemMessage(Component.literal("You must both be in the same nation!"));
			return false;
		}
		if (!storage.isLeader(playerID2, nationID)){
			player.sendSystemMessage(Component.literal("That player is not a leader!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You have to be a leader to demote someone!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID2);
		if (data != null && data.leaders != null){
			if (data.leaders.size() <= 1){
				player.sendSystemMessage(Component.literal("You cannot demote the last leader, try disbanding instead."));
				return false;
			}
			data.leaders.remove(playerID2);
			storage.save();
			player.sendSystemMessage(Component.literal(playerName+" has been demoted as a leader!"));
			return true;
		}
		return false;
	}
	//Method that adds a player.
	public boolean addPlayer(ServerPlayer player, String playerName){
		if (playerName == null || playerName.isBlank()){
			player.sendSystemMessage(Component.literal("You need to give the player name to be added as a member!"));
			return false;
		}
		UUID playerID = player.getUUID();
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID2 = player.getServer().getProfileCache().get(playerName).map(GameProfile::getId).orElse(null);
		if (playerID2 == null){
			player.sendSystemMessage(Component.literal("Player "+playerName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(playerID);
		UUID nationID2 = storage.findPlayerNation(playerID2);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You have to be in a nation to add someone as a member!"));
			return false;
		}
		if (nationID2 != null){
			player.sendSystemMessage(Component.literal(playerName+" is already in a nation!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You have to be a leader to add someone to your nation!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		if (data != null && data.members != null){
			data.members.add(playerID2);
			storage.save();
			player.sendSystemMessage(Component.literal(playerName+" has been added to your nation!"));
			return true;
		}
		return false;
	}
	//Method that removes a player.
	public boolean removePlayer(ServerPlayer player, String playerName){
		if (playerName == null || playerName.isBlank()){
			player.sendSystemMessage(Component.literal("You need to give the player name to be removed from your nation!"));
			return false;
		}
		UUID playerID = player.getUUID();
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID2 = player.getServer().getProfileCache().get(playerName).map(GameProfile::getId).orElse(null);
		if (playerID2 == null){
			player.sendSystemMessage(Component.literal("Player "+playerName+" could not be found."));
			return false;
		}
		UUID nationID = storage.findPlayerNation(playerID);
		UUID nationID2 = storage.findPlayerNation(playerID2);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You have to be in a nation to remove someone!"));
			return false;
		}
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal(playerName+" is not in a nation!"));
			return false;
		}
		if (!nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You have to be in the same nation to remove someone!"));
			return false;
		}
		if (storage.isLeader(playerID2, nationID2)){
			if (playerID.equals(playerID2)){
				NationDataStorage.NationData data = storage.getNation(nationID2);
				if (data != null && data.leaders != null && data.members != null){
					if (data.leaders.size() <= 1){
						player.sendSystemMessage(Component.literal("You cannot remove the last leader, try disbanding instead."));
						return false;
					}
					if (data.members.size()<=5){
						player.sendSystemMessage(Component.literal("Nations must have a minimum of 5 members, try disbanding instead."));
						return false;
					}
					data.leaders.remove(playerID2);
					data.members.remove(playerID2);
					storage.save();
					player.sendSystemMessage(Component.literal("You have left the nation!"));
					return true;
				}
			}
			player.sendSystemMessage(Component.literal("You cannot remove another leader from a nation, try demoting instead, and then removing the member."));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			if (playerID.equals(playerID2)){
				NationDataStorage.NationData data = storage.getNation(nationID2);
				if (data != null && data.members != null){
					if (data.members.size()<=5){
						player.sendSystemMessage(Component.literal("Nations must have a minimum of 5 members, try disbanding instead."));
						return false;
					}
					data.members.remove(playerID2);
					storage.save();
					player.sendSystemMessage(Component.literal("You have left the nation!"));
					return true;
				}
				return false;
			}
			player.sendSystemMessage(Component.literal("You have to be a leader to remove someone else from your nation!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID2);
		if (data != null && data.members != null){
			if (data.members.size()<=5){
				player.sendSystemMessage(Component.literal("Nations must have a minimum of 5 members, try disbanding instead."));
				return false;
			}
			data.members.remove(playerID2);
			storage.save();
			player.sendSystemMessage(Component.literal(playerName+" has left the nation!"));
			return true;
		}
		return false;
	}
	public boolean sendNationChat(ServerPlayer player, String message){
		if (message.isBlank()){
			player.sendSystemMessage(Component.literal("You cannot send a blank chat message!"));
			return false;
		}
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You are not in a nation!"));
			return false;
		}
		MinecraftServer server = player.serverLevel().getServer();
		if (server == null){
			return false;
		}
		for (ServerPlayer target : player.serverLevel().getServer().getPlayerList().getPlayers()){
			UUID targetNation = storage.findPlayerNation(target.getUUID());
			if (targetNation == null){
				continue;
			}
			if (Objects.equals(nationID, targetNation)){
				target.sendSystemMessage(Component.literal("[Nation] " + player.getName().getString() + ": "+message));
			}
		}
		return true;
	}
	public boolean claimChunk(ServerPlayer player){
		if (player.getServer() == null){
			return false;
		}
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be in a nation to claim a chunk"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You have to be a leader to claim chunks for your nation!"));
			return false;
		}
		String chunkKey = player.serverLevel().dimension().location() + ":" + player.chunkPosition().x + ":" + player.chunkPosition().z;
		List<UUID> claimants = storage.claimedChunks.computeIfAbsent(chunkKey, k -> new ArrayList<>());
		if (claimants.contains(nationID)){
			player.sendSystemMessage(Component.literal("Your nation has already claimed this chunk!"));
			return false;
		}
		claimants.add(nationID);
		storage.save();
		player.sendSystemMessage(Component.literal("Chunk has been claimed!"));
		return true;
	}
	public boolean unclaimChunk(ServerPlayer player){
		if (player.getServer() == null){
			return false;
		}
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be in a nation to claim a chunk"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You have to be a leader to claim chunks for your nation!"));
			return false;
		}
		String chunkKey = player.serverLevel().dimension().location() + ":" + player.chunkPosition().x + ":" + player.chunkPosition().z;
		List<UUID> claimants = storage.claimedChunks.get(chunkKey);
		if (claimants == null || !claimants.contains(nationID)){
			player.sendSystemMessage(Component.literal("This chunk is not claimed by your nation!"));
			return false;
		}
		claimants.remove(nationID);
		if (claimants.isEmpty()){
			storage.claimedChunks.remove(chunkKey);
		}
		storage.save();
		player.sendSystemMessage(Component.literal("Chunk has been unclaimed!"));
		return true;

	}
	public boolean whoClaimedChunk(ServerPlayer player){
		String chunkKey = player.serverLevel().dimension().location() + ":" + player.chunkPosition().x + ":" + player.chunkPosition().z;
		List<UUID> claimants = storage.claimedChunks.get(chunkKey);
		if (claimants == null || claimants.isEmpty()){
			player.sendSystemMessage(Component.literal("Chunk is unowned!"));
			return true;
		}
		List<String> names = new ArrayList<>();
		for (UUID claimantID : claimants){
			String nationName = storage.findNationName(claimantID);
			if (nationName == null){
				continue;
			}
			names.add(nationName);
		}
		if (names.isEmpty()){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		if (names.size() > 1){
			player.sendSystemMessage(Component.literal("Nations that have claimed this chunk: " + String.join(", ", names)));
			return true;
		}
		player.sendSystemMessage(Component.literal("This chunk is claimed by: " + names.get(0)));
		return true;
	}
	private final Map<UUID, String> lastPlayerChunk = new HashMap<>();
	public String chunkStatus(ServerPlayer player){
		String chunkKey = player.serverLevel().dimension().location() + ":" + player.chunkPosition().x + ":" + player.chunkPosition().z;
		List<UUID> claimants = storage.claimedChunks.get(chunkKey);
		if (claimants == null || claimants.isEmpty()){
			return "";
		}
		if (claimants.size() >1){
			return "Disputed";
		}
		return storage.findNationName(claimants.get(0));
	}
	public void chunkStatusUpdate(ServerPlayer player){
		String chunkKey = player.serverLevel().dimension().location() + ":" + player.chunkPosition().x + ":" + player.chunkPosition().z;
		String previousChunk = lastPlayerChunk.get(player.getUUID());
		if (!Objects.equals(previousChunk, chunkKey)){
			lastPlayerChunk.put(player.getUUID(), chunkKey);
			String status = chunkStatus(player);
			if (status != null && !status.isBlank()){
				player.displayClientMessage(Component.literal(status), true);
			}
		}
	}
	public boolean listMembers(ServerPlayer player, String nationName){
		UUID nationID;
		if (nationName == null) {
			UUID playerID = player.getUUID();
			nationID = storage.findPlayerNation(playerID);
			if (nationID == null){
				player.sendSystemMessage(Component.literal("You are not in a nation!"));
				return false;
			}
		}
		else{
			if (nationName.isBlank()){
				player.sendSystemMessage(Component.literal("You cannot submit a blank nation name!"));
				return false;
			}
			else {
				nationID = storage.findNationID(nationName);
				if (nationID == null){
					player.sendSystemMessage(Component.literal("That nation does not exist!"));
					return false;
				}
			}
		}
		NationDataStorage.NationData nationData = storage.getNation(nationID);
		nationName = nationData.name;
		List<String> memberNames = new ArrayList<>();
		if (player.getServer() == null) {
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		GameProfileCache cache = player.getServer().getProfileCache();
		if (cache == null) {
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		for (UUID playersID : nationData.members) {
			if (playersID != null) {
				Optional<GameProfile> profile = cache.get(playersID);
				if (profile.isPresent()) {
					String playerName = profile.get().getName();
					memberNames.add(playerName);
				}
				else{
					memberNames.add("Invalid Player");
				}
			}
		}
		player.sendSystemMessage(Component.literal("The members of "+nationName+" are: "+ String.join(", ", memberNames)));
		return true;
	}
	public boolean listLeaders(ServerPlayer player, String nationName){
		UUID nationID;
		if (nationName == null) {
			UUID playerID = player.getUUID();
			nationID = storage.findPlayerNation(playerID);
			if (nationID == null){
				player.sendSystemMessage(Component.literal("You are not in a nation!"));
				return false;
			}
		}
		else{
			if (nationName.isBlank()){
				player.sendSystemMessage(Component.literal("You cannot submit a blank nation name!"));
				return false;
			}
			else {
				nationID = storage.findNationID(nationName);
				if (nationID == null){
					player.sendSystemMessage(Component.literal("That nation does not exist!"));
					return false;
				}
			}
		}
		NationDataStorage.NationData nationData = storage.getNation(nationID);
		nationName = nationData.name;
		List<String> leaderNames = new ArrayList<>();
		if (player.getServer() == null) {
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		GameProfileCache cache = player.getServer().getProfileCache();
		if (cache == null) {
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		for (UUID playersID : nationData.leaders) {
			if (playersID != null) {
				Optional<GameProfile> profile = cache.get(playersID);
				if (profile.isPresent()) {
					String playerName = profile.get().getName();
					leaderNames.add(playerName);
				}
				else{
					leaderNames.add("Invalid Player");
				}
			}
		}
		player.sendSystemMessage(Component.literal("The leaders of "+nationName+" are: "+ String.join(", ", leaderNames)));
		return true;
	}
}
