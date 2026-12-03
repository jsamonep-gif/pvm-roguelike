package com.pvmroguelike.model;

import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Card rarity. Rarer boons are stronger; rarer curses are harsher and pay more.
 * Draft odds shift toward rarer cards the deeper a run goes.
 */
@Getter
@RequiredArgsConstructor
public enum CardRarity
{
	COMMON("Common", new Color(220, 220, 220)),
	RARE("Rare", new Color(90, 160, 255)),
	LEGENDARY("Legendary", new Color(255, 150, 40));

	private final String displayName;
	private final Color color;

	/**
	 * Roll a rarity for one draft slot after clearing {@code stage}.
	 * Stage 1-3: 70/25/5, Stage 4-7: 55/35/10, Stage 8+: 40/42/18.
	 */
	public static CardRarity roll(double roll, int stage)
	{
		double legendary;
		double rare;
		if (stage >= 8)
		{
			legendary = 0.18;
			rare = 0.42;
		}
		else if (stage >= 4)
		{
			legendary = 0.10;
			rare = 0.35;
		}
		else
		{
			legendary = 0.05;
			rare = 0.25;
		}
		if (roll < legendary)
		{
			return LEGENDARY;
		}
		if (roll < legendary + rare)
		{
			return RARE;
		}
		return COMMON;
	}
}
