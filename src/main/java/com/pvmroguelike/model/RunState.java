package com.pvmroguelike.model;

/**
 * High-level phases of a roguelike run.
 */
public enum RunState
{
	/** No run in progress. Loadout preview is live. */
	IDLE,
	/** Between stages: the player picks one of two StageTasks. Timer is paused. */
	CHOOSING_PATH,
	/** A stage is active: timer is running, progress and peak loadout are tracked. */
	IN_STAGE,
	/** Stage cleared: the player drafts 1 of 3 cards. Timer is paused. */
	DRAFTING,
	/** Run ended (timeout, death, curse violation or abandoned). */
	GAME_OVER;

	/** True for any state that belongs to a live run. */
	public boolean isRunActive()
	{
		return this == CHOOSING_PATH || this == IN_STAGE || this == DRAFTING;
	}
}
