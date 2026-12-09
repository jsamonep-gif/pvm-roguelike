package com.pvmroguelike.model;

import java.util.Collection;
import lombok.Getter;

/**
 * Draftable Boons and Curses. Rarity variants of one card share a {@link CardEffect} with a different value.
 *
 * Effects are applied by {@link com.pvmroguelike.RunManager#pickCard(int)} and enforced by the plugin's
 * event handlers. Constant names are stored nowhere, but keep them stable anyway.
 */
@Getter
public enum Card
{
	// ---------- Boons ----------
	CHRONO_SHARD_C("Chrono Shard", CardRarity.COMMON, CardEffect.CHRONO, 30, true, 0,
		"+30s on all future stage timers."),
	CHRONO_SHARD_R("Chrono Shard", CardRarity.RARE, CardEffect.CHRONO, 60, true, 0,
		"+60s on all future stage timers."),
	CHRONO_SHARD_L("Chrono Shard", CardRarity.LEGENDARY, CardEffect.CHRONO, 120, true, 0,
		"+2:00 on all future stage timers."),

	HAND_ME_DOWNS_C("Hand-me-downs", CardRarity.COMMON, CardEffect.GEAR_ALLOWANCE, 2_000_000, true, 0,
		"The first 2M of your loadout value doesn't count. Stacks."),
	HAND_ME_DOWNS_R("Hand-me-downs", CardRarity.RARE, CardEffect.GEAR_ALLOWANCE, 5_000_000, true, 0,
		"The first 5M of your loadout value doesn't count. Stacks."),
	HAND_ME_DOWNS_L("Hand-me-downs", CardRarity.LEGENDARY, CardEffect.GEAR_ALLOWANCE, 15_000_000, true, 0,
		"The first 15M of your loadout value doesn't count. Stacks."),

	HEAD_START_C("Head Start", CardRarity.COMMON, CardEffect.HEAD_START, 0.15, true, 0,
		"Your next task starts 15% done."),
	HEAD_START_R("Head Start", CardRarity.RARE, CardEffect.HEAD_START, 0.25, true, 0,
		"Your next task starts 25% done."),
	HEAD_START_L("Head Start", CardRarity.LEGENDARY, CardEffect.HEAD_START, 0.50, true, 0,
		"Your next task starts 50% done."),

	TREASURE_SENSE_C("Treasure Sense", CardRarity.COMMON, CardEffect.LOOT_BOOST, 1.15, false, 0,
		"Loot tasks count drops at 115% value."),
	TREASURE_SENSE_R("Treasure Sense", CardRarity.RARE, CardEffect.LOOT_BOOST, 1.25, false, 0,
		"Loot tasks count drops at 125% value."),
	TREASURE_SENSE_L("Treasure Sense", CardRarity.LEGENDARY, CardEffect.LOOT_BOOST, 1.5, false, 0,
		"Loot tasks count drops at 150% value."),

	OVERKILL_C("Overkill", CardRarity.COMMON, CardEffect.DAMAGE_BOOST, 1.15, false, 0,
		"Damage tasks count 115% of your damage."),
	OVERKILL_R("Overkill", CardRarity.RARE, CardEffect.DAMAGE_BOOST, 1.25, false, 0,
		"Damage tasks count 125% of your damage."),
	OVERKILL_L("Overkill", CardRarity.LEGENDARY, CardEffect.DAMAGE_BOOST, 1.5, false, 0,
		"Damage tasks count 150% of your damage."),

	TASK_REROLL_C("Task Reroll", CardRarity.COMMON, CardEffect.REROLL, 1, true, 0,
		"+1 reroll token to refresh your path choices."),
	TASK_REROLL_R("Task Reroll", CardRarity.RARE, CardEffect.REROLL, 2, true, 0,
		"+2 reroll tokens to refresh your path choices."),
	TASK_REROLL_L("Task Reroll", CardRarity.LEGENDARY, CardEffect.REROLL, 3, true, 0,
		"+3 reroll tokens to refresh your path choices."),

	BLOODLUST("Bloodlust", CardRarity.RARE, CardEffect.BLOODLUST, 0.5, false, 0,
		"On kill tasks, kills of other monsters count as half a kill."),
	SECOND_WIND("Second Wind", CardRarity.LEGENDARY, CardEffect.SECOND_WIND, 1, true, 0,
		"Survive 1 death during a stage without ending the run."),
	HEIRLOOM("Heirloom", CardRarity.LEGENDARY, CardEffect.HEIRLOOM, 1, false, 0,
		"Your most valuable worn item doesn't count toward your loadout."),
	SILVER_SPOON("Silver Spoon", CardRarity.LEGENDARY, CardEffect.SILVER_SPOON, 1, false, 0,
		"Your gear multiplier counts as one tier cheaper."),

	// ---------- Curses (rarer = harsher, pays more) ----------
	GLASS_CANNON("Glass Cannon", CardRarity.COMMON, CardEffect.GLASS_CANNON, 90, false, 0.3,
		"+0.3x score. All future stage timers are 90s shorter."),
	CURSED_GOLD("Cursed Gold", CardRarity.COMMON, CardEffect.CURSED_GOLD, 1.5, false, 0.3,
		"+0.3x score. Your loadout counts at 150% of its value."),
	IRON_DISCIPLINE("Iron Discipline", CardRarity.RARE, CardEffect.IRON_DISCIPLINE, 1, false, 0.4,
		"+0.4x score. Opening a bank ends the run."),
	FASTING("Fasting", CardRarity.RARE, CardEffect.FASTING, 1, false, 0.4,
		"+0.4x score. Eating food ends the run. Potions are allowed."),
	STYLE_LOCK("Style Lock", CardRarity.RARE, CardEffect.STYLE_LOCK, 1, false, 0.4,
		"+0.4x score. One combat style (shown when drafted) is banned. Gaining its combat XP ends the run."),
	NO_OVERHEADS("No Overheads", CardRarity.RARE, CardEffect.NO_OVERHEADS, 1, false, 0.5,
		"+0.5x score. Activating Protect from Magic/Missiles/Melee ends the run."),
	FAITHLESS("Faithless", CardRarity.LEGENDARY, CardEffect.FAITHLESS, 1, false, 0.6,
		"+0.6x score. Activating any prayer ends the run."),
	ONE_STYLE("One Style", CardRarity.LEGENDARY, CardEffect.ONE_STYLE, 1, false, 0.8,
		"+0.8x score. Only one combat style (shown when drafted) is allowed."),

	// ---------- Expedition only (appended so Standard draws stay identical) ----------
	SCAVENGER("Scavenger", CardRarity.COMMON, CardEffect.SCAVENGER, 2.0, true, 0,
		"Your next loot task counts drops at double value.", RunMode.EXPEDITION),
	PATHFINDER("Pathfinder", CardRarity.RARE, CardEffect.PATHFINDER, 60, true, 0,
		"+1:00 travel allowance on every future stage. Stacks.", RunMode.EXPEDITION),
	SANCTUARY("Sanctuary", CardRarity.RARE, CardEffect.SANCTUARY, 1, true, 0,
		"Use a restoration pool once without ending the run.", RunMode.EXPEDITION),
	SUPPLY_CACHE("Supply Cache", CardRarity.RARE, CardEffect.SUPPLY_CACHE, 1, true, 0,
		"Open a bank once without ending the run.", RunMode.EXPEDITION),
	RATIONING("Rationing", CardRarity.COMMON, CardEffect.RATIONING, 10, false, 0.2,
		"+0.2x score. Future timers +1:00, but each food you eat takes 10s off the clock.", RunMode.EXPEDITION),
	LOST("Lost", CardRarity.COMMON, CardEffect.LOST, 1, false, 0.3,
		"+0.3x score. You lose your travel allowance.", RunMode.EXPEDITION);

	private final String displayName;
	private final CardRarity rarity;
	private final CardEffect effect;
	private final double value;
	/** Can be drafted more than once (effects add up). Non-stackable cards can still be upgraded to a rarer variant. */
	private final boolean stackable;
	/** Permanent additive score multiplier bonus granted on pick. */
	private final double multiplierBonus;
	private final String description;
	/** Only offered in this mode, or in every mode if null. */
	private final RunMode onlyMode;

	Card(String displayName, CardRarity rarity, CardEffect effect, double value, boolean stackable,
		double multiplierBonus, String description)
	{
		this(displayName, rarity, effect, value, stackable, multiplierBonus, description, null);
	}

	Card(String displayName, CardRarity rarity, CardEffect effect, double value, boolean stackable,
		double multiplierBonus, String description, RunMode onlyMode)
	{
		this.onlyMode = onlyMode;
		this.displayName = displayName;
		this.rarity = rarity;
		this.effect = effect;
		this.value = value;
		this.stackable = stackable;
		this.multiplierBonus = multiplierBonus;
		this.description = description;
	}

	/** Whether this card can be offered in a run of the given mode. */
	public boolean isAvailableIn(RunMode mode)
	{
		if (onlyMode != null)
		{
			return onlyMode == mode;
		}
		// Banking already ends an Expedition, so Iron Discipline would be free points.
		return !(effect == CardEffect.IRON_DISCIPLINE && mode == RunMode.EXPEDITION);
	}

	public CardType getType()
	{
		return multiplierBonus > 0 ? CardType.CURSE : CardType.BOON;
	}

	public boolean isCurse()
	{
		return getType() == CardType.CURSE;
	}

	/** Cards in the same group can't be owned together (e.g. the two prayer curses). */
	public String getExclusiveGroup()
	{
		switch (effect)
		{
			case NO_OVERHEADS:
			case FAITHLESS:
				return "prayer";
			case STYLE_LOCK:
			case ONE_STYLE:
				return "style";
			case FASTING:
			case RATIONING:
				return "food";
			case PATHFINDER:
			case LOST:
				return "travel";
			default:
				return null;
		}
	}

	/** e.g. "Chrono Shard (Rare)". */
	public String getFullName()
	{
		return displayName + " (" + rarity.getDisplayName() + ")";
	}

	/** Whether this card may be offered to someone who already owns {@code owned}. */
	public boolean isDraftable(Collection<Card> owned)
	{
		String group = getExclusiveGroup();
		for (Card o : owned)
		{
			if (!stackable && o.effect == effect && o.value >= value)
			{
				return false; // already own this or a stronger version
			}
			if (group != null && o.effect != effect && group.equals(o.getExclusiveGroup()))
			{
				return false;
			}
		}
		return true;
	}
}
