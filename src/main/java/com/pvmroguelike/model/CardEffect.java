package com.pvmroguelike.model;

/** What a card does. Several cards (rarity variants) can share one effect with different strengths. */
public enum CardEffect
{
	// Boons
	CHRONO,          // value = seconds added to future timers
	GEAR_ALLOWANCE,  // value = GP of loadout ignored
	HEAD_START,      // value = fraction of the next task pre-completed
	LOOT_BOOST,      // value = loot multiplier for loot tasks
	DAMAGE_BOOST,    // value = damage multiplier for damage tasks
	REROLL,          // value = reroll tokens
	BLOODLUST,       // off-target kills count half on kill tasks
	SECOND_WIND,     // survive one death
	HEIRLOOM,        // most valuable worn item ignored
	SILVER_SPOON,    // loadout tier counts one cheaper
	// Curses
	GLASS_CANNON,    // value = seconds removed from future timers
	CURSED_GOLD,     // value = loadout value multiplier
	IRON_DISCIPLINE, // banking ends the run
	FASTING,         // eating ends the run
	STYLE_LOCK,      // one combat style banned
	ONE_STYLE,       // only one combat style allowed
	NO_OVERHEADS,    // protection prayers end the run
	FAITHLESS,       // any prayer ends the run
	// Expedition only
	SCAVENGER,       // value = loot multiplier on your next loot task
	PATHFINDER,      // value = extra travel seconds per stage
	SANCTUARY,       // one restoration pool use allowed
	SUPPLY_CACHE,    // one bank visit allowed
	RATIONING,       // value = seconds lost per food eaten; timers +60s
	LOST             // no travel allowance
}
