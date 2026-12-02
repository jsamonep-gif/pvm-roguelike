package com.pvmroguelike.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Draftable Boons and Curses.
 *
 * Effects are applied by {@link com.pvmroguelike.RunManager#pickCard(int)} and enforced by the plugin's
 * event handlers. Non-stackable cards are removed from the draft pool once owned.
 */
@Getter
@RequiredArgsConstructor
public enum Card
{
	// ---------- Boons ----------
	CHRONO_SHARD("Chrono Shard", CardType.BOON, true, 0.0,
		"+60s added to all future stage timers."),
	SECOND_WIND("Second Wind", CardType.BOON, true, 0.0,
		"Survive 1 death during a stage without ending the run."),
	TASK_REROLL("Task Reroll", CardType.BOON, true, 0.0,
		"+1 reroll token to refresh your path choices."),
	TREASURE_SENSE("Treasure Sense", CardType.BOON, false, 0.0,
		"Loot-value tasks count drops at 125% value."),

	// ---------- Curses ----------
	NO_OVERHEADS("No Overheads", CardType.CURSE, false, 0.5,
		"+0.5x score. Activating Protect from Magic/Missiles/Melee ends the run."),
	IRON_DISCIPLINE("Iron Discipline", CardType.CURSE, false, 0.4,
		"+0.4x score. Opening a bank ends the run."),
	GLASS_CANNON("Glass Cannon", CardType.CURSE, false, 0.3,
		"+0.3x score. All future stage timers are 90s shorter.");

	private final String displayName;
	private final CardType type;
	/** Can be drafted more than once. */
	private final boolean stackable;
	/** Permanent additive score multiplier bonus granted on pick. */
	private final double multiplierBonus;
	private final String description;

	public boolean isCurse()
	{
		return type == CardType.CURSE;
	}
}
