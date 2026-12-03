package net.arammis.nationsmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import java.util.UUID;
//creates the record nationID that stores UUIDs
public record NationBound(UUID nationID) {
	//Creates a Codec to store the UUIDs
	public static final Codec<UUID> UUID_CODEC = Codec.STRING.xmap(
			UUID::fromString,
			UUID::toString
	);
	//Stores the UUIDs inside the Codec
	public static final Codec<NationBound> CODEC = RecordCodecBuilder.create(instance ->
			instance.group(
					UUID_CODEC.fieldOf("nation_id").forGetter(NationBound::nationID))
					.apply(instance, NationBound::new)
			);
	//Unsure
	public static final StreamCodec<RegistryFriendlyByteBuf, NationBound> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.STRING_UTF8.map(UUID::fromString, UUID::toString),
					NationBound::nationID,
					NationBound::new
			);
}
