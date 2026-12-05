package com.pvmroguelike.achievements;

import java.awt.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AchievementTier
{
	BRONZE("Bronze", new Color(205, 127, 50)),
	SILVER("Silver", new Color(200, 200, 210)),
	GOLD("Gold", new Color(255, 205, 60));

	private final String displayName;
	private final Color color;
}
