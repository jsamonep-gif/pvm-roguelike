package com.pvmroguelike;

import com.pvmroguelike.model.LoadoutTier;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.Item;
import net.runelite.api.ItemComposition;
import net.runelite.api.ItemContainer;
import net.runelite.api.gameval.InventoryID;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.game.ItemManager;

/**
 * Values the player's loadout (equipment + non-consumable inventory) and tracks the run's peak.
 *
 * All {@link #recalculate()} calls MUST happen on the client thread (ItemComposition lookups).
 * Getters are safe from any thread.
 */
@Slf4j
@Singleton
public class LoadoutEvaluator
{
	/** Item container ids. */
	public static final int INVENTORY_CONTAINER_ID = InventoryID.INV;
	public static final int EQUIPMENT_CONTAINER_ID = InventoryID.WORN;


	/** Charged teleport jewellery / potions, e.g. "Ring of dueling(8)", "Prayer potion(4)". */
	private static final Pattern CHARGED_SUFFIX = Pattern.compile(".*\\(\\d+\\)$");

	/**
	 * Hardcoded GP "effort value" for high-impact untradeables (otherwise valued at 0).
	 * IDs use RuneLite's gameval ItemID names (Jagex's internal names, so some look unusual).
	 * {@link #UNTRADEABLE_NAME_OVERRIDES} is a name-based safety net for variants / ID drift.
	 */
	public static final Map<Integer, Long> UNTRADEABLE_OVERRIDES;

	/** Name-prefix fallback (lower-case). Checked only if the ID isn't in {@link #UNTRADEABLE_OVERRIDES}. */
	private static final Map<String, Long> UNTRADEABLE_NAME_OVERRIDES;

	/**
	 * Untradeable crystal gear priced from the tradeable seeds it is made from, keyed by lower-case name
	 * prefix (covers clan-coloured and inactive variants): {seed item ID, seeds used}.
	 */
	private static final Map<String, int[]> SEED_RECIPES;

	static
	{
		Map<String, int[]> s = new LinkedHashMap<>();
		s.put("bow of faerdhinen", new int[]{ItemID.PRIF_WEAPON_SEED_ENHANCED, 1});
		s.put("blade of saeldor", new int[]{ItemID.PRIF_WEAPON_SEED_ENHANCED, 1});
		s.put("crystal helm", new int[]{ItemID.PRIF_ARMOUR_SEED, 1});
		s.put("crystal body", new int[]{ItemID.PRIF_ARMOUR_SEED, 3});
		s.put("crystal legs", new int[]{ItemID.PRIF_ARMOUR_SEED, 2});
		SEED_RECIPES = Collections.unmodifiableMap(s);

		Map<Integer, Long> m = new HashMap<>();
		// Capes
		m.put(ItemID.TZHAAR_CAPE_FIRE, 750_000L);       // Fire cape
		m.put(ItemID.INFERNAL_CAPE, 25_000_000L);   // Infernal cape
		m.put(ItemID.MA2_SARADOMIN_CAPE, 1_000_000L);    // Imbued saradomin cape
		m.put(ItemID.MA2_GUTHIX_CAPE, 1_000_000L);    // Imbued guthix cape
		m.put(ItemID.MA2_ZAMORAK_CAPE, 1_000_000L);    // Imbued zamorak cape
		m.put(ItemID.ANMA_50_REWARD, 200_000L);      // Ava's accumulator
		m.put(ItemID.AVAS_ASSEMBLER, 2_000_000L);    // Ava's assembler
		// Body / hands
		m.put(ItemID.BARBASSAULT_PENANCE_FIGHTER_TORSO, 1_500_000L);    // Fighter torso
		m.put(ItemID.HUNDRED_GAUNTLETS_LEVEL_10, 1_000_000L);     // Barrows gloves
		// Defenders
		m.put(ItemID.RUNE_PARRYINGDAGGER, 50_000L);        // Rune defender
		m.put(ItemID.DRAGON_PARRYINGDAGGER, 2_000_000L);    // Dragon defender
		m.put(ItemID.INFERNAL_DEFENDER, 20_000_000L);   // Avernic defender
		// Void
		m.put(ItemID.PEST_VOID_KNIGHT_TOP, 500_000L);       // Void knight top
		m.put(ItemID.PEST_VOID_KNIGHT_ROBES, 500_000L);       // Void knight robe
		m.put(ItemID.PEST_VOID_KNIGHT_GLOVES, 300_000L);       // Void knight gloves
		m.put(ItemID.GAME_PEST_MAGE_HELM, 500_000L);      // Void mage helm
		m.put(ItemID.GAME_PEST_ARCHER_HELM, 500_000L);      // Void ranger helm
		m.put(ItemID.GAME_PEST_MELEE_HELM, 500_000L);      // Void melee helm
		m.put(ItemID.ELITE_VOID_KNIGHT_TOP, 750_000L);      // Elite void top
		m.put(ItemID.ELITE_VOID_KNIGHT_ROBES, 750_000L);      // Elite void robe
		// Crystal / Bowfa: fallbacks only; normally priced live from seeds (SEED_RECIPES)
		m.put(ItemID.CRYSTAL_HELMET, 3_000_000L);    // Crystal helm
		m.put(ItemID.CRYSTAL_CHESTPLATE, 9_000_000L);    // Crystal body
		m.put(ItemID.CRYSTAL_PLATELEGS, 6_000_000L);    // Crystal legs
		m.put(ItemID.BOW_OF_FAERDHINEN, 30_000_000L);   // Bow of faerdhinen
		m.put(ItemID.BOW_OF_FAERDHINEN_INFINITE, 30_000_000L);   // Bow of faerdhinen (c)
		UNTRADEABLE_OVERRIDES = Collections.unmodifiableMap(m);

		Map<String, Long> n = new LinkedHashMap<>();
		n.put("infernal cape", 25_000_000L);
		n.put("fire cape", 750_000L);
		n.put("imbued saradomin cape", 1_000_000L);
		n.put("imbued guthix cape", 1_000_000L);
		n.put("imbued zamorak cape", 1_000_000L);
		n.put("ava's assembler", 2_000_000L);
		n.put("ava's accumulator", 200_000L);
		n.put("fighter torso", 1_500_000L);
		n.put("barrows gloves", 1_000_000L);
		n.put("avernic defender", 20_000_000L);
		n.put("dragon defender", 2_000_000L);
		n.put("rune defender", 50_000L);
		n.put("elite void", 750_000L);
		n.put("void knight gloves", 300_000L);
		n.put("void knight", 500_000L);
		n.put("void mage helm", 500_000L);
		n.put("void ranger helm", 500_000L);
		n.put("void melee helm", 500_000L);
		n.put("crystal helm", 3_000_000L);
		n.put("crystal body", 9_000_000L);
		n.put("crystal legs", 6_000_000L);
		n.put("bow of faerdhinen", 30_000_000L);
		UNTRADEABLE_NAME_OVERRIDES = Collections.unmodifiableMap(n);
	}

	private final Client client;
	private final ItemManager itemManager;
	private final RoguelikeConfig config;

	/** Raw value (no card modifiers) and the same minus the most valuable worn item (for Heirloom). */
	private volatile long currentRaw;
	private volatile long currentRawNoTop;
	/** Run peaks of the two raw values. Card modifiers are applied on read, so a boon helps even after a peak. */
	private volatile long peakRaw;
	private volatile long peakRawNoTop;
	private volatile int inventoryItemCount;

	// Card modifiers (set by RunManager)
	private volatile long gearAllowance;
	private volatile boolean heirloom;
	private volatile boolean silverSpoon;
	private volatile double valueFactor = 1.0;
	/** Set by RunManager from the run's rules (ranked runs force gear-only). Null = use the config setting. */
	private volatile Boolean forceGearOnly;

	@Inject
	public LoadoutEvaluator(Client client, ItemManager itemManager, RoguelikeConfig config)
	{
		this.client = client;
		this.itemManager = itemManager;
		this.config = config;
	}

	/**
	 * Re-sum equipment + inventory. Client thread only.
	 *
	 * @return the new current value
	 */
	public long recalculate()
	{
		long total = 0;

		long topWorn = 0;
		ItemContainer equipment = client.getItemContainer(EQUIPMENT_CONTAINER_ID);
		if (equipment != null)
		{
			for (Item item : equipment.getItems())
			{
				long v = valueOf(item, false);
				total += v;
				topWorn = Math.max(topWorn, v);
			}
		}

		ItemContainer inventory = client.getItemContainer(INVENTORY_CONTAINER_ID);
		int slots = 0;
		if (inventory != null)
		{
			for (Item item : inventory.getItems())
			{
				total += valueOf(item, true);
				if (item.getId() > 0)
				{
					slots++;
				}
			}
		}
		inventoryItemCount = slots;

		currentRaw = total;
		currentRawNoTop = total - topWorn;
		return getCurrentValue();
	}

	/** Occupied inventory slots as of the last {@link #recalculate()}. Safe from any thread. */
	public int getInventoryItemCount()
	{
		return inventoryItemCount;
	}

	/** True if the inventory holds anything with an "Eat" option. Client thread only. */
	public boolean hasFoodInInventory()
	{
		ItemContainer inventory = client.getItemContainer(INVENTORY_CONTAINER_ID);
		if (inventory == null)
		{
			return false;
		}
		for (Item item : inventory.getItems())
		{
			if (item.getId() <= 0)
			{
				continue;
			}
			String[] actions = itemManager.getItemComposition(item.getId()).getInventoryActions();
			if (actions != null)
			{
				for (String a : actions)
				{
					if ("eat".equalsIgnoreCase(a))
					{
						return true;
					}
				}
			}
		}
		return false;
	}

	/** Apply the run's card modifiers. Pass (0, false, false, 1.0) to clear. */
	public void setModifiers(long allowance, boolean heirloom, boolean silverSpoon, double valueFactor)
	{
		this.gearAllowance = allowance;
		this.heirloom = heirloom;
		this.silverSpoon = silverSpoon;
		this.valueFactor = valueFactor;
	}

	private long adjust(long raw, long rawNoTop)
	{
		long base = heirloom ? rawNoTop : raw;
		return Math.max(0, Math.round(base * valueFactor) - gearAllowance);
	}

	private LoadoutTier tierFor(long value)
	{
		LoadoutTier tier = LoadoutTier.forValue(value);
		if (silverSpoon && tier.ordinal() > 0)
		{
			tier = LoadoutTier.values()[tier.ordinal() - 1];
		}
		return tier;
	}

	/** Override the "Inventory: gear only" setting for the current run, or null to follow the config. */
	public void setForceGearOnly(Boolean gearOnly)
	{
		this.forceGearOnly = gearOnly;
	}

	private boolean gearOnly()
	{
		Boolean forced = forceGearOnly;
		return forced != null ? forced : config.inventoryGearOnly();
	}

	/** Raise the peak if the current value exceeds it. Call only while IN_STAGE. */
	public void capturePeak()
	{
		peakRaw = Math.max(peakRaw, currentRaw);
		peakRawNoTop = Math.max(peakRawNoTop, currentRawNoTop);
	}

	/** Start a new run: the peak begins at zero and is captured from the first IN_STAGE update. */
	public void resetPeak()
	{
		peakRaw = 0;
		peakRawNoTop = 0;
	}

	/** Current loadout value after card modifiers. */
	public long getCurrentValue()
	{
		return adjust(currentRaw, currentRawNoTop);
	}

	/** Run peak after card modifiers. */
	public long getPeakValue()
	{
		return adjust(peakRaw, peakRawNoTop);
	}

	public LoadoutTier getCurrentTier()
	{
		return tierFor(getCurrentValue());
	}

	public LoadoutTier getPeakTier()
	{
		return tierFor(getPeakValue());
	}

	// ------------------------------------------------------------------ internals

	private long valueOf(Item item, boolean fromInventory)
	{
		int rawId = item.getId();
		int qty = item.getQuantity();
		if (rawId <= 0 || qty <= 0 || rawId == ItemID.COINS || rawId == ItemID.PLATINUM)
		{
			return 0;
		}

		ItemComposition comp = itemManager.getItemComposition(rawId);
		if (comp.getPlaceholderTemplateId() != -1)
		{
			return 0;
		}

		if (fromInventory)
		{
			// Noted items are loot/supplies, not gear.
			if (comp.getNote() != -1)
			{
				return 0;
			}
			if (isConsumable(comp))
			{
				return 0;
			}
			if (gearOnly() && !isEquipable(comp) && !hasOverride(rawId, comp.getName()))
			{
				return 0;
			}
		}

		int id = itemManager.canonicalize(rawId);
		long unit = seedValue(comp.getName());
		if (unit <= 0)
		{
			unit = overrideValue(id, comp.getName());
		}
		if (unit < 0)
		{
			unit = itemManager.getItemPrice(id);
		}
		return unit * (long) qty;
	}

	/** Food, potions, runes, teleport tabs/scrolls and charged teleport jewellery. */
	static boolean isConsumable(ItemComposition comp)
	{
		String name = comp.getName() == null ? "" : comp.getName().toLowerCase(Locale.ROOT);
		String[] actions = comp.getInventoryActions();

		boolean rub = false;
		if (actions != null)
		{
			for (String a : actions)
			{
				if (a == null)
				{
					continue;
				}
				switch (a.toLowerCase(Locale.ROOT))
				{
					case "eat":
					case "drink":
					case "break": // teleport tablets
						return true;
					case "rub":
						rub = true;
						break;
					default:
						break;
				}
			}
		}

		if (name.endsWith(" rune"))
		{
			return true;
		}
		if (name.contains("teleport"))
		{
			return true;
		}
		// Charged jewellery used for teleports: Ring of dueling(8), Games necklace(8), Amulet of glory(4)...
		return rub && CHARGED_SUFFIX.matcher(name).matches();
	}

	private static boolean isEquipable(ItemComposition comp)
	{
		String[] actions = comp.getInventoryActions();
		if (actions == null)
		{
			return false;
		}
		for (String a : actions)
		{
			if (a == null)
			{
				continue;
			}
			String l = a.toLowerCase(Locale.ROOT);
			if (l.equals("wear") || l.equals("wield") || l.equals("equip"))
			{
				return true;
			}
		}
		return false;
	}

	private static boolean hasOverride(int id, String name)
	{
		return overrideValue(id, name) >= 0;
	}

	/**
	 * Live value of untradeable crystal gear, from the GE price of the tradeable seeds it is made from.
	 * Returns 0 if the item isn't seed-made or the price isn't known (the fixed override is used instead).
	 */
	private long seedValue(String name)
	{
		if (name == null)
		{
			return 0;
		}
		String lower = name.toLowerCase(Locale.ROOT);
		for (Map.Entry<String, int[]> e : SEED_RECIPES.entrySet())
		{
			if (lower.startsWith(e.getKey()))
			{
				int[] recipe = e.getValue();
				return (long) itemManager.getItemPrice(recipe[0]) * recipe[1];
			}
		}
		return 0;
	}

	/** @return override GP value, or -1 if none applies. */
	private static long overrideValue(int id, String name)
	{
		Long byId = UNTRADEABLE_OVERRIDES.get(id);
		if (byId != null)
		{
			return byId;
		}
		if (name != null)
		{
			String lower = name.toLowerCase(Locale.ROOT);
			for (Map.Entry<String, Long> e : UNTRADEABLE_NAME_OVERRIDES.entrySet())
			{
				if (lower.startsWith(e.getKey()))
				{
					return e.getValue();
				}
			}
		}
		return -1;
	}
}
