package net.arammis.nationsmod;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = "nationsmod")
public class ModNetworking {
	@SubscribeEvent
	public static void registerPayLoads(RegisterPayloadHandlersEvent event){
		PayloadRegistrar registrar = event.registrar("1");
		registrar.playToClient(
				SyncDisplayNamePayload.TYPE,
				SyncDisplayNamePayload.STREAM_CODEC,
				ClientDisplayNameCache::handlePayload
		);
	}
}
