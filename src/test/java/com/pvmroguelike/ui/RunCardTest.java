package com.pvmroguelike.ui;

import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.LoadoutTier;
import com.pvmroguelike.model.RunMode;
import com.pvmroguelike.model.RunRecord;
import com.pvmroguelike.model.StageResult;
import com.pvmroguelike.model.TaskRisk;
import com.pvmroguelike.model.TaskTier;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.imageio.ImageIO;
import net.runelite.client.ui.FontManager;
import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RunCardTest
{
	@Test
	public void rendersASampleRun() throws Exception
	{
		List<StageResult> stages = new ArrayList<>();
		long[] scores = {420, 560, 500, 780, 900, 1040, 990, 1330, 1480, 1900};
		for (int i = 0; i < scores.length; i++)
		{
			stages.add(new StageResult(i + 1, "VET_X", "Task", i % 3 == 0 ? TaskRisk.RISKY : TaskRisk.SAFE,
				TaskTier.EARLY, 100, 100, 0, LoadoutTier.RAG_SETUP, 0, 2.5, scores[i]));
		}
		RunRecord r = RunRecord.builder()
			.ranked(true).rulesetVersion(3).weekId("2026-W50").seedLabel("7A31C09E")
			.bracket(Bracket.VETERAN).mode(RunMode.EXPEDITION).playerName("Tester")
			.stagesCleared(stages.size()).score(18420).peakLoadoutValue(410_000).peakTier(LoadoutTier.RAG_SETUP)
			.endReason("Time expired on Stage 11.")
			.cards(Arrays.asList("Heirloom (Legendary)", "Sanctuary (Rare)", "Style Lock (Rare) - no Magic",
				"Chrono Shard (Common)", "Glass Cannon (Common)", "Old Card"))
			.stages(stages)
			.build();

		BufferedImage img = RunCard.render(r, false, FontManager.getRunescapeFont(), FontManager.getRunescapeBoldFont());
		assertEquals(880, img.getWidth());
		assertTrue(img.getHeight() > 300 && img.getHeight() < 1200);
		File out = new File("build/run-card-sample.png");
		out.getParentFile().mkdirs();
		ImageIO.write(img, "png", out);

		// An empty run still renders.
		RunRecord empty = RunRecord.builder().ranked(false).seedLabel("00000000").bracket(Bracket.INITIATE)
			.endReason("Run abandoned.").build();
		assertTrue(RunCard.render(empty, true, FontManager.getRunescapeFont(), FontManager.getRunescapeBoldFont())
			.getHeight() > 200);
	}

	@Test
	public void cardLabels()
	{
		assertEquals("Style Lock · no Magic", RunCard.cardText("Style Lock (Rare) - no Magic"));
		assertEquals("Heirloom", RunCard.cardText("Heirloom (Legendary)"));
		assertEquals("Old Card", RunCard.cardText("Old Card"));
	}
}
