package net.arammis.nationsmod;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

@EventBusSubscriber(modid = "nationsmod", value = Dist.CLIENT)
public class ClientNametagRenderer {
	@SubscribeEvent
	public static void onRenderNameTag(RenderNameTagEvent event){
		if (!(event.getEntity() instanceof Player player)){
			return;
		}
		Component customName = ClientDisplayNameCache.get(player.getUUID());
		if (customName != null){
			event.setContent(customName);
		}
	}
}
