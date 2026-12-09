package com.pvmroguelike;

import com.pvmroguelike.model.RunMode;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;
import net.runelite.client.config.Range;
import net.runelite.client.config.Units;

@ConfigGroup(RoguelikeConfig.GROUP)
public interface RoguelikeConfig extends Config
{
	String GROUP = "pvmroguelike";

	@ConfigSection(
		name = "Testing",
		description = "Options for testing the plugin on any account.",
		position = 100,
		closedByDefault = true
	)
	String testingSection = "testing";

	@ConfigSection(
		name = "Run mode",
		description = "Standard, or Expedition: a bankless run.",
		position = 30
	)
	String modeSection = "mode";

	@ConfigItem(
		keyName = "runMode",
		name = "Run mode",
		description = "Expedition (beta): pack your bag before Stage 1, then banking, trading, the Grand Exchange, "
			+ "restoration pools and house storage end the run. Honor rule: don't send house servants to the bank. "
			+ "+0.5x score, a 1:00 travel allowance per stage, 1:00 to choose a path, and its own personal bests "
			+ "and leaderboard seeds. Applies to the next run.",
		position = 31,
		section = modeSection
	)
	default RunMode runMode()
	{
		return RunMode.STANDARD;
	}

	@ConfigSection(
		name = "Leaderboard",
		description = "Leaderboard runs use fixed rules and a shared weekly seed so scores are comparable.",
		position = 40
	)
	String leaderboardSection = "leaderboard";

	@ConfigItem(
		keyName = "rankedRun",
		name = "Leaderboard run",
		description = "Next run uses the fixed leaderboard rules (your timer, prep and loadout settings are ignored), "
			+ "the fixed task list for your bracket and this week's shared seed. Dev tools and bracket override "
			+ "are disabled. Takes effect when you start a run.",
		position = 41,
		section = leaderboardSection
	)
	default boolean rankedRun()
	{
		return false;
	}

	@ConfigSection(
		name = "Prep time",
		description = "Choosing a path is free for a while; overtime is taken off the next stage's timer.",
		position = 50
	)
	String prepSection = "prep";

	enum BracketOverride
	{
		AUTO,
		PRACTICE,
		INITIATE,
		VETERAN,
		GRANDMASTER
	}

	@ConfigItem(
		keyName = "showOverlay",
		name = "Show overlay",
		description = "Show the in-game HUD while a run is active.",
		position = 0
	)
	default boolean showOverlay()
	{
		return true;
	}

	@ConfigItem(
		keyName = "chatAnnouncements",
		name = "Chat announcements",
		description = "Post stage starts, clears and game over to the chatbox.",
		position = 1
	)
	default boolean chatAnnouncements()
	{
		return true;
	}

	@Range(min = 120, max = 1800)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "baseStageSeconds",
		name = "Stage 1 time limit",
		description = "Time limit for Stage 1 before card modifiers.",
		position = 2
	)
	default int baseStageSeconds()
	{
		return 720;
	}

	@Range(min = 0, max = 120)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "secondsLostPerStage",
		name = "Time lost per stage",
		description = "How much shorter each subsequent stage is.",
		position = 3
	)
	default int secondsLostPerStage()
	{
		return 40;
	}

	@Range(min = 30, max = 600)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "minimumStageSeconds",
		name = "Minimum stage time",
		description = "Floor for the scaled stage timer (before card modifiers).",
		position = 4
	)
	default int minimumStageSeconds()
	{
		return 60;
	}

	@ConfigItem(
		keyName = "failOnLogout",
		name = "Fail on logout",
		description = "Logging out mid-stage ends the run (prevents pausing the timer).",
		position = 5
	)
	default boolean failOnLogout()
	{
		return true;
	}

	@ConfigItem(
		keyName = "inventoryGearOnly",
		name = "Inventory: gear only",
		description = "Only count wearable inventory items (gear switches) toward loadout value, "
			+ "so picked-up loot doesn't tank your multiplier.",
		position = 6
	)
	default boolean inventoryGearOnly()
	{
		return true;
	}

	@Range(min = 0, max = 900)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "prepGraceSeconds",
		name = "Free prep time",
		description = "Real-time seconds you can spend choosing a path before prep debt starts.",
		position = 51,
		section = prepSection
	)
	default int prepGraceSeconds()
	{
		return 150;
	}

	@Range(min = 0, max = 200)
	@Units(Units.PERCENT)
	@ConfigItem(
		keyName = "prepPenaltyPercent",
		name = "Debt rate",
		description = "Stage time lost per second of overtime. 50% = 1 minute of overtime costs 30 seconds. 0 disables.",
		position = 52,
		section = prepSection
	)
	default int prepPenaltyPercent()
	{
		return 50;
	}

	@Range(min = 0, max = 600)
	@Units(Units.SECONDS)
	@ConfigItem(
		keyName = "prepPenaltyCapSeconds",
		name = "Max prep debt",
		description = "The most stage time prep debt can take away. 0 disables.",
		position = 53,
		section = prepSection
	)
	default int prepPenaltyCapSeconds()
	{
		return 180;
	}

	@ConfigItem(
		keyName = "autoPickAtCap",
		name = "Auto-pick at max debt",
		description = "When prep debt hits the maximum, the safe task is chosen for you.",
		position = 54,
		section = prepSection
	)
	default boolean autoPickAtCap()
	{
		return true;
	}

	@ConfigItem(
		keyName = "bracketOverride",
		name = "Bracket override",
		description = "AUTO detects from Combat/Slayer. PRACTICE uses chickens, cows, goblins and men "
			+ "so you can test real runs on a low-level account. Applies to the next run you start.",
		position = 101,
		section = testingSection
	)
	default BracketOverride bracketOverride()
	{
		return BracketOverride.AUTO;
	}

	@ConfigItem(
		keyName = "devTools",
		name = "Show dev tools",
		description = "Adds sidebar buttons to complete stages, add progress, cut the timer and simulate deaths.",
		position = 102,
		section = testingSection
	)
	default boolean devTools()
	{
		return false;
	}

	@ConfigItem(
		keyName = "testAchievements",
		name = "Achievements in test runs",
		description = "Practice and dev-tool runs unlock achievements into a separate test list, which you can reset "
			+ "from the sidebar. Your real achievements aren't touched. Applies to the next run you start.",
		position = 103,
		section = testingSection
	)
	default boolean testAchievements()
	{
		return false;
	}
}
