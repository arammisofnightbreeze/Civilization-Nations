package net.arammis.nationsmod;

import com.mojang.authlib.GameProfile;
import net.arammis.nationsmod.item.CrownHelper;
import net.arammis.nationsmod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.Optional;

//For the commands that let you use the mod.
public class NationManager {
	NationDataStorage storage = ServerEvents.getNationStorage();
	private void syncStorage(){
		NationDataStorage current = ServerEvents.getNationStorage();
		if (current != null){
			this.storage = current;
		}
	}
	//Method that creates a nation.
	public boolean createNation(ServerPlayer player, String nation_name, String nation_prefix, List<String> initial_members) {
		syncStorage();
		Set<String> seenNames = new HashSet<>();
		Set<UUID> seenUUIDs = new HashSet<>();
		seenUUIDs.add(player.getUUID());
		List<UUID> resolvedMemberUUIDs = new ArrayList<>();
		UUID playerID = player.getUUID();
		if (storage.findPlayerNation(playerID) != null){
			player.sendSystemMessage(Component.literal("You cannot be in a nation and found one!"));
			return false;
		}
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
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		MinecraftServer server = player.getServer();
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
		ItemStack crownStack = createCrown(nationID, trimmedName);
		player.getInventory().add(crownStack);
		storage.changeWielder(playerID, nationID);
		storage.save();
		if (player.getServer() != null) {
			player.getServer().getPlayerList().broadcastSystemMessage(Component.literal(trimmedName + " has officially been founded!"), false);
		}
		for (ServerPlayer onlinePlayer : server.getPlayerList().getPlayers()){
			UUID ID = onlinePlayer.getUUID();
			if (ID.equals(playerID) || resolvedMemberUUIDs.contains(ID)){
				SyncDisplayNameForTarget(onlinePlayer);
				SyncDisplayNameForViewer(onlinePlayer);
			}
		}
		return true;
	}
	//Method that disbands a nation.
	public boolean disbandNation(ServerPlayer player){
		syncStorage();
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
			if (nationData == null || server == null){
				player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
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
				if (ID.equals(playerID) || nationMembers.contains(ID)){
					SyncDisplayNameForTarget(onlinePlayer);
					SyncDisplayNameForViewer(onlinePlayer);
				}
			}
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
		syncStorage();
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
		syncStorage();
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
		syncStorage();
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
			MinecraftServer server = player.getServer();
			SyncDisplayNameForTarget(server.getPlayerList().getPlayerByName(playerName));
			SyncDisplayNameForViewer(server.getPlayerList().getPlayerByName(playerName));
			return true;
		}
		return false;
	}
	//Method that removes a player.
	public boolean removePlayer(ServerPlayer player, String playerName){
		syncStorage();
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
					SyncDisplayNameForViewer(player);
					SyncDisplayNameForTarget(player);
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
			MinecraftServer server = player.getServer();
			SyncDisplayNameForViewer(server.getPlayerList().getPlayerByName(playerName));
			SyncDisplayNameForTarget(server.getPlayerList().getPlayerByName(playerName));
			return true;
		}
		return false;
	}
	public boolean sendNationChat(ServerPlayer player, String message){
		syncStorage();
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
		syncStorage();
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
		syncStorage();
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
		syncStorage();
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
		syncStorage();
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
		syncStorage();
		MinecraftServer server = player.getServer();
		if (server == null){
			return;
		}
		String chunkKey = player.serverLevel().dimension().location() + ":" + player.chunkPosition().x + ":" + player.chunkPosition().z;
		String previousChunk = lastPlayerChunk.get(player.getUUID());
		if (!Objects.equals(previousChunk, chunkKey)){
			lastPlayerChunk.put(player.getUUID(), chunkKey);
			String status = chunkStatus(player);

			if (status != null && !status.isBlank()){
				ChatFormatting color = ChatFormatting.WHITE;
				if (!"Disputed".equals(status)){
					UUID ownerNationID = storage.findNationID(status);
					color = getRelationColor(player, ownerNationID);
				}
				Component message = Component.literal(status).withStyle(color);
				player.displayClientMessage(message, true);
			}
		}
	} //
	public boolean listMembers(ServerPlayer player, String nationName){
		syncStorage();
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
		syncStorage();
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
	public boolean declareWar(ServerPlayer player, String nationName){ //Method that declares war between two nations if eligible.
		syncStorage();
		if (nationName == null || nationName.isBlank()){
			player.sendSystemMessage(Component.literal("You have to specify which nation you wish to declare war on!"));
			return false;
		}
		nationName = nationName.trim();
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be a member of a nation to declare war!"));
			return false;
		}
		UUID nationID2 = storage.findNationID(nationName);
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("You must enter the name of a valid nation!"));
			return false;
		}
		if (nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You cannot declare war on your own nation!"));
			return false;
		}
		if (storage.isAlly(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You cannot declare war on your allies!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to declare war!"));
			return false;
		}
		if (storage.isEnemy(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You are already at war!"));
			return false;
		}
		if (player.getServer()==null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		String nationName1 = storage.findNationName(nationID);
		storage.setEnemies(nationID, nationID2);
		MinecraftServer server = player.getServer();
		SyncDiplomacyChange(server, nationID, nationID2);
		player.getServer().getPlayerList().broadcastSystemMessage(Component.literal(nationName1+" has declared war on "+nationName+"!"), false);
		return true;
	}
	public boolean ally(ServerPlayer player, String nationName){
		syncStorage();
		if (nationName == null || nationName.isBlank()){
			player.sendSystemMessage(Component.literal("You have to specify which nation you wish to declare war on!"));
			return false;
		}
		nationName = nationName.trim();
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be a member of a nation to declare war!"));
			return false;
		}
		UUID nationID2 = storage.findNationID(nationName);
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("You must enter the name of a valid nation!"));
			return false;
		}
		if (nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You cannot ally your own nation!"));
			return false;
		}
		if (storage.isAlly(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You are already allies~"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to declare war!"));
			return false;
		}
		if (storage.isEnemy(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You cannot ally someone you are at war with!"));
			return false;
		}
		if (player.getServer()==null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		String nationName1 = storage.findNationName(nationID);
		storage.setPendingAllies(nationID, nationID2);
		player.getServer().getPlayerList().broadcastSystemMessage(Component.literal(nationName1+" has officially allied with "+nationName+"!"), false);
		return true;
	}
	public boolean surrender(ServerPlayer player, String nationName){
		syncStorage();
		if (nationName == null || nationName.isBlank()){
			player.sendSystemMessage(Component.literal("You have to specify which nation you wish to declare war on!"));
			return false;
		}
		nationName = nationName.trim();
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be a member of a nation to declare war!"));
			return false;
		}
		UUID nationID2 = storage.findNationID(nationName);
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("You must enter the name of a valid nation!"));
			return false;
		}
		if (nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You cannot surrender to your own nation!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to surrender!"));
			return false;
		}
		if (!storage.isEnemy(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You cannot surrender to a nation you are not at war with!"));
			return false;
		}
		if (player.getServer()==null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		MinecraftServer server = player.getServer();
		String nationName1 = storage.findNationName(nationID);
		storage.setPendingSurrender(nationID, nationID2);
		for (ServerPlayer target : server.getPlayerList().getPlayers()){
			UUID targetNation = storage.findPlayerNation(target.getUUID());
			if (targetNation == null){
				continue;
			}
			if (Objects.equals(nationID, targetNation)){
				target.sendSystemMessage(Component.literal(nationName1+" wants to surrender to your nation!"));
			}
		}
		return true;
	}
	public boolean acceptSurrender(ServerPlayer player, String nationName, boolean accept){
		syncStorage();
		if (nationName == null || nationName.isBlank()){
			player.sendSystemMessage(Component.literal("You have to specify which nation you wish to declare war on!"));
			return false;
		}
		nationName = nationName.trim();
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be a member of a nation to declare war!"));
			return false;
		}
		String nationName2 = storage.findNationName(nationID);
		UUID nationID2 = storage.findNationID(nationName);
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("You must enter the name of a valid nation!"));
			return false;
		}
		if (nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You cannot accept your own nation's surrender!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to accept the surrender!"));
			return false;
		}
		if (!storage.isEnemy(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You cannot accept a surrender from a nation you are not at war with!"));
			return false;
		}
		if (!storage.isPendingSurrender(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("That nation does not have a pending surrender to you."));
			return false;
		}
		if (accept){
			if (player.getServer() != null) {
				storage.removeEnemies(nationID, nationID2);
				player.getServer().getPlayerList().broadcastSystemMessage(Component.literal( nationName+" has surrendered to "+nationName2), false);
				MinecraftServer server = player.getServer();
				SyncDiplomacyChange(server, nationID, nationID2);
				return true;
			}
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		data.pendingSurrender.remove(nationID2);
		player.sendSystemMessage(Component.literal("You have rejected the surrender request from "+nationName));
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		MinecraftServer server = player.getServer();
		for (ServerPlayer target : server.getPlayerList().getPlayers()){
			UUID targetNation = storage.findPlayerNation(target.getUUID());
			if (targetNation == null){
				continue;
			}
			if (Objects.equals(nationID2, targetNation)){
				target.sendSystemMessage(Component.literal(nationName2+" have rejected your surrender!"));
			}
		}
		return true;
	}
	public boolean acceptAlly(ServerPlayer player, String nationName, boolean accept){
		syncStorage();
		if (nationName == null || nationName.isBlank()){
			player.sendSystemMessage(Component.literal("You have to specify which nation you wish to declare war on!"));
			return false;
		}
		nationName = nationName.trim();
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		String nationName2 = storage.findNationName(nationID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be a member of a nation to declare war!"));
			return false;
		}
		UUID nationID2 = storage.findNationID(nationName);
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("You must enter the name of a valid nation!"));
			return false;
		}
		if (nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You cannot accept your own nation's ally request!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to accept the alliance request!"));
			return false;
		}
		if (storage.isAlly(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You cannot accept an alliance from a nation you are already allies with!"));
			return false;
		}
		if (!storage.isPendingAlly(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("That nation does not have an active alliance request with you."));
			return false;
		}
		if (accept){
			if (player.getServer() != null) {
				storage.setAllies(nationID, nationID2);
				player.getServer().getPlayerList().broadcastSystemMessage(Component.literal( nationName+" has allied to "+nationName2), false);
				MinecraftServer server = player.getServer();
				SyncDiplomacyChange(server, nationID, nationID2);
				return true;
			}
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		data.pendingSurrender.remove(nationID2);
		player.sendSystemMessage(Component.literal("You have rejected the alliance request from "+nationName));
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		MinecraftServer server = player.getServer();
		for (ServerPlayer target : server.getPlayerList().getPlayers()){
			UUID targetNation = storage.findPlayerNation(target.getUUID());
			if (targetNation == null){
				continue;
			}
			if (Objects.equals(nationID2, targetNation)){
				target.sendSystemMessage(Component.literal(nationName2+" have rejected your alliance request!!"));
			}
		}
		return true;
	}
	public boolean unAlly(ServerPlayer player, String nationName){
		syncStorage();
		if (nationName == null || nationName.isBlank()){
			player.sendSystemMessage(Component.literal("You have to specify which nation you wish to declare war on!"));
			return false;
		}
		nationName = nationName.trim();
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be a member of a nation to declare war!"));
			return false;
		}
		UUID nationID2 = storage.findNationID(nationName);
		if (nationID2 == null){
			player.sendSystemMessage(Component.literal("You must enter the name of a valid nation!"));
			return false;
		}
		if (nationID.equals(nationID2)){
			player.sendSystemMessage(Component.literal("You cannot break an alliance with your own nation!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to break an alliance!"));
			return false;
		}
		if (!storage.isAlly(nationID, nationID2)){
			player.sendSystemMessage(Component.literal("You cannot break an alliance from a nation you are not allies with!"));
			return false;
		}
		storage.removeAllies(nationID, nationID2);
		MinecraftServer server = player.getServer();
		String nationName2 = storage.findNationName(nationID2);
		if (server != null) {
			server.getPlayerList().broadcastSystemMessage(Component.literal(nationName + " has broken their alliance with " + nationName2), false);
		}
		SyncDiplomacyChange(server, nationID, nationID2);
		return true;
	}
	public ChatFormatting getRelationColor(ServerPlayer viewer, UUID nationID){
		syncStorage();
		if (viewer == null || nationID == null){
			return ChatFormatting.WHITE;
		}
		UUID viewerNationID = storage.findPlayerNation(viewer.getUUID());
		if (viewerNationID == null){
			return ChatFormatting.WHITE;
		}
		if (viewerNationID.equals(nationID)){
			return ChatFormatting.GREEN;
		}
		if (storage.isEnemy(viewerNationID, nationID)){
			return ChatFormatting.RED;
		}
		if (storage.isAlly(viewerNationID, nationID)){
			return ChatFormatting.BLUE;
		}
		return ChatFormatting.WHITE;
	}
	public boolean crownTransfer(ServerPlayer player, String playerName){
		syncStorage();
		if (playerName == null || playerName.isBlank()){
			player.sendSystemMessage(Component.literal("You need to give the player name to hand the crown to!"));
			return false;
		}
		UUID playerID = player.getUUID();
		if (player.getServer() == null){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		MinecraftServer server = player.getServer();
		if (server.getProfileCache() == null){
			player.sendSystemMessage(Component.literal("Error, please try again, or contact an admin."));
			return false;
		}
		UUID playerID2 = server.getProfileCache().get(playerName).map(GameProfile::getId).orElse(null);
		if (playerID2 == null){
			player.sendSystemMessage(Component.literal("Player "+playerName+" could not be found.  Perhaps they are offline?"));
			return false;
		}
		UUID nationID2 = storage.findPlayerNation(playerID2);
		ServerPlayer player1 = server.getPlayerList().getPlayer(playerID2);
		if (player1 == null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		if (player1.getInventory().getFreeSlot() == -1){
			player.sendSystemMessage(Component.literal("The other player does not have an open inventory slot!"));
			return false;
		}
		ItemStack mainHandItem = player.getMainHandItem();
		if (mainHandItem.isEmpty() || !mainHandItem.is(ModItems.NATION_CROWN.get())){
			player.sendSystemMessage(Component.literal("You must have the crown to be transferred in your main hand!"));
			return false;
		}
		ItemStack crown = mainHandItem.copy();
		storage.transferCrown(playerID, playerID2, crown, server);
		SyncDisplayNameForTarget(player);
		SyncDisplayNameForViewer(player);
		ServerPlayer player2 = server.getPlayerList().getPlayer(playerID2);
		SyncDisplayNameForTarget(player2);
		SyncDisplayNameForViewer(player2);
		return true;
	}
	public Component buildDisplayName(ServerPlayer viewer, ServerPlayer target){
		syncStorage();
		if (target == null){
			return Component.empty();
		}
		MutableComponent line = Component.empty();
		UUID targetID = target.getUUID();
		UUID targetNationID = storage.findPlayerNation(targetID);
		NationDataStorage.NationData targetNation = (targetNationID != null)
			? storage.getNation(targetNationID)
			: null;
		if (targetNation != null && targetNation.prefix != null && !targetNation.prefix.isBlank()){
			ChatFormatting prefixColor = getRelationColor(viewer, targetNationID);
			line.append(Component.literal("[" + targetNation.prefix + "] ").withStyle(prefixColor));
		}
		line.append(Component.literal(target.getGameProfile().getName()).withStyle(ChatFormatting.WHITE));
		if (targetNation != null && targetID.equals(targetNation.crownWielder)){
			line.append(Component.literal(" ♛").withStyle(ChatFormatting.GOLD));
		}
		if (isAdmin(target)){
			line.append(Component.literal(" 🛡")).withStyle(ChatFormatting.RED);
		}
		return line;
	}
	public boolean isAdmin(ServerPlayer player){
		syncStorage();
		if (player == null){
			return false;
		}
		return player.hasPermissions(3);
	}
	public void sendDisplayNamePayload(ServerPlayer viewer, ServerPlayer target){
		syncStorage();
		if (viewer == null || target == null){
			return;
		}
		Component displayName = buildDisplayName(viewer, target);
		PacketDistributor.sendToPlayer(viewer, new SyncDisplayNamePayload(target.getUUID(), displayName));
	}
	public void SyncDisplayNameForTarget(ServerPlayer target){
		syncStorage();
		if (target == null || target.getServer() == null){
			return;
		}
		for (ServerPlayer viewer : target.getServer().getPlayerList().getPlayers()){
			sendDisplayNamePayload(viewer, target);
		}
	}
	public void SyncDisplayNameForViewer(ServerPlayer viewer){
		syncStorage();
		if (viewer == null || viewer.getServer() == null){
			return;
		}
		for (ServerPlayer player : viewer.getServer().getPlayerList().getPlayers()){
			sendDisplayNamePayload(player, viewer);
		}
	}
	public void SyncDiplomacyChange(MinecraftServer server, UUID nationID1, UUID nationID2){
		syncStorage();
		if (server == null){
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()){
			UUID playerNation = storage.findPlayerNation(player.getUUID());
			if (nationID1.equals(playerNation) || nationID2.equals(playerNation)){
				SyncDisplayNameForViewer(player);
				SyncDisplayNameForTarget(player);
			}
		}
	}
	public void updateCrownName(ItemStack stack, UUID nationID, String nationName){
		syncStorage();
		if (stack != null && !stack.isEmpty()){
			UUID stackNationID = stack.get(ModDataComponents.NATION_ID.get());
			if (nationID.equals(stackNationID)){
				stack.set(DataComponents.CUSTOM_NAME, Component.literal("Crown of "+nationName));
			}
		}
	}
	public boolean renameNation(ServerPlayer player, String newName){
		syncStorage();
		if (player == null){
			return false;
		}
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		MinecraftServer server = player.getServer();
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be in a nation to change its name!"));
			return false;
		}
		if (server == null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to change the nation name!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		String trimmedName = newName.trim();
		if (trimmedName.isEmpty()){
			player.sendSystemMessage(Component.literal("You must give a nation name to change it to!"));
			return false;
		}
		if (trimmedName.length() > 32){
			player.sendSystemMessage(Component.literal("That nation name is too long, limit is 32 characters."));
			return false;
		}
		if (storage.hasNationName(trimmedName)){
			player.sendSystemMessage(Component.literal("That nation name is already in use."));
			return false;
		}
		data.name = trimmedName;
		storage.save();
		ServerPlayer wielder = server.getPlayerList().getPlayer(data.crownWielder);
		if (wielder != null){
			for (int i = 0; i < wielder.getInventory().getContainerSize(); i++){
				updateCrownName(wielder.getInventory().getItem(i), nationID, trimmedName);
			}
		}
		return true;
	}
	public boolean renamePrefix(ServerPlayer player, String newPrefix){
		syncStorage();
		if (player == null){
			return false;
		}
		UUID playerID = player.getUUID();
		UUID nationID = storage.findPlayerNation(playerID);
		MinecraftServer server = player.getServer();
		if (nationID == null){
			player.sendSystemMessage(Component.literal("You must be in a nation to change its prefix!"));
			return false;
		}
		if (!storage.isLeader(playerID, nationID)){
			player.sendSystemMessage(Component.literal("You must be a leader to change the nation prefix!"));
			return false;
		}
		NationDataStorage.NationData data = storage.getNation(nationID);
		String trimmedPrefix = newPrefix.trim();
		if (trimmedPrefix.isEmpty()){
			player.sendSystemMessage(Component.literal("You must give a nation prefix to change it to!"));
			return false;
		}
		if (trimmedPrefix.length() > 8){
			player.sendSystemMessage(Component.literal("That nation prefix is too long, limit is 32 characters."));
			return false;
		}
		if (storage.hasNationName(trimmedPrefix)){
			player.sendSystemMessage(Component.literal("That nation prefix is already in use."));
			return false;
		}
		if (server == null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		data.prefix = trimmedPrefix;
		storage.save();
		Set<UUID> members = data.members;
		for (ServerPlayer onlinePlayer : server.getPlayerList().getPlayers()){
			UUID playerIDs = onlinePlayer.getUUID();
			if (members != null && members.contains(playerID)){
				SyncDisplayNameForViewer(onlinePlayer);
				SyncDisplayNameForTarget(onlinePlayer);
			}else{
				SyncDisplayNameForViewer(onlinePlayer);
			}
		}
		return true;
	}
	public ItemStack createCrown(UUID nationID, String nationName){
		syncStorage();
		ItemStack crownStack = new ItemStack(ModItems.NATION_CROWN.get());
		MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
		if (server == null){
			return crownStack;
		}
		var protectionHolder = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
		crownStack.enchant(protectionHolder, 10);
		crownStack.set(ModDataComponents.NATION_ID.get(), nationID);
		crownStack.set(DataComponents.CUSTOM_NAME, Component.literal("Crown of "+nationName));
		return crownStack;
	}
	public boolean claimCrown(ServerPlayer player){
		syncStorage();
		if (player == null){
			return false;
		}
		UUID playerID = player.getUUID();
		MinecraftServer server = player.getServer();
		if (server == null){
			player.sendSystemMessage(Component.literal("Error, please try again or contact an admin."));
			return false;
		}
		List<NationDataStorage.NationData> pendingCrowns = storage.getPendingCrownRecipients(player.getUUID());
		if (pendingCrowns == null || pendingCrowns.isEmpty()){
			player.sendSystemMessage(Component.literal("You have no crowns available to claim!"));
			return false;
		}
		int claimed = 0;
		for (NationDataStorage.NationData pendingNation : pendingCrowns){
			if (player.getInventory().getFreeSlot() == -1){
				player.sendSystemMessage(Component.literal("You need free space in your inventory to claim the crown!"));
				if (claimed > 0){
					player.sendSystemMessage(Component.literal("Claimed " + claimed + "crown(s)"));
					return true;
				}
				return false;
			}
			UUID pendingNationID = storage.findNationID(pendingNation.name);
			NationDataStorage.NationData crownNation = storage.getNation(pendingNationID);
			if (crownNation == null){
				storage.clearPendingCrown(pendingNationID);
				continue;
			}
			UUID crownNationID = storage.findNationID(crownNation.name);
			ItemStack crown = createCrown(crownNationID, crownNation.name);
			player.getInventory().add(crown);
			storage.changeWielder(playerID, crownNationID);
			storage.clearPendingCrown(crownNationID);
			claimed++;
		}
		if (claimed > 0){
			player.sendSystemMessage(Component.literal("Claimed " + claimed + "crown(s)"));
			return true;
		}
		return false;
	}
}
