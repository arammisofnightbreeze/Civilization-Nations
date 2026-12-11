package net.arammis.nationsmod;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public record SyncDisplayNamePayload(UUID targetUUID, Component displayName) implements CustomPacketPayload {
	public static final Type<SyncDisplayNamePayload> TYPE =
			new Type<>(ResourceLocation.fromNamespaceAndPath("nationsmod", "sync_display_name"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SyncDisplayNamePayload> STREAM_CODEC =
			StreamCodec.composite(
					UUIDUtil.STREAM_CODEC, SyncDisplayNamePayload::targetUUID,
					ComponentSerialization.STREAM_CODEC, SyncDisplayNamePayload::displayName,
					SyncDisplayNamePayload::new
			);
	@Override
	public @NotNull Type<? extends CustomPacketPayload> type(){
		return TYPE;
	}
}
