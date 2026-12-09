package com.pvmroguelike;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;
import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.RunMode;
import com.pvmroguelike.model.RunRecord;
import com.pvmroguelike.model.RunRules;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.config.ConfigManager;

/**
 * Local run history and personal bests, stored in RuneLite's config per account (keyed by account hash),
 * so different characters on one computer keep separate records.
 */
@Slf4j
@Singleton
public class RunHistory
{
	private static final String KEY_PREFIX = "runHistory.";
	/** Kept small: this lives in RuneLite's config. Personal bests are always kept on top of this. */
	private static final int MAX_RECORDS = 25;
	private static final Type LIST_TYPE = new TypeToken<List<RunRecord>>()
	{
	}.getType();

	private final ConfigManager configManager;
	private final Gson gson;

	private long accountHash = -1;
	private List<RunRecord> cache;

	@Inject
	public RunHistory(ConfigManager configManager, Gson gson)
	{
		this.configManager = configManager;
		this.gson = gson;
	}

	/** Call on login with {@code client.getAccountHash()}. */
	public synchronized void setAccount(long hash)
	{
		if (hash != accountHash)
		{
			accountHash = hash;
			cache = null;
		}
	}

	public synchronized boolean hasAccount()
	{
		return accountHash != -1;
	}

	public synchronized List<RunRecord> getRecords()
	{
		return new ArrayList<>(load());
	}

	/**
	 * Save a finished run.
	 *
	 * @return true if it beats the previous personal best for the same mode and bracket
	 */
	public synchronized boolean add(RunRecord record)
	{
		if (accountHash == -1)
		{
			log.warn("No account set; run not saved");
			return false;
		}
		Optional<RunRecord> previousBest = best(record.isRanked(), record.getModeOrStandard(), record.getBracket());
		boolean newBest = record.getScore() > 0
			&& (!previousBest.isPresent() || record.getScore() > previousBest.get().getScore());

		List<RunRecord> records = new ArrayList<>(load());
		records.add(0, record);
		if (records.size() > MAX_RECORDS)
		{
			// Keep personal bests even when trimming old runs.
			List<RunRecord> keep = new ArrayList<>(records.subList(0, MAX_RECORDS));
			for (RunRecord r : records.subList(MAX_RECORDS, records.size()))
			{
				if (isBestOfItsKind(r, records))
				{
					keep.add(r);
				}
			}
			records = keep;
		}
		cache = records;
		configManager.setConfiguration(RoguelikeConfig.GROUP, KEY_PREFIX + accountHash, gson.toJson(records, LIST_TYPE));
		return newBest;
	}

	/** Best run for leaderboard/casual, run mode and bracket. Ranked bests only count the current ruleset version. */
	public synchronized Optional<RunRecord> best(boolean ranked, RunMode mode, Bracket bracket)
	{
		return bestMatching(r -> r.isRanked() == ranked && r.getBracket() == bracket && r.getModeOrStandard() == mode
			&& (!ranked || r.getRulesetVersion() == RunRules.RANKED_RULESET_VERSION));
	}

	/** Best ranked run for a mode and bracket in a given week. */
	public synchronized Optional<RunRecord> weeklyBest(String weekId, RunMode mode, Bracket bracket)
	{
		return bestMatching(r -> r.isRanked() && r.getBracket() == bracket && r.getModeOrStandard() == mode
			&& r.getRulesetVersion() == RunRules.RANKED_RULESET_VERSION
			&& Objects.equals(r.getWeekId(), weekId));
	}

	private Optional<RunRecord> bestMatching(Predicate<RunRecord> filter)
	{
		return load().stream().filter(filter).max((a, b) -> Long.compare(a.getScore(), b.getScore()));
	}

	private static boolean isBestOfItsKind(RunRecord r, List<RunRecord> all)
	{
		return all.stream()
			.filter(o -> o.isRanked() == r.isRanked() && o.getBracket() == r.getBracket()
				&& o.getModeOrStandard() == r.getModeOrStandard())
			.noneMatch(o -> o.getScore() > r.getScore());
	}

	private List<RunRecord> load()
	{
		if (cache != null)
		{
			return cache;
		}
		if (accountHash == -1)
		{
			return Collections.emptyList();
		}
		String json = configManager.getConfiguration(RoguelikeConfig.GROUP, KEY_PREFIX + accountHash);
		List<RunRecord> parsed = null;
		if (json != null && !json.isEmpty())
		{
			try
			{
				parsed = gson.fromJson(json, LIST_TYPE);
			}
			catch (JsonSyntaxException e)
			{
				log.warn("Could not read run history", e);
			}
		}
		cache = parsed == null ? new ArrayList<>() : parsed;
		return cache;
	}
}
