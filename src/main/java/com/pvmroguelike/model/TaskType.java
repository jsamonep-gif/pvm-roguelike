package com.pvmroguelike.model;

public enum TaskType
{
	/** Kill N of the listed NPC names. */
	KILL_COUNT,
	/** Deal N total damage to valid targets (any NPC if no names listed). */
	DAMAGE_DEALT,
	/** Receive N GP of GE-valued NPC drops. */
	LOOT_VALUE
}
