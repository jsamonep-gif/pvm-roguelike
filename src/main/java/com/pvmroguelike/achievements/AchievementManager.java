package com.pvmroguelike.achievements;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.pvmroguelike.RoguelikeConfig;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.IsoFields;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/**
 * Achievement progress per account, stored in RuneLite's config. Test runs (Practice bracket or dev tools, with
 * "Achievements in test runs" on) write to a separate save so real progress is never touched.
 *
 * Thread-safe: updates come from the client thread, reads from the Swing panel.
 */
@Slf4j
@Singleton
public class AchievementManager
{
	private static final String KEY_PREFIX = "achievements.";
	private static final String TEST_KEY_PREFIX = "achievementsTest.";

	private final ConfigManager configManager;
	private final Gson gson;

	private long accountHash = -1;
	private AchievementData real;
	private AchievementData test;
	private int version;
	private Consumer<String> announcer = s -> { };
	private Runnable changeListener = () -> { };

	@Inject
	public AchievementManager(ConfigManager configManager, Gson gson)
	{
		this.configManager = configManager;
		this.gson = gson;
	}

	public void setAnnouncer(Consumer<String> announcer)
	{
		this.announcer = announcer == null ? s -> { } : announcer;
	}

	public void setChangeListener(Runnable listener)
	{
		this.changeListener = listener == null ? () -> { } : listener;
	}

	public synchronized void setAccount(long hash)
	{
		if (hash != accountHash)
		{
			accountHash = hash;
			real = null;
			test = null;
			version++;
		}
	}

	// ------------------------------------------------------------------ updates

	/** Record a value (best-so-far is kept). One-off achievements unlock on any call with value > 0. */
	public synchronized void record(Achievement a, long value, boolean testMode)
	{
		AchievementData d = data(testMode);
		if (d == null)
		{
			return;
		}
		Long prev = d.best().get(a.name());
		long best = prev == null ? value
			: a.isLowerIsBetter() ? Math.min(prev, value) : Math.max(prev, value);
		d.best().put(a.name(), best);
		AchievementTier tier = a.isOneOff() ? (value > 0 ? AchievementTier.GOLD : null) : a.tierFor(best);
		boolean changed = !Long.valueOf(best).equals(prev);
		if (tier != null && unlock(d, a, tier, testMode))
		{
			changed = true;
		}
		if (changed)
		{
			save(testMode);
		}
	}

	/** Unlock a one-off achievement. */
	public void grant(Achievement a, boolean testMode)
	{
		record(a, 1, testMode);
	}

	/** Add to a running total (career achievements). */
	public synchronized void add(Achievement a, long delta, boolean testMode)
	{
		AchievementData d = data(testMode);
		if (d == null)
		{
			return;
		}
		Long prev = d.best().get(a.name());
		record(a, (prev == null ? 0 : prev) + delta, testMode);
	}

	/** Add a member to a named set and return the set's new size. */
	public synchronized int addToSet(String set, String member, boolean testMode)
	{
		AchievementData d = data(testMode);
		if (d == null)
		{
			return 0;
		}
		Collection<String> s = d.set(set);
		if (s.add(member))
		{
			save(testMode);
		}
		return s.size();
	}

	/** Longest run of consecutive ISO weeks in the named set of week IDs ("2026-W49"). */
	public synchronized int longestWeekStreak(String set, boolean testMode)
	{
		AchievementData d = data(testMode);
		return d == null ? 0 : longestWeekStreak(d.set(set));
	}

	static int longestWeekStreak(Collection<String> weekIds)
	{
		List<LocalDate> mondays = new ArrayList<>();
		for (String id : weekIds)
		{
			try
			{
				int year = Integer.parseInt(id.substring(0, 4));
				int week = Integer.parseInt(id.substring(id.indexOf('W') + 1));
				mondays.add(LocalDate.of(year, 1, 4).with(IsoFields.WEEK_OF_WEEK_BASED_YEAR, week)
					.with(DayOfWeek.MONDAY));
			}
			catch (RuntimeException e)
			{
				log.debug("Bad week id {}", id);
			}
		}
		mondays.sort(null);
		int longest = 0;
		int current = 0;
		LocalDate last = null;
		for (LocalDate m : mondays)
		{
			current = last != null && m.equals(last.plusWeeks(1)) ? current + 1 : 1;
			longest = Math.max(longest, current);
			last = m;
		}
		return longest;
	}

	/** Count one more weekly-best beat in a week and return the new count. */
	public synchronized int addWeeklyBeat(String weekId, boolean testMode)
	{
		AchievementData d = data(testMode);
		if (d == null)
		{
			return 0;
		}
		int n = d.weeklyBeats().merge(weekId, 1, Integer::sum);
		save(testMode);
		return n;
	}

	/** Wipe the test save. */
	public synchronized void resetTest()
	{
		if (accountHash == -1)
		{
			return;
		}
		test = new AchievementData();
		configManager.unsetConfiguration(RoguelikeConfig.GROUP, TEST_KEY_PREFIX + accountHash);
		version++;
		changeListener.run();
	}

	// ------------------------------------------------------------------ reads

	public synchronized AchievementTier getTier(Achievement a, boolean testMode)
	{
		AchievementData d = data(testMode);
		Integer t = d == null ? null : d.tiers().get(a.name());
		return t == null ? null : AchievementTier.values()[t];
	}

	public synchronized Long getBest(Achievement a, boolean testMode)
	{
		AchievementData d = data(testMode);
		return d == null ? null : d.best().get(a.name());
	}

	public synchronized Long getUnlockedAt(Achievement a, boolean testMode)
	{
		AchievementData d = data(testMode);
		return d == null ? null : d.unlockedAt().get(a.name());
	}

	/** Achievements with at least Bronze (one-offs count when unlocked). */
	public synchronized int unlockedCount(boolean testMode)
	{
		AchievementData d = data(testMode);
		return d == null ? 0 : d.tiers().size();
	}

	public synchronized int goldCount(boolean testMode)
	{
		AchievementData d = data(testMode);
		if (d == null)
		{
			return 0;
		}
		return (int) d.tiers().values().stream().filter(t -> t == AchievementTier.GOLD.ordinal()).count();
	}

	public synchronized boolean hasAccount()
	{
		return accountHash != -1;
	}

	/** Bumped on every change, so the panel knows when to rebuild its list. */
	public synchronized int getVersion()
	{
		return version;
	}

	// ------------------------------------------------------------------ internals

	private boolean unlock(AchievementData d, Achievement a, AchievementTier tier, boolean testMode)
	{
		Integer prev = d.tiers().get(a.name());
		if (prev != null && prev >= tier.ordinal())
		{
			return false;
		}
		d.tiers().put(a.name(), tier.ordinal());
		d.unlockedAt().put(a.name(), System.currentTimeMillis());
		String what = a.isOneOff() ? a.getDisplayName() : a.getDisplayName() + " (" + tier.getDisplayName() + ")";
		announcer.accept((testMode ? "Test achievement: " : "Achievement unlocked: ") + what + " - " + a.getGoal()
			+ (a.isOneOff() ? "" : ": " + a.formatThreshold(a.getThresholds()[tier.ordinal()])) + ".");
		return true;
	}

	private AchievementData data(boolean testMode)
	{
		if (accountHash == -1)
		{
			return null;
		}
		if (testMode)
		{
			if (test == null)
			{
				test = load(TEST_KEY_PREFIX);
			}
			return test;
		}
		if (real == null)
		{
			real = load(KEY_PREFIX);
		}
		return real;
	}

	private AchievementData load(String prefix)
	{
		String json = configManager.getConfiguration(RoguelikeConfig.GROUP, prefix + accountHash);
		if (json != null && !json.isEmpty())
		{
			try
			{
				AchievementData d = gson.fromJson(json, AchievementData.class);
				if (d != null)
				{
					return d;
				}
			}
			catch (JsonSyntaxException e)
			{
				log.warn("Could not read achievements", e);
			}
		}
		return new AchievementData();
	}

	private void save(boolean testMode)
	{
		AchievementData d = data(testMode);
		configManager.setConfiguration(RoguelikeConfig.GROUP, (testMode ? TEST_KEY_PREFIX : KEY_PREFIX) + accountHash,
			gson.toJson(d));
		version++;
		changeListener.run();
	}
}
