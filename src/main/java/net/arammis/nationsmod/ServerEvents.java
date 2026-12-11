package net.arammis.nationsmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.sun.jdi.connect.Connector;
import net.arammis.nationsmod.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.*;

//A new class used to hold all the server events for the code
public class ServerEvents {
	private static NationManager nationManager;
	private static AdminNationManager adminNationManager;
	private static AdminNationManager getAdminNationManager(){
		return adminNationManager;
	}
	private static NationDataStorage nationStorage;
	public static NationDataStorage getNationStorage(){
		return nationStorage;
	}
	public static NationManager getNationManager(){
		return nationManager;
	}

	//tells neoforge to get an event from Minecraft
	@SubscribeEvent
	//Tells Minecraft that when the server starts to use the nation data storage file
	public static void onServerStarting(ServerStartingEvent event){
		MinecraftServer server = event.getServer();
		nationStorage = new NationDataStorage(server);
		nationStorage.load();
		nationManager = new NationManager();
	}
	@SubscribeEvent
	public static void onServerStopping(ServerStoppingEvent event){
		if (nationStorage != null) {
			nationStorage.save();
		}
	}

	@SubscribeEvent
	public static void onPlayerTick(PlayerTickEvent.Post event){
		//calls chunkStatusUpdate method every player tick.
		if (event.getEntity() instanceof ServerPlayer serverPlayer){
			if (nationManager != null) {
				nationManager.chunkStatusUpdate(serverPlayer);
			}
			//Prevents the player from putting the crown item into storage.
			AbstractContainerMenu menu = serverPlayer.containerMenu;
			if (menu != serverPlayer.inventoryMenu){
				for (Slot slot : menu.slots){
					if (slot.container == serverPlayer.getInventory()){
						continue;
					}
					ItemStack stackInSlot = slot.getItem();
					if (stackInSlot.getItem() == ModItems.NATION_CROWN.get() && stackInSlot.has(ModDataComponents.NATION_ID.get())){
						slot.set(ItemStack.EMPTY);
						serverPlayer.getInventory().add(stackInSlot);
						serverPlayer.sendSystemMessage(Component.literal("The Crown cannot be stored!"));
					}
				}
			}
			if (serverPlayer.tickCount > 0 && serverPlayer.tickCount % 6000 == 0){
				notifyIfPendingCrowns(serverPlayer);
			}
		}

	}
	@SubscribeEvent
	public static void livingDropsEvent(LivingDropsEvent event){
		if (!(event.getEntity() instanceof ServerPlayer deadPlayer)){
			return;
		}
		UUID boundNationID = null;
		ItemStack stack = null;
		//Runs code for each item drop, if it's not a crown nothing happens.
		for (Iterator<ItemEntity> iterator = event.getDrops().iterator(); iterator.hasNext();) {
			ItemEntity drop = iterator.next();
			stack = drop.getItem();
			boundNationID = stack.get(ModDataComponents.NATION_ID.get());
			if (stack.getItem() != ModItems.NATION_CROWN.get() || boundNationID == null) {
				continue;
			}
			iterator.remove();
			NationDataStorage storage = ServerEvents.getNationStorage();
			//if the player who died was killed by a player
			if (event.getSource().getEntity() instanceof ServerPlayer killer){
				//If the killer's inventory was full
				if (!killer.getInventory().add(stack.copy())){
					storage.queuePendingCrown(boundNationID, killer.getUUID());
				}
				//If the killer's inventory had room for the crown
				else{
					storage.changeWielder(killer.getUUID(), boundNationID);
				}
			}
			//if the player who died was not killed by a player
			else{
				storage.queuePendingCrown(boundNationID, deadPlayer.getUUID());
				storage.save();
			}
		}
	}
	@SubscribeEvent
	public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event){
		if (!(event.getEntity() instanceof ServerPlayer player)){
			return;
		}
		NationDataStorage storage = ServerEvents.getNationStorage();
		if (storage != null){
			notifyIfPendingCrowns(player);
		}
		if (nationManager != null) {
			nationManager.SyncDisplayNameForViewer(player);
			nationManager.SyncDisplayNameForTarget(player);
		}
	}
	@SubscribeEvent
	public static void itemTossEvent(ItemTossEvent event){
		ItemEntity itemEntity = event.getEntity();
		ItemStack itemStack = itemEntity.getItem();
		if (itemStack.getItem() == ModItems.NATION_CROWN.get() && itemStack.has(ModDataComponents.NATION_ID.get())){
			event.setCanceled(true);
			Player player = event.getPlayer();
			event.getPlayer().getInventory().add(itemStack);
			event.getPlayer().sendSystemMessage(Component.literal("The Crown cannot be dropped!"));
		}
	}
	@SubscribeEvent
	public static void onServerChat(ServerChatEvent event){
		ServerPlayer sender = event.getPlayer();
		NationManager manager = ServerEvents.getNationManager();
		Component message = event.getMessage().copy();
		if (manager == null){
			return;
		}
		event.setCanceled(true);
		MinecraftServer server = sender.getServer();
		if (server == null){
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()){
			Component displayName = manager.buildDisplayName(player, sender);
			Component trueMessage = Component.empty()
					.append(displayName)
					.append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
					.append(message.copy().withStyle(ChatFormatting.WHITE));
			player.sendSystemMessage(trueMessage);
		}
	}
	@SubscribeEvent
	public static void onTabListNameFormat(PlayerEvent.TabListNameFormat event){
		if (!(event.getEntity() instanceof ServerPlayer target)){
			return;
		}
		NationManager manager = ServerEvents.getNationManager();
		if (manager == null){
			return;
		}
		event.setDisplayName(manager.buildDisplayName(null, target));
	}
	@SubscribeEvent
	public static void onNameFormat(PlayerEvent.NameFormat event){
		if (!(event.getEntity() instanceof ServerPlayer target)){
			return;
		}
		NationManager manager = ServerEvents.getNationManager();
		if (manager == null){
			return;
		}
		event.setDisplayname(manager.buildDisplayName(null, target));
	}
	@SubscribeEvent
	public static void notifyIfPendingCrowns(ServerPlayer player) {
		if (player == null) {
			return;
		}
		List<NationDataStorage.NationData> pending = nationStorage.getPendingCrownRecipients(player.getUUID());
		if (pending == null || pending.isEmpty()){
			return;
		}
		player.sendSystemMessage(Component.literal("You have "+pending.size()+" crowns waiting to be claimed!"));
	}
	private static final SuggestionProvider<CommandSourceStack> NATION_SUGGESTIONS = (context, builder) -> {
		NationDataStorage storage = ServerEvents.getNationStorage();
		if (storage != null){
			List<String> formattedNames = new ArrayList<>();
			for (NationDataStorage.NationData data : storage.getAllNations()){
				if (data != null && data.name != null){
					String name = data.name.trim();
					formattedNames.add(name.contains(" ") ? "\"" + name + "\"" : name);
				}
			}
			return SharedSuggestionProvider.suggest(formattedNames, builder);
		}
		return builder.buildFuture();
	};
	private static final SuggestionProvider<CommandSourceStack> PLAYER_SUGGESTIONS = (context, builder) -> {
	Set<String> names = new LinkedHashSet<>(context.getSource().getOnlinePlayerNames());
	return SharedSuggestionProvider.suggest(names, builder);
	};
	@SubscribeEvent
	//TODO Add the command /nation rename with options to either rename the nation name, the nation prefix, or both.
	public static void onRegisterCommands(RegisterCommandsEvent event){
		CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
		dispatcher.register(
				Commands.literal("nation")
					.then(Commands.literal("claim")
						.executes(context -> {
							ServerPlayer player = context.getSource().getPlayerOrException();
							return (nationManager != null && nationManager.claimChunk(player)) ? 1 : 0;
						}))
					.then(Commands.literal("unclaim")
							.executes(context -> {
								ServerPlayer player = context.getSource().getPlayerOrException();
								return (nationManager !=null && nationManager.unclaimChunk(player)) ? 1 : 0;
							}))
					.then(Commands.literal("disband")
							.executes(context -> {
								ServerPlayer player = context.getSource().getPlayerOrException();
								return (nationManager != null && nationManager.disbandNation(player)) ? 1 : 0;
							}))
						.then(Commands.literal("addmember").then(Commands.argument("player", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(context, "player");
									return (nationManager != null && nationManager.addPlayer(player, targetName)) ? 1 : 0;
						})))
						.then(Commands.literal("removeMember").then(Commands.argument("player", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(context, "player");
									return (nationManager != null && nationManager.removePlayer(player, targetName)) ? 1 : 0;
								})))
						.then(Commands.literal("addLeader").then(Commands.argument("player", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(context, "player");
									return (nationManager != null && nationManager.addLeader(player, targetName)) ? 1 : 0;
								})))
						.then(Commands.literal("removeLeader").then(Commands.argument("player", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(context, "player");
									return (nationManager != null && nationManager.removeLeader(player, targetName)) ? 1 : 0;
								})))
						.then(Commands.literal("create")
								.then(Commands.argument("\"Nation Name\"", StringArgumentType.string())
										.then(Commands.argument("Nation Prefix", StringArgumentType.word())
												.then(Commands.argument("p1", StringArgumentType.word())
														.then(Commands.argument("p2", StringArgumentType.word())
																.then(Commands.argument("p3", StringArgumentType.word())
																		.then(Commands.argument("p4", StringArgumentType.word())
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(context, "\"Nation Name\"");
									String nationPrefix = StringArgumentType.getString(context,"Nation Prefix");
									String m1 = StringArgumentType.getString(context, "p1");
									String m2 = StringArgumentType.getString(context, "p2");
									String m3 = StringArgumentType.getString(context, "p3");
									String m4 = StringArgumentType.getString(context, "p4");
									return (nationManager != null && nationManager.createNation(player, nationName, nationPrefix, List.of(m1, m2, m3, m4))) ? 1 : 0;
								}))))))))
						.then(Commands.literal("members")
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									return (nationManager != null && nationManager.listMembers(player, null)) ? 1 : 0;
								}))
						.then(Commands.literal("leaders")
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									return (nationManager != null && nationManager.listLeaders(player, null)) ? 1 : 0;
								}))
						.then(Commands.literal("members").then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(context, "\"Nation Name\"");
									return (nationManager != null && nationManager.listMembers(player, nationName)) ? 1 : 0;
								})))
						.then(Commands.literal("leaders").then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(context, "\"Nation Name\"");
									return (nationManager != null && nationManager.listLeaders(player, nationName)) ? 1 : 0;
								}))));
		dispatcher.register(Commands.literal("checkclaim").executes(context -> {
			ServerPlayer player = context.getSource().getPlayerOrException();
			return (nationManager != null && nationManager.whoClaimedChunk(player)) ? 1 : 0;
		}));
		dispatcher.register(Commands.literal("nc").then(Commands.argument("message", StringArgumentType.greedyString())).executes(context -> {
			ServerPlayer player = context.getSource().getPlayerOrException();
			String message = StringArgumentType.getString(context, "message");
			return (nationManager != null && nationManager.sendNationChat(player, message)) ? 1 : 0;
		}));
		dispatcher.register(Commands.literal("nationadmin").requires(source -> source.hasPermission(3))
				.then(Commands.literal("crownLocator")
						.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
									return adminNationManager != null && adminNationManager.crownLocator(admin, nationName) ? 1 : 0;
								})))
				.then(Commands.literal("crownTransfer")
						.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
								.then(Commands.argument("Player Name", StringArgumentType.string()).suggests(PLAYER_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
									String targetName = StringArgumentType.getString(ctx, "Player Name");
									return adminNationManager != null && adminNationManager.crownTransfer(admin, nationName, targetName) ? 1 : 0;
								}))))
				.then(Commands.literal("storageSave")
						.executes(ctx -> adminNationManager != null && adminNationManager.storageSave() ? 1 : 0))
				.then(Commands.literal("setLeader")
						.then(Commands.argument("Player Name", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(ctx, "Player Name");
									return adminNationManager != null && adminNationManager.setLeader(admin, targetName) ? 1 : 0;
								})))
				.then(Commands.literal("setMember")
						.then(Commands.argument("Player Name", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
									String targetName = StringArgumentType.getString(ctx, "Player Name");
									return adminNationManager != null && adminNationManager.setMember(admin, nationName, targetName) ? 1 : 0;
								}))))
				.then(Commands.literal("removeMember")
						.then(Commands.argument("Player Name", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(ctx, "Player Name");
									return adminNationManager != null && adminNationManager.removeMember(admin, targetName) ? 1 : 0;
								})))
				.then(Commands.literal("removeLeader")
						.then(Commands.argument("Player Name", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(ctx, "Player Name");
									return adminNationManager != null && adminNationManager.removeLeader(admin, targetName) ? 1 : 0;
								})))
				.then(Commands.literal("disband")
						.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
									return adminNationManager != null && adminNationManager.disbandNation(admin, nationName) ? 1 : 0;
								})))
				.then(Commands.literal("nationInfo")
						.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
								.executes(ctx -> {
									ServerPlayer admin = ctx.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
									return adminNationManager != null && adminNationManager.nationInfo(admin, nationName) ? 1 : 0;
								})))
		);
		dispatcher.register(Commands.literal("nation")
				.then(Commands.literal("declareWar")
				.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
				.executes(ctx -> {
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
					return nationManager != null && nationManager.declareWar(player, nationName) ? 1 : 0;
				})))
				.then(Commands.literal("ally")
				.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
				.executes(ctx -> {
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
					return nationManager != null && nationManager.ally(player, nationName) ? 1 : 0;
				})))
				.then(Commands.literal("unally")
				.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
				.executes(ctx -> {
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
					return nationManager != null && nationManager.unAlly(player, nationName) ? 1 : 0;
				})))
				.then(Commands.literal("surrender")
				.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
				.executes(ctx -> {
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
					return nationManager != null && nationManager.surrender(player, nationName) ? 1 : 0;
				})))
				.then(Commands.literal("acceptSurrender")
				.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
						.then(Commands.argument("accept", BoolArgumentType.bool())
				.executes(ctx -> {
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
					Boolean accept = BoolArgumentType.getBool(ctx, "accept");
					return nationManager != null && nationManager.acceptSurrender(player, nationName, accept) ? 1 : 0;
				}))))
				.then(Commands.literal("acceptAlly")
						.then(Commands.argument("\"Nation Name\"", StringArgumentType.string()).suggests(NATION_SUGGESTIONS)
						.then(Commands.argument("accept", BoolArgumentType.bool())
				.executes(ctx -> {
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					String nationName = StringArgumentType.getString(ctx, "\"Nation Name\"");
					Boolean accept = BoolArgumentType.getBool(ctx, "accept");
					return nationManager != null && nationManager.acceptAlly(player, nationName, accept) ? 1 : 0;
				}))))
				.then(Commands.literal("transferCrown").then(Commands.argument("Player Name", StringArgumentType.word()).suggests(PLAYER_SUGGESTIONS)
						.executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							String playerName = StringArgumentType.getString(ctx, "Player Name");
							return nationManager != null && nationManager.crownTransfer(player, playerName) ? 1 : 0;
						})))
				.then(Commands.literal("renameName").then(Commands.argument("\"New Name\"", StringArgumentType.string())
						.executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							String nationName = StringArgumentType.getString(ctx, "\"New Name\"");
							return nationManager != null && nationManager.renameNation(player, nationName) ? 1 : 0;
						})))
				.then(Commands.literal("renamePrefix").then(Commands.argument("New Prefix", StringArgumentType.word())
						.executes(ctx -> {
							ServerPlayer player = ctx.getSource().getPlayerOrException();
							String nationName = StringArgumentType.getString(ctx, "New Prefix");
							return nationManager != null && nationManager.renamePrefix(player, nationName) ? 1 : 0;
						})))
		);
		dispatcher.register(Commands.literal("claimCrown")
				.executes(ctx ->{
					ServerPlayer player = ctx.getSource().getPlayerOrException();
					return nationManager != null && nationManager.claimCrown(player) ? 1 : 0;
				}));
	}
}











