package net.arammis.nationsmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import java.util.UUID;
public record NationBound(UUID nationId) {
	public static final Codec<UUID> UUID_CODEC = Codec.STRING.xmap(
			UUID::fromString,
			UUID::toString
	);
	public static final Codec<NationBound> CODEC = RecordCodecBuilder.create(instance ->
			instance.group(
					UUID_CODEC.fieldOf("nation_id").forGetter(NationBound::nationId))
					.apply(instance, NationBound::new)
			);
	public static final StreamCodec<RegistryFriendlyByteBuf, NationBound> STREAM_CODEC =
			StreamCodec.composite(
					ByteBufCodecs.STRING_UTF8.map(UUID::fromString, UUID::toString),
					NationBound::nationId,
					NationBound::new
			);
}
