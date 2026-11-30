package net.mcft.copy.backpacks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import net.mcft.copy.backpacks.api.BackpackHelper;
import net.mcft.copy.backpacks.api.BackpackRegistry;
import net.mcft.copy.backpacks.api.BackpackRegistry.BackpackEntry;
import net.mcft.copy.backpacks.api.IBackpack;
import net.mcft.copy.backpacks.api.IBackpackData;
import net.mcft.copy.backpacks.api.IBackpackType;
import net.mcft.copy.backpacks.block.entity.TileEntityBackpack;
import net.mcft.copy.backpacks.config.ModConfig;
import net.mcft.copy.backpacks.effect.EncumberedEffect;
import net.mcft.copy.backpacks.item.ItemBackpack;
import net.mcft.copy.backpacks.misc.BackpackCapability;
import net.mcft.copy.backpacks.misc.util.WorldUtils;
import net.mcft.copy.backpacks.network.BackpacksChannel;
import net.mcft.copy.backpacks.network.MessageBackpackUpdate;

/** Gameplay event handlers (the 1.12.2 mod's ProxyCommon). Registered on the Forge event bus. */
public final class CommonEvents {

	private CommonEvents() {  }

	// Attaching / sending capability

	@SubscribeEvent
	public static void onAttachCapabilitiesEntity(AttachCapabilitiesEvent<Entity> event) {
		if (!BackpackRegistry.canEntityWearBackpacks(event.getObject())) return;
		// Give entities that can wear backpacks the backpack capability.
		BackpackCapability.Provider provider = new BackpackCapability.Provider((LivingEntity)event.getObject());
		event.addCapability(BackpackCapability.IDENTIFIER, provider);
		event.addListener(provider::invalidate);
	}

	@SubscribeEvent
	public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event)
		{ sendBackpackStack(event.getEntity(), event.getEntity()); }
	@SubscribeEvent
	public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event)
		{ sendBackpackStack(event.getEntity(), event.getEntity()); }
	@SubscribeEvent
	public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event)
		{ sendBackpackStack(event.getEntity(), event.getEntity()); }
	@SubscribeEvent
	public static void onPlayerStartTracking(PlayerEvent.StartTracking event) {
		sendBackpackStack(event.getTarget(), event.getEntity());
		sendBackpackOpen(event.getTarget(), event.getEntity());
	}

	/** Tells a player what backpack the carrier wears in its hidden slot (Curios syncs its own slot). */
	private static void sendBackpackStack(Entity carrier, Player player) {
		if (!(player instanceof ServerPlayer serverPlayer)) return;
		if (!(BackpackHelper.getBackpackCapability(carrier) instanceof BackpackCapability backpack)) return;
		if (backpack.stack.isEmpty()) return;
		BackpacksChannel.CHANNEL.send(PacketDistributor.PLAYER.with(() -> serverPlayer),
			MessageBackpackUpdate.stack(carrier, backpack.stack));
	}

	/** Tells a player who just started seeing the carrier that its worn backpack is open. The open
	 *  message is otherwise only sent when the state changes, so a player who walks up while someone
	 *  is already looking inside would see the lid closed. Sent for Curios backpacks too. */
	private static void sendBackpackOpen(Entity carrier, Player player) {
		if (!(player instanceof ServerPlayer serverPlayer)) return;
		IBackpack backpack = BackpackHelper.getBackpack(carrier);
		if ((backpack == null) || (backpack.getPlayersUsing() <= 0)) return;
		BackpacksChannel.CHANNEL.send(PacketDistributor.PLAYER.with(() -> serverPlayer),
			MessageBackpackUpdate.open(carrier, true));
	}

	// Mobs spawning with backpacks

	@SubscribeEvent
	public static void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
		// 1.12.2 used CheckSpawn, which fired for natural and spawner spawns only.
		MobSpawnType type = event.getSpawnType();
		boolean fromSpawner = (type == MobSpawnType.SPAWNER);
		boolean natural = (type == MobSpawnType.NATURAL) || (type == MobSpawnType.CHUNK_GENERATION);
		if (!(fromSpawner ? ModConfig.spawnFromSpawners() : (natural && ModConfig.spawnNaturally()))) return;

		LivingEntity entity = event.getEntity();
		for (BackpackEntry entry : BackpackRegistry.getBackpackEntries(entity)) {
			if ((entry.chance == 0) || (entity.getRandom().nextDouble() > (1.0 / entry.chance))) continue;
			if (!(BackpackHelper.getBackpackCapability(entity) instanceof BackpackCapability backpack)) return;
			// Set the backpack capability of the entity to spawn with the specified backpack.
			// This waits until the first tick, after its armor has been generated.
			backpack.spawnWith = entry;
			break;
		}
	}

	/** Called on the first tick of a mob that spawned with a backpack. */
	private static void onSpawnedWith(LivingEntity entity, BackpackCapability backpack, BackpackEntry entry) {
		backpack.spawnWith = null;
		if (entry.getBackpackItem() == null) return;
		ItemStack stack = new ItemStack(entry.getBackpackItem());

		if ((entry.colorRange != null) && (stack.getItem() instanceof ItemBackpack item))
			item.setColor(stack, entry.colorRange.getRandom()); // Set a random color!

		IBackpackType type = BackpackHelper.getBackpackType(stack);
		IBackpackData data = type.createBackpackData(stack);
		BackpackHelper.setEquippedBackpack(entity, stack, data);
		type.onSpawnedWith(entity, backpack, entry.lootTable);
		backpack.mayDespawn = true;
	}

	// Backpack interactions / events

	/** Sneak + right click the ground with an empty hand: place down the equipped backpack. */
	@SubscribeEvent
	public static void onPlayerInteractBlock(PlayerInteractEvent.RightClickBlock event) {
		Player player = event.getEntity();
		if (!player.isShiftKeyDown() || (event.getHand() != InteractionHand.MAIN_HAND) ||
		    !player.getMainHandItem().isEmpty()) return;

		IBackpack backpack = BackpackHelper.getBackpack(player);
		if (backpack == null) return;

		Level level = event.getLevel();
		BlockPos pos = ItemBackpack.placementPos(level, event.getPos(), event.getFace());
		// Also takes care of moving the contents and unequipping.
		if ((pos != null) && BackpackHelper.placeBackpack(level, pos, backpack.getStack(), player, false)) {
			player.swing(InteractionHand.MAIN_HAND);
			// Stops the block being used and the off hand being tried next.
			event.setCanceled(true);
			event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
		}
	}

	/** Undoes a cancelled backpack placement (Lycanites cancels it in boss arenas, which voided the backpack). */
	@SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
	public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
		if (!event.isCanceled() || !ModConfig.ignoreCancellation() || event.getLevel().isClientSide()) return;
		if (event.getLevel().getBlockEntity(event.getPos()) instanceof TileEntityBackpack)
			event.setCanceled(false);
	}

	/** Undoes a cancelled backpack break (Lycanites cancels it in boss arenas, which could trap the backpack). */
	@SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
	public static void onBlockBreak(BlockEvent.BreakEvent event) {
		if (!event.isCanceled() || !ModConfig.ignoreCancellation() || event.getLevel().isClientSide()) return;
		if (event.getLevel().getBlockEntity(event.getPos()) instanceof TileEntityBackpack)
			event.setCanceled(false);
	}

	/** Right clicking someone's back opens their equipped backpack. */
	@SubscribeEvent
	public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
		if (!ModConfig.enableEquippedInteraction() || (event.getHand() != InteractionHand.MAIN_HAND)) return;
		if (!(event.getTarget() instanceof LivingEntity target)) return;
		Player player = event.getEntity();

		IBackpack backpack = BackpackHelper.getBackpack(target);
		if ((backpack == null) || !BackpackHelper.canInteractWithEquippedBackpack(player, target)) return;

		IBackpackType type = backpack.getBackpackType();
		if (type == null) {
			WearableBackpacks.LOG.error("Backpack type was null when accessing equipped backpack");
			return;
		}
		if (!player.level().isClientSide && (backpack.getData() == null)) {
			IBackpackData data = type.createBackpackData(backpack.getStack());
			if (data != null) {
				// Only show this error message if the backpack type is supposed to have backpack data.
				WearableBackpacks.LOG.error("Backpack data was null when accessing equipped backpack");
				backpack.setData(data);
			}
		}
		type.onEquippedInteract(player, target, backpack);
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
	}

	@SubscribeEvent
	public static void onLivingTick(LivingEvent.LivingTickEvent event) {
		// Update equipped backpacks and check if they've been removed somehow.
		LivingEntity entity = event.getEntity();
		if (!(BackpackHelper.getBackpackCapability(entity) instanceof BackpackCapability backpack)) return;

		if ((backpack.spawnWith != null) && !entity.level().isClientSide)
			onSpawnedWith(entity, backpack, backpack.spawnWith);
		boolean hasBackpack = !backpack.getStack().isEmpty();

		if (backpack.lastType != null) {
			// The backpack was in the Curios slot. If it's gone without being placed
			// down (another mod, /clear...), drop its contents so they aren't lost.
			if (!hasBackpack && !entity.level().isClientSide) {
				backpack.lastType.onFaultyRemoval(entity, backpack);
				backpack.lastType = null;
				backpack.setData(null);
				return;
			}
		} else if (!hasBackpack) return;

		if (backpack.getBackpackType() == null) return;
		backpack.getBackpackType().onEquippedTick(entity, backpack);
		// Backpacks in the hidden slot get the worn effect here (Curios ones via curioTick).
		if (!backpack.stack.isEmpty()) ItemBackpack.applyWornEffect(entity);
		if (entity.level().isClientSide)
			BackpackHelper.updateLidTicks(backpack, entity.getX(), entity.getY() + 1.0, entity.getZ());
	}

	/** If an entity wearing a backpack dies, try to place it as a block, or drop the items.
	 *  Runs last and skips cancelled deaths, so mods that stop a death (revive mods) keep the backpack on. */
	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void onLivingDeath(LivingDeathEvent event) {
		LivingEntity entity = event.getEntity();
		Level level = entity.level();
		if (level.isClientSide) return;

		if (!(BackpackHelper.getBackpackCapability(entity) instanceof BackpackCapability backpack)) return;
		if (backpack.getStack().isEmpty()) return;

		// If keep inventory is on, keep the backpack capability so we
		// can copy it over to the new player entity in onPlayerClone.
		if (WorldUtils.shouldKeepItem(entity)) return;

		// Attempt to place the backpack as a block instead of dropping the items.
		if (ModConfig.dropAsBlockOnDeath()) {

			List<BlockCoord> coords = new ArrayList<>();
			for (int x = -2; x <= 2; x++)
				for (int z = -2; z <= 2; z++)
					coords.add(new BlockCoord(entity, x, z));

			// Try to place the backpack on the ground nearby,
			// or look for a ground above or below to place it.
			coords.sort(Comparator.comparingDouble(c -> c.distance));
			boolean mayDespawn = backpack.mayDespawn;
			while (!coords.isEmpty()) {
				Iterator<BlockCoord> iter = coords.iterator();
				while (iter.hasNext()) {
					BlockCoord coord = iter.next();
					BlockPos pos = coord.pos();
					// Attempt to place and unequip the backpack at
					// this coordinate. If successful, we're done here.
					// In the air, it first falls down to where it would land (see landingSpot).
					// With nothing to land on (the void), the "voidBehavior" config decides.
					BlockPos landing = landingSpot(level, pos);
					ModConfig.VoidBehavior overVoid = (landing == null) ? ModConfig.voidBehavior() : null;
					if (overVoid == ModConfig.VoidBehavior.BOTTOM)
						landing = new BlockPos(pos.getX(), level.getMinBuildHeight(), pos.getZ()); // on top of the void
					if ((landing != null) && !landing.equals(pos)
					    && BackpackHelper.placeBackpack(level, landing, backpack.getStack(), entity, true)) {
						if (level.getBlockEntity(landing) instanceof TileEntityBackpack placed)
							placed.setPlacedOnDeath(mayDespawn);
						return;
					}
					// FALL: don't place it here. If no spot nearby has ground either, the contents
					// and the backpack drop as items below, and fall into the void.
					if ((overVoid != ModConfig.VoidBehavior.FALL)
					    && BackpackHelper.placeBackpack(level, pos, backpack.getStack(), entity, true)) {
						if (level.getBlockEntity(pos) instanceof TileEntityBackpack placed)
							placed.setPlacedOnDeath(mayDespawn);
						return;
					}
					boolean replaceable = level.getBlockState(pos).canBeReplaced();
					coord.y += (replaceable ? -1 : 1);
					coord.moved += (replaceable ? 1 : 5);
					if ((coord.y <= level.getMinBuildHeight()) || (coord.y >= level.getMaxBuildHeight()) ||
					    (coord.moved > 24 - coord.distance * 4)) iter.remove();
				}
			}

		}

		// In the case of regular backpacks, this causes their contents to be dropped.
		backpack.getBackpackType().onDeath(entity, backpack);

		// Drop the backpack as an item and remove it from the entity.
		if (!backpack.getStack().isEmpty())
			WorldUtils.dropStackFromEntity(entity, backpack.getStack(), 4.0F);
		BackpackHelper.setEquippedBackpack(entity, ItemStack.EMPTY, null);
	}

	/** Where a backpack placed at `pos` would come to rest if it fell: through air and other
	 *  replaceable blocks without fluid (tall grass, snow layers...) down to the first solid block.
	 *  If it reaches a fluid on the way, it stops in that top fluid block, floating at the surface
	 *  (a waterlogged backpack in water). Returns `pos` itself if it's in a fluid already or sits on
	 *  something solid, and null if there's nothing below it down to the bottom of the world (the
	 *  void; the "voidBehavior" config then decides what happens). */
	private static BlockPos landingSpot(Level level, BlockPos pos) {
		if (!level.getFluidState(pos).isEmpty()) return pos; // died in water or lava: 1.12.2 placement
		BlockPos current = pos;
		// The lowest layer of the world counts too (bedrock at the bottom of the Overworld is ground).
		while (current.getY() - 1 >= level.getMinBuildHeight()) {
			BlockPos below = current.below();
			if (!level.getFluidState(below).isEmpty()) return below; // hit the surface of a fluid: float there
			if (!level.getBlockState(below).canBeReplaced()) return current; // landed on solid ground
			current = below; // still falling
		}
		return null; // nothing to land on
	}

	/** A spot near a dying entity to try placing its backpack at. */
	private static final class BlockCoord {
		final int x, z;
		int y;
		final double distance;
		int moved = 0;
		BlockCoord(Entity entity, int dx, int dz) {
			x = (int)Math.floor(entity.getX()) + dx;
			y = (int)Math.floor(entity.getY());
			z = (int)Math.floor(entity.getZ()) + dz;
			distance = Math.sqrt(Math.pow(x + 0.5 - entity.getX(), 2) +
			                     Math.pow(y + 0.5 - entity.getY(), 2) +
			                     Math.pow(z + 0.5 - entity.getZ(), 2));
		}
		BlockPos pos() { return new BlockPos(x, y, z); }
	}

	/** With keepInventory on (or returning from the End), copies the backpack over to the new player entity. */
	@SubscribeEvent
	public static void onPlayerClone(PlayerEvent.Clone event) {
		Player original = event.getOriginal();
		original.reviveCaps();
		try {
			if (!(BackpackHelper.getBackpackCapability(original) instanceof BackpackCapability from)) return;
			if (!(BackpackHelper.getBackpackCapability(event.getEntity()) instanceof BackpackCapability to)) return;
			// Copy the fields directly: Curios copies its own slot over separately.
			to.stack    = from.stack;
			to.lastType = from.lastType;
			to.data     = from.data;
		} finally {
			original.invalidateCaps();
		}
	}

	/** Encumbered slows mining (1.20.1 has no mining speed attribute for it to change). */
	@SubscribeEvent
	public static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
		EncumberedEffect.onBreakSpeed(event);
	}

}
