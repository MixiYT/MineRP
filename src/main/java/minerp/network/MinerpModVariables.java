package minerp.network;

import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;

import minerp.MinerpMod;

import java.util.function.Supplier;

@EventBusSubscriber
public class MinerpModVariables {
	public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MinerpMod.MODID);
	public static final Supplier<AttachmentType<PlayerVariables>> PLAYER_VARIABLES = ATTACHMENT_TYPES.register("player_variables", () -> AttachmentType.serializable(PlayerVariables::new).build());

	@SubscribeEvent
	public static void init(FMLCommonSetupEvent event) {
		MinerpMod.addNetworkMessage(SavedDataSyncMessage.TYPE, SavedDataSyncMessage.STREAM_CODEC, SavedDataSyncMessage::handleData);
		MinerpMod.addNetworkMessage(PlayerVariablesSyncMessage.TYPE, PlayerVariablesSyncMessage.STREAM_CODEC, PlayerVariablesSyncMessage::handleData);
	}

	@SubscribeEvent
	public static void onPlayerLoggedInSyncPlayerVariables(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player)
			PacketDistributor.sendToPlayer(player, new PlayerVariablesSyncMessage(player.getData(PLAYER_VARIABLES)));
	}

	@SubscribeEvent
	public static void onPlayerRespawnedSyncPlayerVariables(PlayerEvent.PlayerRespawnEvent event) {
		if (event.getEntity() instanceof ServerPlayer player)
			PacketDistributor.sendToPlayer(player, new PlayerVariablesSyncMessage(player.getData(PLAYER_VARIABLES)));
	}

	@SubscribeEvent
	public static void onPlayerChangedDimensionSyncPlayerVariables(PlayerEvent.PlayerChangedDimensionEvent event) {
		if (event.getEntity() instanceof ServerPlayer player)
			PacketDistributor.sendToPlayer(player, new PlayerVariablesSyncMessage(player.getData(PLAYER_VARIABLES)));
	}

	@SubscribeEvent
	public static void onPlayerTickUpdateSyncPlayerVariables(PlayerTickEvent.Post event) {
		if (event.getEntity() instanceof ServerPlayer player && player.getData(PLAYER_VARIABLES)._syncDirty) {
			PacketDistributor.sendToPlayer(player, new PlayerVariablesSyncMessage(player.getData(PLAYER_VARIABLES)));
			player.getData(PLAYER_VARIABLES)._syncDirty = false;
		}
	}

	@SubscribeEvent
	public static void clonePlayer(PlayerEvent.Clone event) {
		PlayerVariables original = event.getOriginal().getData(PLAYER_VARIABLES);
		PlayerVariables clone = new PlayerVariables();
		clone.LRub = original.LRub;
		clone.crustaliser = original.crustaliser;
		clone.thirsty = original.thirsty;
		clone.fatigue = original.fatigue;
		clone.BuyBank = original.BuyBank;
		clone.ownsLayZon = original.ownsLayZon;
		clone.installedApps = original.installedApps;
		clone.BuyZon = original.BuyZon;
		clone.PayCard = original.PayCard;
		clone.VpnEnabled = original.VpnEnabled;
		clone.BuyVpn = original.BuyVpn;
		clone.BuyTgram = original.BuyTgram;
		clone.VpnTier = original.VpnTier;
		clone.VpnExpiresAtTick = original.VpnExpiresAtTick;
		clone.VpnNextDropTick = original.VpnNextDropTick;
		clone.VpnFakeX = original.VpnFakeX;
		clone.VpnFakeZ = original.VpnFakeZ;
		clone.NotesText = original.NotesText;
		clone.portfolio = original.portfolio.clone();
		clone.art = original.art;
		if (!event.isWasDeath()) {
		}
		event.getEntity().setData(PLAYER_VARIABLES, clone);
	}

	@SubscribeEvent
	public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			SavedData mapdata = MapVariables.get(player.level());
			SavedData worlddata = WorldVariables.get(player.level());
			if (mapdata != null)
				PacketDistributor.sendToPlayer(player, new SavedDataSyncMessage(0, mapdata));
			if (worlddata != null)
				PacketDistributor.sendToPlayer(player, new SavedDataSyncMessage(1, worlddata));
		}
	}

	@SubscribeEvent
	public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			SavedData worlddata = WorldVariables.get(player.level());
			if (worlddata != null)
				PacketDistributor.sendToPlayer(player, new SavedDataSyncMessage(1, worlddata));
		}
	}

	@SubscribeEvent
	public static void onWorldTick(LevelTickEvent.Post event) {
		if (event.getLevel() instanceof ServerLevel level) {
			WorldVariables worldVariables = WorldVariables.get(level);
			if (worldVariables._syncDirty) {
				PacketDistributor.sendToPlayersInDimension(level, new SavedDataSyncMessage(1, worldVariables));
				worldVariables._syncDirty = false;
			}
			MapVariables mapVariables = MapVariables.get(level);
			if (mapVariables._syncDirty) {
				PacketDistributor.sendToAllPlayers(new SavedDataSyncMessage(0, mapVariables));
				mapVariables._syncDirty = false;
			}
		}
	}

	public static class WorldVariables extends SavedData {
		public static final String DATA_NAME = "minerp_worldvars";
		boolean _syncDirty = false;

		public static WorldVariables load(CompoundTag tag, HolderLookup.Provider lookupProvider) {
			WorldVariables data = new WorldVariables();
			data.read(tag, lookupProvider);
			return data;
		}

		public void read(CompoundTag nbt, HolderLookup.Provider lookupProvider) {
		}

		@Override
		public CompoundTag save(CompoundTag nbt, HolderLookup.Provider lookupProvider) {
			return nbt;
		}

		public void markSyncDirty() {
			this.setDirty();
			this._syncDirty = true;
		}

		static WorldVariables clientSide = new WorldVariables();

		public static WorldVariables get(LevelAccessor world) {
			if (world instanceof ServerLevel level) {
				return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(WorldVariables::new, WorldVariables::load), DATA_NAME);
			} else {
				return clientSide;
			}
		}
	}

	public static class MapVariables extends SavedData {
		public static final String DATA_NAME = "minerp_mapvars";
		boolean _syncDirty = false;
		public double shop_last_day = 0;
		public double shop_slots_unlocked = 0;
		public ItemStack shop_item_1 = ItemStack.EMPTY;
		public ItemStack shop_item_2 = ItemStack.EMPTY;
		public ItemStack shop_item_3 = ItemStack.EMPTY;
		public ItemStack shop_item_4 = ItemStack.EMPTY;
		public ItemStack shop_item_5 = ItemStack.EMPTY;
		public ItemStack shop_item_6 = ItemStack.EMPTY;
		public ItemStack shop_item_7 = ItemStack.EMPTY;
		public ItemStack shop_item_8 = ItemStack.EMPTY;
		public ItemStack shop_item_9 = ItemStack.EMPTY;
		public ItemStack shop_item_10 = ItemStack.EMPTY;

		public static MapVariables load(CompoundTag tag, HolderLookup.Provider lookupProvider) {
			MapVariables data = new MapVariables();
			data.read(tag, lookupProvider);
			return data;
		}

		public void read(CompoundTag nbt, HolderLookup.Provider lookupProvider) {
			shop_last_day = nbt.getDouble("shop_last_day");
			shop_slots_unlocked = nbt.getDouble("shop_slots_unlocked");
			shop_item_1 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_1"));
			shop_item_2 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_2"));
			shop_item_3 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_3"));
			shop_item_4 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_4"));
			shop_item_5 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_5"));
			shop_item_6 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_6"));
			shop_item_7 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_7"));
			shop_item_8 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_8"));
			shop_item_9 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_9"));
			shop_item_10 = ItemStack.parseOptional(lookupProvider, nbt.getCompound("shop_item_10"));
		}

		@Override
		public CompoundTag save(CompoundTag nbt, HolderLookup.Provider lookupProvider) {
			nbt.putDouble("shop_last_day", shop_last_day);
			nbt.putDouble("shop_slots_unlocked", shop_slots_unlocked);
			nbt.put("shop_item_1", shop_item_1.saveOptional(lookupProvider));
			nbt.put("shop_item_2", shop_item_2.saveOptional(lookupProvider));
			nbt.put("shop_item_3", shop_item_3.saveOptional(lookupProvider));
			nbt.put("shop_item_4", shop_item_4.saveOptional(lookupProvider));
			nbt.put("shop_item_5", shop_item_5.saveOptional(lookupProvider));
			nbt.put("shop_item_6", shop_item_6.saveOptional(lookupProvider));
			nbt.put("shop_item_7", shop_item_7.saveOptional(lookupProvider));
			nbt.put("shop_item_8", shop_item_8.saveOptional(lookupProvider));
			nbt.put("shop_item_9", shop_item_9.saveOptional(lookupProvider));
			nbt.put("shop_item_10", shop_item_10.saveOptional(lookupProvider));
			return nbt;
		}

		public void markSyncDirty() {
			this.setDirty();
			_syncDirty = true;
		}

		static MapVariables clientSide = new MapVariables();

		public static MapVariables get(LevelAccessor world) {
			if (world instanceof ServerLevelAccessor serverLevelAcc) {
				return serverLevelAcc.getLevel().getServer().getLevel(Level.OVERWORLD).getDataStorage().computeIfAbsent(new SavedData.Factory<>(MapVariables::new, MapVariables::load), DATA_NAME);
			} else {
				return clientSide;
			}
		}
	}

	public record SavedDataSyncMessage(int dataType, SavedData data) implements CustomPacketPayload {
		public static final Type<SavedDataSyncMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "saved_data_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, SavedDataSyncMessage> STREAM_CODEC = StreamCodec.of((RegistryFriendlyByteBuf buffer, SavedDataSyncMessage message) -> {
			buffer.writeInt(message.dataType);
			if (message.data != null)
				buffer.writeNbt(message.data.save(new CompoundTag(), buffer.registryAccess()));
		}, (RegistryFriendlyByteBuf buffer) -> {
			int dataType = buffer.readInt();
			CompoundTag nbt = buffer.readNbt();
			SavedData data = null;
			if (nbt != null) {
				data = dataType == 0 ? new MapVariables() : new WorldVariables();
				if (data instanceof MapVariables mapVariables)
					mapVariables.read(nbt, buffer.registryAccess());
				else if (data instanceof WorldVariables worldVariables)
					worldVariables.read(nbt, buffer.registryAccess());
			}
			return new SavedDataSyncMessage(dataType, data);
		});

		@Override
		public Type<SavedDataSyncMessage> type() {
			return TYPE;
		}

		public static void handleData(final SavedDataSyncMessage message, final IPayloadContext context) {
			if (context.flow() == PacketFlow.CLIENTBOUND && message.data != null) {
				context.enqueueWork(() -> {
					if (message.dataType == 0)
						MapVariables.clientSide.read(message.data.save(new CompoundTag(), context.player().registryAccess()), context.player().registryAccess());
					else
						WorldVariables.clientSide.read(message.data.save(new CompoundTag(), context.player().registryAccess()), context.player().registryAccess());
				}).exceptionally(e -> {
					context.connection().disconnect(Component.literal(e.getMessage()));
					return null;
				});
			}
		}
	}

	public static class PlayerVariables implements INBTSerializable<CompoundTag> {
		boolean _syncDirty = false;
		public double LRub = 0;
		public double crustaliser = 0;
		public double thirsty = 4.0;
		public double fatigue;
		public boolean BuyBank = false;
		public int installedApps;
		public boolean ownsLayZon;
		public boolean BuyZon = false;
		public boolean PayCard = false;
		public boolean VpnEnabled = false;
		public boolean BuyVpn = false;
		public boolean BuyTgram = false;
		public int VpnTier = 0;
		public long VpnExpiresAtTick = 0L;
		public long VpnNextDropTick = 0L;
		public int VpnFakeX = 0;
		public int VpnFakeZ = 0;
		public String NotesText = "";
		public int[] portfolio = new int[minerp.data.Exchange.SYMBOLS.size()];
		public String art = "";

		@Override
		public CompoundTag serializeNBT(HolderLookup.Provider lookupProvider) {
			CompoundTag nbt = new CompoundTag();
			nbt.putDouble("LRub", LRub);
			nbt.putDouble("crustaliser", crustaliser);
			nbt.putDouble("thirsty", thirsty);
			nbt.putDouble("fatigue", fatigue);
			nbt.putBoolean("BuyBank", BuyBank);
			nbt.putInt("installedApps", installedApps);
			nbt.putBoolean("ownsLayZon",ownsLayZon || BuyZon);
			nbt.putBoolean("BuyZon", BuyZon);
			nbt.putBoolean("PayCard", PayCard);
			nbt.putBoolean("VpnEnabled", VpnEnabled);
			nbt.putBoolean("BuyVpn", BuyVpn);
			nbt.putBoolean("BuyTgram", BuyTgram);
			nbt.putInt("VpnTier", VpnTier);
			nbt.putLong("VpnExpiresAtTick", VpnExpiresAtTick);
			nbt.putLong("VpnNextDropTick", VpnNextDropTick);
			nbt.putInt("VpnFakeX", VpnFakeX);
			nbt.putInt("VpnFakeZ", VpnFakeZ);
			nbt.putIntArray("Portfolio", portfolio);
			nbt.putString("PixelArt", art);
			nbt.putString("NotesText", NotesText == null ? "" : NotesText);
			return nbt;
		}

		@Override
		public void deserializeNBT(HolderLookup.Provider lookupProvider, CompoundTag nbt) {
			LRub = nbt.getDouble("LRub");
			crustaliser = nbt.getDouble("crustaliser");
			thirsty = nbt.contains("thirsty") ? Math.clamp(nbt.getDouble("thirsty"),0,4) : 4;
			fatigue = Math.clamp(nbt.getDouble("fatigue"),0,100);
			BuyBank = nbt.getBoolean("BuyBank");
			installedApps = nbt.getInt("installedApps");
			BuyZon = nbt.getBoolean("BuyZon");
			ownsLayZon = BuyZon || nbt.getBoolean("ownsLayZon");
			PayCard = nbt.getBoolean("PayCard");
			VpnEnabled = nbt.getBoolean("VpnEnabled");
			BuyVpn = nbt.getBoolean("BuyVpn");
			BuyTgram = nbt.getBoolean("BuyTgram");
			VpnTier = nbt.getInt("VpnTier");
			VpnExpiresAtTick = nbt.getLong("VpnExpiresAtTick");
			VpnNextDropTick = nbt.getLong("VpnNextDropTick");
			VpnFakeX = nbt.getInt("VpnFakeX");
			VpnFakeZ = nbt.getInt("VpnFakeZ");
			NotesText = nbt.getString("NotesText");
			portfolio = java.util.Arrays.copyOf(nbt.getIntArray("Portfolio"), minerp.data.Exchange.SYMBOLS.size());
			art = nbt.getString("PixelArt");
		}

		public void markSyncDirty() {
			_syncDirty = true;
		}
	}

	public record PlayerVariablesSyncMessage(PlayerVariables data) implements CustomPacketPayload {
		public static final Type<PlayerVariablesSyncMessage> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(MinerpMod.MODID, "player_variables_sync"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PlayerVariablesSyncMessage> STREAM_CODEC = StreamCodec
				.of((RegistryFriendlyByteBuf buffer, PlayerVariablesSyncMessage message) -> buffer.writeNbt(message.data().serializeNBT(buffer.registryAccess())), (RegistryFriendlyByteBuf buffer) -> {
					PlayerVariablesSyncMessage message = new PlayerVariablesSyncMessage(new PlayerVariables());
					message.data.deserializeNBT(buffer.registryAccess(), buffer.readNbt());
					return message;
				});

		@Override
		public Type<PlayerVariablesSyncMessage> type() {
			return TYPE;
		}

		public static void handleData(final PlayerVariablesSyncMessage message, final IPayloadContext context) {
			if (context.flow() == PacketFlow.CLIENTBOUND && message.data != null) {
				context.enqueueWork(() -> context.player().getData(PLAYER_VARIABLES).deserializeNBT(context.player().registryAccess(), message.data.serializeNBT(context.player().registryAccess()))).exceptionally(e -> {
					context.connection().disconnect(Component.literal(e.getMessage()));
					return null;
				});
			}
		}
	}
}