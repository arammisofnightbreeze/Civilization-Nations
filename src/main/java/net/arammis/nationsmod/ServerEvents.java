package net.arammis.nationsmod;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

//A new class used to hold all the server events for the code
public class ServerEvents {

	private static NationLeaderStorage leaderStorage;
	public static NationLeaderStorage getLeaderStorage(){
		return leaderStorage;
	}
	//tells neoforge to get an event from Minecraft
	@SubscribeEvent
	//Tells Minecraft that when the server starts to use the nation leader storage file
	public static void onServerStarting(ServerStartingEvent event){
		MinecraftServer server = event.getServer();
		leaderStorage = new NationLeaderStorage(server);
		leaderStorage.load();
	}



}
