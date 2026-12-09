package com.pvmroguelike.data;

import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.StageTask;
import com.pvmroguelike.model.TaskRisk;
import com.pvmroguelike.model.TaskTier;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TaskPoolTest
{
	@Test
	public void idsAreUnique()
	{
		Set<String> seen = new HashSet<>();
		for (StageTask t : TaskPool.allTemplates())
		{
			assertTrue("Duplicate task ID: " + t.getId(), seen.add(t.getId()));
		}
	}

	@Test
	public void everyTierHasSafeAndRisky()
	{
		for (Bracket b : Bracket.values())
		{
			for (TaskTier tier : TaskTier.values())
			{
				List<StageTask> tasks = TaskPool.templatesFor(b);
				boolean safe = tasks.stream().anyMatch(t -> t.getTier() == tier && t.getRisk() == TaskRisk.SAFE);
				boolean risky = tasks.stream().anyMatch(t -> t.getTier() == tier && t.getRisk() == TaskRisk.RISKY);
				assertTrue(b + " " + tier + " has no SAFE task", safe);
				assertTrue(b + " " + tier + " has no RISKY task", risky);
			}
		}
	}

	@Test
	public void rankedListHasSafeAndRiskyInEveryTier()
	{
		for (Bracket b : Bracket.values())
		{
			if (b == Bracket.PRACTICE)
			{
				continue;
			}
			for (TaskTier tier : TaskTier.values())
			{
				List<StageTask> tasks = TaskPool.templatesFor(b);
				assertTrue(b + " " + tier + " has no ranked SAFE task", tasks.stream().anyMatch(t ->
					t.getTier() == tier && t.getRisk() == TaskRisk.SAFE && t.isRankedEligible()));
				assertTrue(b + " " + tier + " has no ranked RISKY task", tasks.stream().anyMatch(t ->
					t.getTier() == tier && t.getRisk() == TaskRisk.RISKY && t.isRankedEligible()));
			}
		}
	}

	@Test
	public void grandmasterLeaderboardIncludesQuestBosses()
	{
		List<String> ranked = TaskPool.templatesFor(Bracket.GRANDMASTER).stream()
			.filter(StageTask::isRankedEligible).map(StageTask::getId).collect(java.util.stream.Collectors.toList());
		assertTrue(ranked.containsAll(java.util.Arrays.asList("GM_E_ZULRAH", "GM_E_VORKATH", "GM_M_MUSPAH",
			"GM_M_VARDORVIS", "GM_L_DUKE")));
		// Other quests (While Guthix Sleeps) and quests below Grandmaster stay out.
		assertTrue(!ranked.contains("GM_L_TORMENTED"));
		assertTrue(TaskPool.templatesFor(Bracket.VETERAN).stream()
			.noneMatch(t -> t.isRankedEligible() && !t.getRequirements().getQuests().isEmpty()));
	}

	@Test
	public void practiceIsNeverRanked()
	{
		assertTrue(TaskPool.templatesFor(Bracket.PRACTICE).stream().noneMatch(StageTask::isRankedEligible));
	}

	@Test
	public void earlyTierAlwaysHasRequirementFreeSafeAndRisky()
	{
		for (Bracket b : Bracket.values())
		{
			List<StageTask> early = TaskPool.templatesFor(b);
			assertTrue(b + ": no requirement-free early SAFE task", early.stream().anyMatch(t ->
				t.getTier() == TaskTier.EARLY && t.getRisk() == TaskRisk.SAFE && t.getRequirements().isEmpty()));
			assertTrue(b + ": no requirement-free early RISKY task", early.stream().anyMatch(t ->
				t.getTier() == TaskTier.EARLY && t.getRisk() == TaskRisk.RISKY && t.getRequirements().isEmpty()));
		}
	}

	@Test
	public void offersAreSafeRiskyWildcardAndUnlocked()
	{
		Random random = new Random(42);
		for (Bracket b : Bracket.values())
		{
			for (int stage = 1; stage <= 20; stage++)
			{
				// Worst case: a player who meets no requirements at all.
				List<StageTask> offer = TaskPool.generateChoices(b, stage, random, Collections.emptySet(),
					t -> t.getRequirements().isEmpty());
				assertEquals(TaskPool.CHOICE_COUNT, offer.size());
				assertEquals(offer.size(), offer.stream().map(StageTask::getId).distinct().count());
				assertEquals(TaskRisk.SAFE, offer.get(0).getRisk());
				assertEquals(TaskRisk.RISKY, offer.get(1).getRisk());
				for (StageTask t : offer)
				{
					assertTrue(t.getId() + " offered before unlock on stage " + stage, t.getTier().isUnlockedAt(stage));
					assertTrue(t.getRequirements().isEmpty());
				}
			}
		}
	}

	@Test
	public void growthCountsFromUnlockStage()
	{
		StageTask late = TaskPool.templatesFor(Bracket.VETERAN).stream()
			.filter(t -> t.getTier() == TaskTier.LATE).findFirst().orElseThrow(AssertionError::new);
		assertEquals(late.getBaseTarget(), late.scaledFor(8).getTarget());
		assertTrue(late.scaledFor(12).getTarget() > late.getBaseTarget());
	}

	@Test
	public void riskyLeansToNewestTier()
	{
		Random random = new Random(7);
		int late = 0;
		int draws = 2000;
		for (int i = 0; i < draws; i++)
		{
			StageTask risky = TaskPool.generateChoices(Bracket.GRANDMASTER, 8, random, Collections.emptySet(),
				t -> true).get(1);
			if (risky.getTier() == TaskTier.LATE)
			{
				late++;
			}
		}
		assertTrue("Late risky share too low: " + late, late > draws * 0.7);
	}
}
