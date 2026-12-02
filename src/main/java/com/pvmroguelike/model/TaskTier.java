package com.pvmroguelike.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Stage tiers: tougher tasks unlock as the run goes deeper.
 *
 * Fixed constants (not config) so a future ranked mode has one published ruleset.
 */
@Getter
@RequiredArgsConstructor
public enum TaskTier
{
	EARLY("Early", 1),
	MID("Mid", 4),
	LATE("Late", 8);

	private final String displayName;
	/** First stage at which tasks of this tier can be offered. */
	private final int unlockStage;

	public boolean isUnlockedAt(int stage)
	{
		return stage >= unlockStage;
	}
}
