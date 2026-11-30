package net.mcft.copy.backpacks.config;

import java.util.List;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.registries.ForgeRegistries;

import net.mcft.copy.backpacks.WearableBackpacks;
import net.mcft.copy.backpacks.misc.BackpackSize;

/** All of the mod's settings. Defaults are the 1.12.2 RLCraft Edition's usual configured values.
 *  <ul>
 *  <li>SERVER (per world, synced to players): gameplay settings, the 1.12.2 "Server" category.</li>
 *  <li>COMMON: which mobs wear backpacks, replacing the 1.12.2 config/wearablebackpacks/*.cfg lists.</li>
 *  <li>CLIENT: cosmetic settings, the 1.12.2 "Client" category.</li>
 *  </ul>
 *  The static getters fall back to the defaults while a config isn't loaded
 *  (for example the server config in the main menu). */
public final class ModConfig {

	private ModConfig() {  }

	// ---- SERVER ----

	public static final ForgeConfigSpec SERVER_SPEC;
	private static final ForgeConfigSpec.BooleanValue EQUIP_AS_CURIO;
	private static final ForgeConfigSpec.BooleanValue ENABLE_EQUIPPED_INTERACTION;
	private static final ForgeConfigSpec.BooleanValue ENABLE_SELF_INTERACTION;
	private static final ForgeConfigSpec.BooleanValue ENABLE_MACHINE_INTERACTION;
	private static final ForgeConfigSpec.BooleanValue DROP_AS_BLOCK_ON_DEATH;
	private static final ForgeConfigSpec.EnumValue<VoidBehavior> VOID_BEHAVIOR;
	private static final ForgeConfigSpec.BooleanValue IGNORE_CANCELLATION;
	private static final ForgeConfigSpec.IntValue BACKPACK_SIZE_COLUMN;
	private static final ForgeConfigSpec.IntValue BACKPACK_SIZE_ROW;
	private static final ForgeConfigSpec.BooleanValue SPAWN_NATURALLY;
	private static final ForgeConfigSpec.BooleanValue SPAWN_FROM_SPAWNERS;
	private static final ForgeConfigSpec.BooleanValue DO_POTION_EFFECT;
	private static final ForgeConfigSpec.IntValue POTION_EFFECT_AMPLIFIER;
	private static final ForgeConfigSpec.ConfigValue<String> POTION_EFFECT_NAME;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("Server Config").push("server");
		EQUIP_AS_CURIO = b
			.comment("Whether or not the backpack should be equipped in the Curios \"back\" slot.",
			         "If off, the backpack is worn in a hidden slot instead (like on mobs).")
			.translation("config.wearablebackpacks.server.equipAsCurio")
			.define("equipAsCurio", true);
		ENABLE_EQUIPPED_INTERACTION = b
			.comment("If enabled, allows equipped backpacks to be opened by other players by right clicking the target's back.")
			.translation("config.wearablebackpacks.general.enableEquippedInteraction")
			.define("enableEquippedInteraction", true);
		ENABLE_SELF_INTERACTION = b
			.comment("If enabled, allows players to open their own equipped backpack without requiring it to be placed first using a keybind.")
			.translation("config.wearablebackpacks.general.enableSelfInteraction")
			.define("enableSelfInteraction", false);
		ENABLE_MACHINE_INTERACTION = b
			.comment("If enabled, allows machines (such as hoppers) to interact with placed backpacks.")
			.translation("config.wearablebackpacks.general.enableMachineInteraction")
			.define("enableMachineInteraction", false);
		DROP_AS_BLOCK_ON_DEATH = b
			.comment("If enabled, places equipped backpacks as a block on death, instead of scattering the items all around.")
			.translation("config.wearablebackpacks.general.dropAsBlockOnDeath")
			.define("dropAsBlockOnDeath", true);
		VOID_BEHAVIOR = b
			.comment("What a backpack placed on death does if there's nothing below it to land on (the void, like in the End).",
			         "FLOAT: it stays where its owner died (like 1.12.2).",
			         "BOTTOM: it falls to the lowest block layer of the world and sits there, right on top of the void.",
			         "FALL: it falls into the void, and the backpack and its contents are lost.")
			.translation("config.wearablebackpacks.general.voidBehavior")
			.defineEnum("voidBehavior", VoidBehavior.FLOAT);
		IGNORE_CANCELLATION = b
			.comment("Should backpack placement and breaking attempt to ignore event cancellation? (Patches Lycanite's boss arena voiding backpacks)")
			.translation("config.wearablebackpacks.general.ignoreCancellation")
			.define("ignoreCancellation", true);
		BACKPACK_SIZE_COLUMN = b
			.comment("Column size of a normal backpack. Does not affect placed or equipped backpacks until turned back into an item.")
			.translation("config.wearablebackpacks.size.sizeColumn")
			.defineInRange("backpackSizeColumn", 9, BackpackSize.MIN.getColumns(), BackpackSize.MAX.getColumns());
		BACKPACK_SIZE_ROW = b
			.comment("Row size of a normal backpack. Does not affect placed or equipped backpacks until turned back into an item.")
			.translation("config.wearablebackpacks.size.sizeRow")
			.defineInRange("backpackSizeRow", 4, BackpackSize.MIN.getRows(), BackpackSize.MAX.getRows());
		SPAWN_NATURALLY = b
			.comment("Controls whether mobs spawned naturally can randomly be wearing backpacks.")
			.translation("config.wearablebackpacks.entity.spawnNaturally")
			.define("spawnNaturally", true);
		SPAWN_FROM_SPAWNERS = b
			.comment("Controls whether mobs spawned from spawners can randomly be wearing backpacks.")
			.translation("config.wearablebackpacks.entity.spawnFromSpawners")
			.define("spawnFromSpawners", true);
		DO_POTION_EFFECT = b
			.comment("Whether or not to apply a potion effect to the player while wearing a backpack.")
			.translation("config.wearablebackpacks.effect.doEffect")
			.define("doPotionEffect", true);
		POTION_EFFECT_AMPLIFIER = b
			.comment("Amplifier of the potion effect to be applied to the player while wearing a backpack.")
			.translation("config.wearablebackpacks.effect.effectAmplifier")
			.defineInRange("potionEffectAmplifier", 0, 0, 10);
		POTION_EFFECT_NAME = b
			.comment("The ID of the potion effect to be applied on the player while wearing a backpack. (Ex. minecraft:weakness)",
			         "wearablebackpacks:encumbered is this mod's own effect: -5% movement speed, -10% mining speed,",
			         "-15% attack speed and a little extra hunger drain per level.")
			.translation("config.wearablebackpacks.effect.effectName")
			.define("potionEffectName", "wearablebackpacks:encumbered");
		b.pop();
		SERVER_SPEC = b.build();
	}

	// ---- COMMON ----

	public static final ForgeConfigSpec COMMON_SPEC;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ENTITIES;
	public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ENTITY_BACKPACKS;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("Which mobs can wear backpacks. Changes need a restart.").push("entities");
		ENTITIES = b
			.comment("Entities that can wear backpacks and how the backpack is drawn on them, one entry per line.",
			         "Format: \"entityId,y,z,rotation,scale\" (y and z are in model pixels, rotation in degrees).")
			.translation("config.wearablebackpacks.entity.entities")
			.defineListAllowEmpty(List.of("entities"), () -> List.of(
				"minecraft:zombie,0.0,2.5,0.0,0.8",
				"minecraft:skeleton,0.0,2.5,0.0,0.8",
				"minecraft:zombified_piglin,0.0,2.5,0.0,0.8",
				"minecraft:husk,0.0,2.5,0.0,0.8",
				"minecraft:stray,0.0,2.5,0.0,0.8"
			), o -> o instanceof String);
		ENTITY_BACKPACKS = b
			.comment("Backpacks those entities can spawn wearing, one entry per line. The entity must be listed in \"entities\".",
			         "Format: \"entityId,colored,chance,lootTable\" - chance is 1 in X, colored backpacks get a random dye color.")
			.translation("config.wearablebackpacks.entity.entityBackpacks")
			.defineListAllowEmpty(List.of("entityBackpacks"), () -> List.of(
				"minecraft:zombie,false,800,wearablebackpacks:backpack/default",
				"minecraft:zombie,true,8000,wearablebackpacks:backpack/default",
				"minecraft:skeleton,false,1200,wearablebackpacks:backpack/default",
				"minecraft:skeleton,true,12000,wearablebackpacks:backpack/default",
				"minecraft:zombified_piglin,true,1000,wearablebackpacks:backpack/default",
				"minecraft:husk,false,800,wearablebackpacks:backpack/default",
				"minecraft:husk,true,8000,wearablebackpacks:backpack/default",
				"minecraft:stray,false,1200,wearablebackpacks:backpack/default",
				"minecraft:stray,true,12000,wearablebackpacks:backpack/default"
			), o -> o instanceof String);
		b.pop();
		COMMON_SPEC = b.build();
	}

	// ---- CLIENT ----

	public static final ForgeConfigSpec CLIENT_SPEC;
	private static final ForgeConfigSpec.DoubleValue ENCHANT_EFFECT_OPACITY;

	static {
		ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
		b.comment("Client Config").push("client");
		ENCHANT_EFFECT_OPACITY = b
			.comment("Controls the enchantment glint on equipped and placed backpacks, if present.",
			         "0 turns it off; any other value shows the normal enchantment glint.")
			.translation("config.wearablebackpacks.cosmetic.enchantEffectOpacity")
			.defineInRange("enchantEffectOpacity", 0.8, 0.0, 1.0);
		b.pop();
		CLIENT_SPEC = b.build();
	}


	// ---- Getters (safe to call before the config loads) ----

	private static <T> T get(ForgeConfigSpec spec, ForgeConfigSpec.ConfigValue<T> value) {
		return spec.isLoaded() ? value.get() : value.getDefault();
	}

	public static boolean equipAsCurio() { return get(SERVER_SPEC, EQUIP_AS_CURIO); }
	public static boolean enableEquippedInteraction() { return get(SERVER_SPEC, ENABLE_EQUIPPED_INTERACTION); }
	public static boolean enableSelfInteraction() { return get(SERVER_SPEC, ENABLE_SELF_INTERACTION); }
	public static boolean enableMachineInteraction() { return get(SERVER_SPEC, ENABLE_MACHINE_INTERACTION); }
	public static boolean dropAsBlockOnDeath() { return get(SERVER_SPEC, DROP_AS_BLOCK_ON_DEATH); }
	public static VoidBehavior voidBehavior() { return get(SERVER_SPEC, VOID_BEHAVIOR); }

	/** What a backpack placed on death does with nothing below it to land on (see "voidBehavior"). */
	public enum VoidBehavior {
		/** Stays where its owner died (1.12.2). */
		FLOAT,
		/** Sits on the lowest block layer of the world, right on top of the void. */
		BOTTOM,
		/** Isn't placed: it drops as items like without "dropAsBlockOnDeath", which fall into the void. */
		FALL
	}
	public static boolean ignoreCancellation() { return get(SERVER_SPEC, IGNORE_CANCELLATION); }
	public static boolean spawnNaturally() { return get(SERVER_SPEC, SPAWN_NATURALLY); }
	public static boolean spawnFromSpawners() { return get(SERVER_SPEC, SPAWN_FROM_SPAWNERS); }
	public static boolean doPotionEffect() { return get(SERVER_SPEC, DO_POTION_EFFECT); }
	public static int potionEffectAmplifier() { return get(SERVER_SPEC, POTION_EFFECT_AMPLIFIER); }
	public static double enchantEffectOpacity() { return get(CLIENT_SPEC, ENCHANT_EFFECT_OPACITY); }

	// Caches, cleared by onConfigChanged. Forge fires config reloads on its file-watcher thread,
	// so these are volatile and each getter reads its cache exactly once into a local: reading the
	// field twice (check, then return) could return the null a reload wrote in between.
	private static volatile BackpackSize _backpackSize = null;
	private static volatile MobEffect _backpackEffect = null;

	/** Default size of a newly made backpack. */
	public static BackpackSize getBackpackSize() {
		BackpackSize size = _backpackSize;
		if (size == null) {
			size = new BackpackSize(get(SERVER_SPEC, BACKPACK_SIZE_COLUMN), get(SERVER_SPEC, BACKPACK_SIZE_ROW));
			_backpackSize = size;
		}
		return size;
	}

	/** The effect worn backpacks give their wearer. Falls back to weakness if the ID is unknown, like 1.12.2. */
	public static MobEffect getBackpackEffect() {
		MobEffect effect = _backpackEffect;
		if (effect == null) {
			ResourceLocation id = ResourceLocation.tryParse(get(SERVER_SPEC, POTION_EFFECT_NAME));
			effect = (id != null) ? ForgeRegistries.MOB_EFFECTS.getValue(id) : null;
			if (effect == null) {
				WearableBackpacks.LOG.warn("Invalid potion effect '{}' in config, using weakness.", get(SERVER_SPEC, POTION_EFFECT_NAME));
				effect = MobEffects.WEAKNESS;
			}
			_backpackEffect = effect;
		}
		return effect;
	}

	/** Clears cached values and re-reads the mob lists when a config (re)loads. */
	public static void onConfigChanged(ModConfigEvent event) {
		if (!WearableBackpacks.MOD_ID.equals(event.getConfig().getModId())) return;
		_backpackSize   = null;
		_backpackEffect = null;
		if (event.getConfig().getSpec() == COMMON_SPEC) EntityListConfig.reload();
	}

}
