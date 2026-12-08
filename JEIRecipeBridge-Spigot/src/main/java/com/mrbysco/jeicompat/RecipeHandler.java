package com.mrbysco.jeicompat;

import com.mrbysco.jeicompat.compat.fabric.FabricRecipeSyncPayload;
import com.mrbysco.jeicompat.compat.neoforge.NeoforgeRecipeSyncPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class RecipeHandler implements Listener {
	private static final String FABRIC = "fabric:recipe_sync";
	private static final String NEOFORGE = "neoforge:recipe_content";
	private final Plugin plugin;
	private final Map<UUID, Set<String>> sent = new HashMap<>();

	public RecipeHandler(Plugin plugin) {
		this.plugin = plugin;
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent event) {
		Player player = event.getPlayer();
		plugin.getServer().getScheduler().runTask(plugin, () -> {
			for (String channel : player.getListeningPluginChannels()) {
				sync(player, channel);
			}
		});
	}

	@EventHandler
	public void onRegister(PlayerRegisterChannelEvent event) {
		sync(event.getPlayer(), event.getChannel());
	}

	@EventHandler
	public void onQuit(PlayerQuitEvent event) {
		sent.remove(event.getPlayer().getUniqueId());
	}

	@EventHandler
	public void onServerLoad(ServerLoadEvent event) {
		String output = System.getProperty("jeirecipebridge.exportFabric");
		if (output == null) {
			return;
		}
		MinecraftServer server = ((CraftServer) plugin.getServer()).getServer();
		RecipeMap recipeMap = server.getRecipeManager().recipes;
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
		try {
			String allowlist = System.getProperty("jeirecipebridge.exportVanillaRecipes");
			Set<String> vanillaRecipes = allowlist == null ? null : new HashSet<>(Files.readAllLines(Path.of(allowlist)));
			Files.write(Path.of(output), encodeFabric(recipeMap, buffer, vanillaRecipes));
			Files.writeString(Path.of(output + ".recipes"), customRecipeIds(recipeMap));
		} catch (IOException failure) {
			throw new IllegalStateException("Could not export Fabric recipe payload", failure);
		} finally {
			buffer.release();
		}
	}

	private void sync(Player originalPlayer, String channel) {
		if ((!FABRIC.equals(channel) && !NEOFORGE.equals(channel)) || !originalPlayer.isOnline()) {
			return;
		}
		Set<String> channels = sent.computeIfAbsent(originalPlayer.getUniqueId(), id -> new HashSet<>());
		if (!channels.add(channel)) {
			return;
		}
		final ServerPlayer player = ((CraftPlayer) originalPlayer).getHandle();
		final MinecraftServer server = player.level().getServer();
		final RecipeMap recipeMap = server.getRecipeManager().recipes;
		String game = net.minecraft.SharedConstants.getCurrentVersion().id();
		if (plugin.getServer().getPluginManager().isPluginEnabled("ViaVersion")) {
			ProtocolVersion version = Via.getAPI().getPlayerProtocolVersion(originalPlayer.getUniqueId());
			if (version != null && version.isKnown() && !version.getName().equals(game)) {
				if (game.equals("26.2") && version.getName().equals("26.3") && FABRIC.equals(channel)) {
					sendCrossVersionFabric(player, recipeMap);
				}
				return;
			}
		}

		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
		try {
			if (FABRIC.equals(channel)) {
				sendPayload(player, Identifier.parse(FABRIC), encodeFabric(recipeMap, buffer, null));
			} else {
				sendNeoForgePayload(player, server, recipeMap, buffer);
			}
		} catch (RuntimeException failure) {
			channels.remove(channel);
			plugin.getLogger().log(java.util.logging.Level.WARNING, "Could not synchronize " + channel, failure);
		} finally {
			buffer.release();
		}
	}

	private void sendCrossVersionFabric(ServerPlayer player, RecipeMap recipeMap) {
		// ViaVersion translates vanilla packets, while mod channels need the client's recipe codec.
		try (var payload = plugin.getResource("fabric-26.3.bin");
			 var recipeIds = plugin.getResource("fabric-26.3.bin.recipes")) {
			if (payload != null && recipeIds != null && customRecipeIds(recipeMap).equals(
					new String(recipeIds.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8))) {
				sendPayload(player, Identifier.parse(FABRIC), payload.readAllBytes());
			}
		} catch (IOException failure) {
			plugin.getLogger().log(java.util.logging.Level.WARNING, "Could not load the 26.3 recipe payload", failure);
		}
	}

	private static String customRecipeIds(RecipeMap recipes) {
		return recipes.values().stream().map(recipe -> recipe.id().identifier())
				.filter(id -> !id.getNamespace().equals("minecraft"))
				.map(Identifier::toString).sorted().collect(java.util.stream.Collectors.joining("\n"));
	}

	private static void sendNeoForgePayload(ServerPlayer player, MinecraftServer server, RecipeMap recipeMap, RegistryFriendlyByteBuf buffer) {
		List<RecipeType<?>> allRecipeTypes = BuiltInRegistries.RECIPE_TYPE.stream().toList();
		var payload = NeoforgeRecipeSyncPayload.create(allRecipeTypes, recipeMap);
		NeoforgeRecipeSyncPayload.STREAM_CODEC.encode(buffer, payload);

		byte[] bytes = new byte[buffer.writerIndex()];
		buffer.getBytes(0, bytes);

		sendPayload(player, Identifier.fromNamespaceAndPath("neoforge", "recipe_content"), bytes);

		player.connection.send(new ClientboundUpdateTagsPacket(TagNetworkSerialization.serializeTagsToNetwork(server.registries())));
	}

	private static byte[] encodeFabric(RecipeMap recipeMap, RegistryFriendlyByteBuf buffer, Set<String> vanillaRecipes) {
		var list = new ArrayList<FabricRecipeSyncPayload.Entry>();
		var seen = new HashSet<RecipeSerializer<?>>();

		for (RecipeSerializer<?> serializer : BuiltInRegistries.RECIPE_SERIALIZER) {
			if (!seen.add(serializer)) continue; // skip duplicates

			List<RecipeHolder<?>> recipes = new ArrayList<>();
			for (RecipeHolder<?> holder : recipeMap.values()) {
				Identifier id = holder.id().identifier();
				if (holder.value().getSerializer() == serializer && (vanillaRecipes == null
						|| !id.getNamespace().equals("minecraft") || vanillaRecipes.contains(id.toString()))) {
					recipes.add(holder);
				}
			}

			if (!recipes.isEmpty()) {
				RecipeSerializer<?> entrySerializer = recipes.get(0).value().getSerializer();
				list.add(new FabricRecipeSyncPayload.Entry(entrySerializer, recipes));
			}
		}

		var payload = new FabricRecipeSyncPayload(list);
		FabricRecipeSyncPayload.CODEC.encode(buffer, payload);

		byte[] bytes = new byte[buffer.writerIndex()];
		buffer.getBytes(0, bytes);

		return bytes;
	}

	private static void sendPayload(ServerPlayer player, Identifier id, byte[] bytes) {
		player.connection.send(new ClientboundCustomPayloadPacket(new DiscardedPayload(id, Unpooled.wrappedBuffer(bytes))));
	}
}
