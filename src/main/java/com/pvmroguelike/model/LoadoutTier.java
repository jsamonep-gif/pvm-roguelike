package com.pvmroguelike.model;

import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Underdog multiplier tiers based on Peak Loadout Value. Ordered cheapest first.
 */
@Getter
@RequiredArgsConstructor
public enum LoadoutTier
{
	RAG_SETUP("Rag Setup", 2.0, 0L, new Color(80, 220, 120)),
	BUDGET("Budget", 1.6, 500_000L, new Color(120, 190, 255)),
	MID_GAME("Mid-Game", 1.35, 5_000_000L, new Color(255, 200, 80)),
	HIGH_END("High-End", 1.15, 25_000_000L, new Color(230, 140, 255)),
	UNRESTRICTED("Unrestricted", 1.0, 125_000_000L, new Color(200, 200, 200));

	private final String displayName;
	private final double multiplier;
	/** Inclusive lower bound in GP. */
	private final long minValue;
	private final Color color;

	public static LoadoutTier forValue(long gp)
	{
		LoadoutTier[] tiers = values();
		for (int i = tiers.length - 1; i > 0; i--)
		{
			if (gp >= tiers[i].minValue)
			{
				return tiers[i];
			}
		}
		return RAG_SETUP;
	}

	/** e.g. "2.0x Rag Setup", "1.35x Mid-Game". */
	public String badge()
	{
		String mult = String.format("%.2f", multiplier).replaceAll("0$", "");
		return mult + "x " + displayName;
	}
}
