package com.pvmroguelike.achievements;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class AchievementTest
{
	@Test
	public void higherIsBetterTiers()
	{
		assertNull(Achievement.MARATHON.tierFor(24));
		assertEquals(AchievementTier.BRONZE, Achievement.MARATHON.tierFor(25));
		assertEquals(AchievementTier.SILVER, Achievement.MARATHON.tierFor(499));
		assertEquals(AchievementTier.GOLD, Achievement.MARATHON.tierFor(500));
	}

	@Test
	public void lowerIsBetterTiers()
	{
		// Photo Finish: under 10s / 5s / 2s left.
		assertNull(Achievement.PHOTO_FINISH.tierFor(10));
		assertEquals(AchievementTier.BRONZE, Achievement.PHOTO_FINISH.tierFor(9));
		assertEquals(AchievementTier.SILVER, Achievement.PHOTO_FINISH.tierFor(4));
		assertEquals(AchievementTier.GOLD, Achievement.PHOTO_FINISH.tierFor(0));
		assertEquals("under 10s", Achievement.PHOTO_FINISH.formatThreshold(9));

		// Budget King: under 25M / 5M / 500K.
		assertNull(Achievement.BUDGET_KING.tierFor(25_000_000));
		assertEquals(AchievementTier.SILVER, Achievement.BUDGET_KING.tierFor(1_000_000));
		assertEquals(AchievementTier.GOLD, Achievement.BUDGET_KING.tierFor(499_999));
	}

	@Test
	public void tieredAchievementsHaveThreeOrderedThresholds()
	{
		Set<String> names = new HashSet<>();
		for (Achievement a : Achievement.values())
		{
			assertTrue("Duplicate name " + a.getDisplayName(), names.add(a.getDisplayName()));
			long[] t = a.getThresholds();
			if (a.isOneOff())
			{
				continue;
			}
			assertEquals(a.name(), 3, t.length);
			for (int i = 1; i < t.length; i++)
			{
				assertTrue(a.name() + " thresholds out of order",
					a.isLowerIsBetter() ? t[i] < t[i - 1] : t[i] > t[i - 1]);
			}
		}
		assertEquals(39, Achievement.values().length);
		assertEquals(AchievementTier.SILVER, Achievement.SURVIVALIST.tierFor(5));
		assertTrue(Achievement.LIGHT_PACKER.isOneOff() && Achievement.TRAILBLAZER.isOneOff());
	}

	@Test
	public void weekStreaks()
	{
		assertEquals(0, AchievementManager.longestWeekStreak(new HashSet<>()));
		assertEquals(3, AchievementManager.longestWeekStreak(
			Arrays.asList("2026-W48", "2026-W49", "2026-W50", "2026-W52")));
		// Across a year boundary (2026 has 53 ISO weeks).
		assertEquals(3, AchievementManager.longestWeekStreak(Arrays.asList("2026-W52", "2026-W53", "2027-W01")));
	}
}
