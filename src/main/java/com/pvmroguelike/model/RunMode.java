package com.pvmroguelike.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * How a run is played. Expedition is bankless: pack before Stage 1, then no banking, trading or resting.
 * Each mode has its own personal bests and leaderboard seeds.
 */
@Getter
@RequiredArgsConstructor
public enum RunMode
{
	STANDARD("Standard", 0.0, false),
	EXPEDITION("Expedition", 0.5, true);

	private final String displayName;
	/** Added to every stage's score multiplier. */
	private final double multiplierBonus;
	/** Still being tested; shown as "(beta)" in the settings. */
	private final boolean beta;

	/** Shown in the settings dropdown. */
	@Override
	public String toString()
	{
		return beta ? displayName + " (beta)" : displayName;
	}
}
