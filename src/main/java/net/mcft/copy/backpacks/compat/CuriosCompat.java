package net.mcft.copy.backpacks.compat;

import java.util.Optional;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/** Every Curios call the mod makes goes through here.
 *  <p>
 *  1.20.1 port: replaces the 1.12.2 mod's Baubles "body" slot. Worn backpacks
 *  go in the first Curios "back" slot. Players get that slot from this mod's
 *  data/wearablebackpacks/curios/entities/backpack.json, and the backpack is
 *  allowed in it through the curios:back item tag. */
public final class CuriosCompat {

	private CuriosCompat() {  }

	/** The Curios slot type backpacks are worn in. */
	public static final String SLOT = "back";

	/** Returns the player's back slot stacks, if the player has that slot. */
	private static Optional<IDynamicStackHandler> getBackStacks(Player player) {
		return CuriosApi.getCuriosInventory(player).resolve()
			.flatMap(handler -> handler.getStacksHandler(SLOT))
			.map(ICurioStacksHandler::getStacks)
			.filter(stacks -> stacks.getSlots() > 0);
	}

	/** Returns if the player has a back slot. */
	public static boolean hasBackSlot(Player player) {
		return getBackStacks(player).isPresent();
	}

	/** Returns the item in the player's back slot (EMPTY if none or no slot). */
	public static ItemStack getBackSlotStack(Player player) {
		return getBackStacks(player).map(stacks -> stacks.getStackInSlot(0)).orElse(ItemStack.EMPTY);
	}

	/** Returns if the player has a back slot and nothing is in it. */
	public static boolean isBackSlotEmpty(Player player) {
		return getBackStacks(player).map(stacks -> stacks.getStackInSlot(0).isEmpty()).orElse(false);
	}

	/** Puts a stack in the player's back slot. Returns false if the player has no back slot.
	 *  Curios notices the change on its next tick and syncs it to everyone. */
	public static boolean setBackSlotStack(Player player, ItemStack stack) {
		Optional<IDynamicStackHandler> stacks = getBackStacks(player);
		stacks.ifPresent(s -> s.setStackInSlot(0, stack));
		return stacks.isPresent();
	}

	/** Returns false if the player turned off rendering for their back slot in the Curios screen. */
	public static boolean isBackSlotVisible(Player player) {
		return CuriosApi.getCuriosInventory(player).resolve()
			.flatMap(handler -> handler.getStacksHandler(SLOT))
			.map(handler -> handler.getRenders().isEmpty() || handler.getRenders().get(0))
			.orElse(true);
	}

	/** Returns if the player currently has a Curios screen open. */
	public static boolean isCuriosMenuOpen(Player player) {
		return (player.containerMenu != null)
			&& player.containerMenu.getClass().getName().startsWith("top.theillusivec4.curios.");
	}
	
}
