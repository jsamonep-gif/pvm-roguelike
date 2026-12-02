package com.pvmroguelike.model;

import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Underdog multiplier tiers based on Peak Loadout Value.
 */
@Getter
@RequiredArgsConstructor
public enum LoadoutTier
{
	RAG_SETUP("Rag Setup", 2.0, 0L, new Color(80, 220, 120)),
	BUDGET("Budget", 1.5, 500_000L, new Color(120, 190, 255)),
	MID_GAME("Mid-Game", 1.2, 5_000_000L, new Color(255, 200, 80)),
	UNRESTRICTED("Unrestricted", 1.0, 50_000_000L, new Color(200, 200, 200));

	private final String displayName;
	private final double multiplier;
	/** Inclusive lower bound in GP. */
	private final long minValue;
	private final Color color;

	public static LoadoutTier forValue(long gp)
	{
		if (gp >= UNRESTRICTED.minValue)
		{
			return UNRESTRICTED;
		}
		if (gp >= MID_GAME.minValue)
		{
			return MID_GAME;
		}
		if (gp >= BUDGET.minValue)
		{
			return BUDGET;
		}
		return RAG_SETUP;
	}

	/** e.g. "2.0x Rag Setup". */
	public String badge()
	{
		return String.format("%.1fx %s", multiplier, displayName);
	}
}
