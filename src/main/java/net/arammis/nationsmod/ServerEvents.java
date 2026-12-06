package net.arammis.nationsmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.sun.jdi.connect.Connector;
import net.arammis.nationsmod.item.ModItems;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;

//A new class used to hold all the server events for the code
public class ServerEvents {
	private static NationManager nationManager;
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
						.then(Commands.literal("addmember").then(Commands.argument("player", StringArgumentType.word())
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(context, "player");
									return (nationManager != null && nationManager.addPlayer(player, targetName)) ? 1 : 0;
						})))
						.then(Commands.literal("removeMember").then(Commands.argument("player", StringArgumentType.word())
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(context, "player");
									return (nationManager != null && nationManager.removePlayer(player, targetName)) ? 1 : 0;
								})))
						.then(Commands.literal("addLeader").then(Commands.argument("player", StringArgumentType.word())
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String targetName = StringArgumentType.getString(context, "player");
									return (nationManager != null && nationManager.addLeader(player, targetName)) ? 1 : 0;
								})))
						.then(Commands.literal("removeLeader").then(Commands.argument("player", StringArgumentType.word())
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
						.then(Commands.literal("members").then(Commands.argument("\"Nation Name\"", StringArgumentType.string())
								.executes(context -> {
									ServerPlayer player = context.getSource().getPlayerOrException();
									String nationName = StringArgumentType.getString(context, "\"Nation Name\"");
									return (nationManager != null && nationManager.listMembers(player, nationName)) ? 1 : 0;
								})))
						.then(Commands.literal("leaders").then(Commands.argument("\"Nation Name\"", StringArgumentType.string())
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

	}
}











