package net.arammis.nationsmod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = "nationsmod", value = Dist.CLIENT)
public class ClientDisplayNameCache {
	public static ConcurrentHashMap<UUID, Component> DISPLAY_NAMES = new ConcurrentHashMap<>();
	public static void handlePayload(SyncDisplayNamePayload payload, IPayloadContext context){
		context.enqueueWork(() -> DISPLAY_NAMES.put(payload.targetUUID(), payload.displayName()));
		Minecraft mc = Minecraft.getInstance();
		ClientPacketListener connection = mc.getConnection();
		if (connection != null){
			PlayerInfo info = connection.getPlayerInfo(payload.targetUUID());
			if (info != null) {
				info.setTabListDisplayName(payload.displayName());
			}
		}
	}
	public static Component get(UUID playerID){
		return DISPLAY_NAMES.get(playerID);
	}
	@SubscribeEvent
	public static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event){
		DISPLAY_NAMES.clear();
	}
}
