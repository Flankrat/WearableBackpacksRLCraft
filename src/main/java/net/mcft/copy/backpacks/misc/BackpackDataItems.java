package net.mcft.copy.backpacks.misc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemStackHandler;

import net.mcft.copy.backpacks.api.IBackpackData;

/** The contents of a regular backpack: its size, items, and (until it's
 *  first opened) the loot table it gets filled from. */
public class BackpackDataItems implements IBackpackData {

	public static final String TAG_SIZE  = "size";
	public static final String TAG_ITEMS = "items";
	public static final String TAG_LOOT_TABLE      = "LootTable";
	public static final String TAG_LOOT_TABLE_SEED = "LootTableSeed";

	private BackpackSize _size;
	private ItemStackHandler _items = null;
	private String _lootTable = null;
	private long _lootTableSeed = 0;

	public BackpackDataItems(int columns, int rows) { this(new BackpackSize(columns, rows)); }
	public BackpackDataItems(BackpackSize size) { _size = size; }

	/** Returns the size (in columns and rows) of this backpack. */
	public BackpackSize getSize() { return _size; }

	/** Returns the contained items of this backpack, generating it if necessary. */
	public ItemStackHandler getItems() { return getItems(null, null); }
	/** Returns the contained items of this backpack as accessed by
	 *  the specified level and player, generating it if necessary. */
	public ItemStackHandler getItems(Level level, Player player) {
		if (_items == null) {
			_items = new ItemStackHandler(_size.getColumns() * _size.getRows());
			// Fill a mob's backpack from its loot table the first time it's looked into.
			if ((_lootTable != null) && (level instanceof ServerLevel serverLevel)) {
				generateLoot(_items, _lootTable, _lootTableSeed, serverLevel, player);
				_lootTable = null;
			}
		}
		return _items;
	}

	/** Returns the items as a list (empty slots included). */
	public List<ItemStack> getItemList(Level level, Player player) {
		ItemStackHandler items = getItems(level, player);
		List<ItemStack> list = new ArrayList<>(items.getSlots());
		for (int i = 0; i < items.getSlots(); i++) list.add(items.getStackInSlot(i));
		return list;
	}

	/** Sets the backpack's loot table and seed. */
	public void setLootTable(String lootTable, long lootTableSeed) {
		if (_items != null) throw new UnsupportedOperationException();
		_lootTable = lootTable;
		_lootTableSeed = lootTableSeed;
	}


	/** Fills 60-80% of the slots (at most) with loot, placed in random slots. */
	public static void generateLoot(ItemStackHandler items, String tableStr, long seed,
	                                ServerLevel level, Player player) {
		Random rnd = new Random(seed);
		double maxFullness = (0.6 + rnd.nextDouble() * 0.2);
		int maxOccupiedSlots = (int)Math.ceil(items.getSlots() * maxFullness);

		LootTable table = level.getServer().getLootData().getLootTable(new ResourceLocation(tableStr));
		// Same parameters as opening a loot chest (the default table includes the dungeon chest table).
		LootParams params = new LootParams.Builder(level)
			.withParameter(LootContextParams.ORIGIN, (player != null) ? player.position() : Vec3.ZERO)
			.withOptionalParameter(LootContextParams.THIS_ENTITY, player)
			.withLuck((player != null) ? player.getLuck() : 0)
			.create(LootContextParamSets.CHEST);
		List<ItemStack> loot = new ArrayList<>(table.getRandomItems(params, seed));
		Collections.shuffle(loot, rnd);

		List<Integer> randomizedSlots = new ArrayList<>(items.getSlots());
		for (int i = 0; i < items.getSlots(); i++) randomizedSlots.add(i);
		Collections.shuffle(randomizedSlots, rnd);
		for (int i = 0; (i < maxOccupiedSlots) && (i < loot.size()); i++)
			items.setStackInSlot(randomizedSlots.get(i), loot.get(i));
	}


	@Override
	public Tag serializeNBT() {
		CompoundTag compound = new CompoundTag();
		compound.put(TAG_SIZE, _size.serializeNBT());
		if (_items != null) compound.put(TAG_ITEMS, _items.serializeNBT());
		if (_lootTable != null) {
			compound.putString(TAG_LOOT_TABLE, _lootTable);
			compound.putLong(TAG_LOOT_TABLE_SEED, _lootTableSeed);
		}
		return compound;
	}

	@Override
	public void deserializeNBT(Tag nbt) {
		if (!(nbt instanceof CompoundTag compound)) return;
		if (compound.contains(TAG_SIZE)) {
			_size  = BackpackSize.parse(compound.get(TAG_SIZE));
			_items = null;
			if (compound.contains(TAG_ITEMS)) {
				ItemStackHandler loaded = new ItemStackHandler();
				loaded.deserializeNBT(compound.getCompound(TAG_ITEMS));
				// The saved handler normally matches the saved size. If it doesn't (edited NBT),
				// copy what fits so the screen's slots never point past the end.
				_items = new ItemStackHandler(_size.getColumns() * _size.getRows());
				for (int i = 0; i < Math.min(loaded.getSlots(), _items.getSlots()); i++)
					_items.setStackInSlot(i, loaded.getStackInSlot(i));
			} else if (compound.contains(TAG_LOOT_TABLE)) {
				_lootTable     = compound.getString(TAG_LOOT_TABLE);
				_lootTableSeed = compound.getLong(TAG_LOOT_TABLE_SEED);
			}
		}
	}

}
