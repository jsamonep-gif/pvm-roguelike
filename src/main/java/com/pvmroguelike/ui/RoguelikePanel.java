package com.pvmroguelike.ui;

import com.pvmroguelike.LoadoutEvaluator;
import com.pvmroguelike.RoguelikeConfig;
import com.pvmroguelike.RunHistory;
import com.pvmroguelike.RunSummary;
import com.pvmroguelike.achievements.Achievement;
import com.pvmroguelike.achievements.AchievementManager;
import com.pvmroguelike.achievements.AchievementTier;
import com.pvmroguelike.data.WeeklySeed;
import com.pvmroguelike.model.RunMode;
import com.pvmroguelike.model.RunRecord;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.imageio.ImageIO;
import net.runelite.client.RuneLite;
import java.awt.datatransfer.StringSelection;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import com.pvmroguelike.RunManager;
import com.pvmroguelike.model.Bracket;
import com.pvmroguelike.model.Card;
import com.pvmroguelike.model.LoadoutTier;
import com.pvmroguelike.model.RunState;
import com.pvmroguelike.model.StageResult;
import com.pvmroguelike.model.StageTask;
import com.pvmroguelike.model.TaskRisk;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;

/**
 * Sidebar panel. All methods run on the Swing EDT; the plugin calls {@link #refresh()} via
 * {@code SwingUtilities.invokeLater}. Button actions hop to the client thread before touching RunManager.
 */
public class RoguelikePanel extends PluginPanel
{
	private static final Color BOON_COLOR = new Color(110, 200, 255);
	private static final Color CURSE_COLOR = new Color(255, 110, 110);
	private static final Color SAFE_COLOR = new Color(120, 220, 140);
	private static final Color RISKY_COLOR = new Color(255, 170, 70);
	private static final int TEXT_WIDTH = 175;

	private final RunManager runManager;
	private final LoadoutEvaluator loadoutEvaluator;
	private final ClientThread clientThread;
	private final RoguelikeConfig config;
	private final RunHistory runHistory;
	private final AchievementManager achievements;
	private final ConfigManager configManager;

	private final JLabel modeValue = valueLabel();
	private final JLabel statusValue = valueLabel();
	private final JLabel bracketValue = valueLabel();
	private final JLabel stageValue = valueLabel();
	private final JLabel scoreValue = valueLabel();
	private final JLabel loadoutValue = valueLabel();
	private final JLabel tierValue = valueLabel();
	private final JLabel cardsLabel = new JLabel();
	private final JLabel messageLabel = new JLabel();
	private final JPanel actionArea = new JPanel();
	private final JPanel achievementArea = new JPanel();
	private boolean achievementsOpen;
	private int builtAchievementVersion = -1;

	// IN_STAGE live widgets (rebuilt with the action area, updated every tick)
	private JLabel stageTimerLabel;
	private JProgressBar stageProgressBar;
	// CHOOSING_PATH live widget
	private JLabel prepLabel;

	private int builtVersion = -1;

	@Inject
	public RoguelikePanel(RunManager runManager, LoadoutEvaluator loadoutEvaluator, ClientThread clientThread,
		RoguelikeConfig config, RunHistory runHistory, AchievementManager achievements, ConfigManager configManager)
	{
		// Wrapped in a scroll pane: the achievements list is taller than most windows, and an unwrapped panel
		// makes RuneLite resize the whole client to fit it.
		super(true);
		this.configManager = configManager;
		this.achievements = achievements;
		this.runManager = runManager;
		this.loadoutEvaluator = loadoutEvaluator;
		this.clientThread = clientThread;
		this.config = config;
		this.runHistory = runHistory;

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		setBorder(new EmptyBorder(10, 10, 10, 10));

		JPanel content = new JPanel();
		content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
		content.setBackground(ColorScheme.DARK_GRAY_COLOR);

		JLabel title = new JLabel("PvM Roguelike");
		title.setFont(FontManager.getRunescapeBoldFont());
		title.setForeground(Color.WHITE);
		title.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(title);
		content.add(Box.createVerticalStrut(8));

		content.add(buildInfoGrid());
		content.add(Box.createVerticalStrut(8));

		cardsLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		cardsLabel.setFont(FontManager.getRunescapeSmallFont());
		content.add(cardsLabel);
		content.add(Box.createVerticalStrut(6));

		messageLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		messageLabel.setFont(FontManager.getRunescapeSmallFont());
		messageLabel.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		content.add(messageLabel);
		content.add(Box.createVerticalStrut(10));

		actionArea.setLayout(new BoxLayout(actionArea, BoxLayout.Y_AXIS));
		actionArea.setBackground(ColorScheme.DARK_GRAY_COLOR);
		actionArea.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(actionArea);
		content.add(Box.createVerticalStrut(14));

		achievementArea.setLayout(new BoxLayout(achievementArea, BoxLayout.Y_AXIS));
		achievementArea.setBackground(ColorScheme.DARK_GRAY_COLOR);
		achievementArea.setAlignmentX(Component.LEFT_ALIGNMENT);
		content.add(achievementArea);

		add(content, BorderLayout.NORTH);
		refresh();
	}

	/** Rebuild the action area even if the run state hasn't changed (e.g. a config toggle). EDT only. */
	public void forceRebuild()
	{
		builtVersion = -1;
		builtAchievementVersion = -1;
		refresh();
	}

	/** Re-read RunManager and update the UI. EDT only. */
	public void refresh()
	{
		// Read the version BEFORE the state. If the run changes in between, we build from the newer state but
		// remember the older version, so the next refresh rebuilds again. Reading them the other way round could
		// build a stale screen and mark it current, leaving the sidebar stuck until the next state change.
		int version = runManager.getStructureVersion();
		RunState state = runManager.getState();
		Bracket bracket = runManager.getBracket();
		LoadoutTier tier = runManager.getEffectiveTier();

		// In IDLE, show what the next run will be; otherwise what the current/last run is.
		boolean ranked = state == RunState.IDLE ? config.rankedRun() : runManager.isRanked();
		RunMode mode = state == RunState.IDLE ? config.runMode() : runManager.getRunMode();
		modeValue.setText((ranked ? "Leaderboard" : "Casual") + (mode == RunMode.EXPEDITION ? " / Exped." : ""));
		modeValue.setForeground(ranked ? RISKY_COLOR : Color.WHITE);
		statusValue.setText(prettyState(state));
		bracketValue.setText(bracket == null ? "-" : bracket.getDisplayName());
		stageValue.setText(state == RunState.IDLE ? "-" : String.valueOf(runManager.getStage()));
		scoreValue.setText(String.format("%,d", runManager.getTotalScore()));

		boolean peakMode = state == RunState.IN_STAGE || state == RunState.DRAFTING;
		long gp = peakMode ? loadoutEvaluator.getPeakValue() : loadoutEvaluator.getCurrentValue();
		loadoutValue.setText((peakMode ? "Peak " : "Live ") + StageTask.shortGp(gp) + " gp");
		tierValue.setText(String.format("%s (%.2fx total)", tier.badge(), runManager.getEffectiveMultiplier()));
		tierValue.setForeground(tier.getColor());

		cardsLabel.setText(html(formatCards(runManager)));
		String msg = runManager.getStatusMessage();
		messageLabel.setText(msg == null ? "" : html(escape(msg)));

		if (version != builtVersion)
		{
			builtVersion = version;
			rebuildActionArea(state);
		}
		else if (state == RunState.IN_STAGE)
		{
			updateStageWidgets();
		}
		else if (state == RunState.CHOOSING_PATH)
		{
			updatePrepLabel();
		}

		// After the action area, so a problem here can never stop the run controls from updating.
		int achievementVersion = achievements.getVersion();
		if (achievementVersion != builtAchievementVersion)
		{
			builtAchievementVersion = achievementVersion;
			rebuildAchievements();
		}

		revalidate();
		repaint();
	}

	// ------------------------------------------------------------------ action area

	private void rebuildActionArea(RunState state)
	{
		actionArea.removeAll();
		stageTimerLabel = null;
		stageProgressBar = null;
		prepLabel = null;

		switch (state)
		{
			case IDLE:
				buildIdle();
				break;
			case CHOOSING_PATH:
				buildChoosingPath();
				break;
			case IN_STAGE:
				buildInStage();
				break;
			case DRAFTING:
				buildDrafting();
				break;
			case GAME_OVER:
				buildGameOver();
				break;
		}

		actionArea.revalidate();
		actionArea.repaint();
	}

	private void buildIdle()
	{
		boolean ranked = config.rankedRun();
		RunMode mode = config.runMode();
		boolean expedition = mode == RunMode.EXPEDITION;
		actionArea.add(sectionLabel("New run"));

		// Mode picker: the choice is saved, so it's remembered next session.
		JPanel modes = new JPanel(new GridLayout(1, 2, 4, 0));
		modes.setBackground(ColorScheme.DARK_GRAY_COLOR);
		modes.setAlignmentX(Component.LEFT_ALIGNMENT);
		for (RunMode m : RunMode.values())
		{
			JButton b = edtButton(m.getDisplayName(), () -> setNextRun("runMode", m));
			b.setHorizontalAlignment(SwingConstants.CENTER);
			if (m == mode)
			{
				b.setBackground(ColorScheme.MEDIUM_GRAY_COLOR);
				b.setFont(FontManager.getRunescapeBoldFont());
			}
			else
			{
				b.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			}
			modes.add(b);
		}
		modes.setMaximumSize(new Dimension(Integer.MAX_VALUE, modes.getPreferredSize().height));
		actionArea.add(modes);
		actionArea.add(Box.createVerticalStrut(4));

		JCheckBox leaderboard = new JCheckBox("Leaderboard run", ranked);
		leaderboard.setBackground(ColorScheme.DARK_GRAY_COLOR);
		leaderboard.setForeground(ranked ? RISKY_COLOR : Color.WHITE);
		leaderboard.setFocusPainted(false);
		leaderboard.setAlignmentX(Component.LEFT_ALIGNMENT);
		leaderboard.addActionListener(e -> setNextRun("rankedRun", leaderboard.isSelected()));
		actionArea.add(leaderboard);
		actionArea.add(Box.createVerticalStrut(6));

		if (expedition)
		{
			JLabel info = wrapText("Bankless: pack your bag before Stage 1. After that, banks, the Grand Exchange, "
				+ "trading, restoration pools and house storage end the run. Honor rule: no servant bank trips. "
				+ "+0.5x score, +1:00 travel time per stage, 1:00 to choose each path. Expedition is in beta: "
				+ "please report anything odd.");
			info.setForeground(BOON_COLOR);
			actionArea.add(info);
			actionArea.add(Box.createVerticalStrut(6));
		}
		if (ranked)
		{
			Instant now = Instant.now();
			JLabel info = wrapText("Week " + WeeklySeed.weekId(now) + " - same tasks and cards for everyone in your "
				+ "bracket. Fixed rules; your timer settings and dev tools are ignored. New seed in "
				+ formatDuration(WeeklySeed.untilReset(now)) + ".");
			info.setForeground(RISKY_COLOR);
			actionArea.add(info);
		}
		else
		{
			actionArea.add(wrapText("Your bracket is detected from Combat and Slayer level. "
				+ "Bring cheaper gear for a bigger underdog multiplier."));
		}
		actionArea.add(Box.createVerticalStrut(8));
		actionArea.add(button("Start New Run", () -> runManager.startRun()));
		actionArea.add(Box.createVerticalStrut(12));
		actionArea.add(buildBestsSection(ranked, mode));
	}

	/** Save a next-run choice. The config change event rebuilds the panel; rebuild now too so it feels instant. */
	private void setNextRun(String key, Object value)
	{
		configManager.setConfiguration(RoguelikeConfig.GROUP, key, value);
		forceRebuild();
	}

	private void buildChoosingPath()
	{
		actionArea.add(sectionLabel("Choose your path - Stage " + runManager.getStage()));
		if (runManager.isPacking())
		{
			JLabel packing = wrapText("Pack your bag: the bank stays open, with no clock, until you choose a path. "
				+ "Teleports, food and a spare weapon are all you'll have.");
			packing.setForeground(SAFE_COLOR);
			actionArea.add(packing);
			actionArea.add(Box.createVerticalStrut(6));
		}
		else if (runManager.isPrepPenaltyEnabled())
		{
			prepLabel = new JLabel();
			prepLabel.setFont(FontManager.getRunescapeBoldFont());
			prepLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
			prepLabel.setBorder(new EmptyBorder(0, 0, 6, 0));
			actionArea.add(prepLabel);
			updatePrepLabel();
		}
		List<StageTask> choices = runManager.getPathChoices();
		for (int i = 0; i < choices.size(); i++)
		{
			final int idx = i;
			StageTask t = choices.get(i);
			Color riskColor = t.getRisk() == TaskRisk.RISKY ? RISKY_COLOR : SAFE_COLOR;
			String risk = (i == 2 ? "Wildcard: " : "") + t.getRisk().getDisplayName();
			String text = String.format("<b>%s</b> <font color='%s'>[%s &middot; %s]</font><br>%s<br>%d pts base &middot; %s",
				escape(t.getName()), hex(riskColor), risk, t.getTier().getDisplayName(),
				escape(t.describeObjective()), t.getPoints(),
				RunManager.formatTime(runManager.previewStageSeconds(t)));
			actionArea.add(button(html(text), () -> runManager.choosePath(idx)));
			actionArea.add(Box.createVerticalStrut(6));
		}

		int tokens = runManager.getRerollTokens();
		if (tokens > 0)
		{
			actionArea.add(button("Reroll paths (" + tokens + " left)", runManager::rerollPaths));
			actionArea.add(Box.createVerticalStrut(6));
		}
		actionArea.add(Box.createVerticalStrut(10));
		actionArea.add(button("Abandon run", runManager::abandonRun));
	}

	private void updatePrepLabel()
	{
		if (prepLabel == null)
		{
			return;
		}
		int free = runManager.getPrepFreeSecondsLeft();
		if (free > 0)
		{
			prepLabel.setText("Free prep: " + RunManager.formatTime(free));
			prepLabel.setForeground(SAFE_COLOR);
		}
		else
		{
			prepLabel.setText("Prep debt: -" + RunManager.formatTime(runManager.getPrepDebtSeconds()));
			prepLabel.setForeground(RISKY_COLOR);
		}
	}

	private void buildInStage()
	{
		StageTask task = runManager.getCurrentTask();
		actionArea.add(sectionLabel("Stage " + runManager.getStage() + ": " + (task == null ? "" : task.getName())));
		if (task != null)
		{
			actionArea.add(wrapText(task.describeObjective()));
		}
		int debt = runManager.getLastPrepDebtSeconds();
		if (debt > 0)
		{
			JLabel d = wrapText("Prep debt applied: -" + RunManager.formatTime(debt));
			d.setForeground(RISKY_COLOR);
			actionArea.add(d);
		}
		actionArea.add(Box.createVerticalStrut(6));

		stageTimerLabel = new JLabel();
		stageTimerLabel.setFont(FontManager.getRunescapeBoldFont());
		stageTimerLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
		actionArea.add(stageTimerLabel);
		actionArea.add(Box.createVerticalStrut(4));

		stageProgressBar = new JProgressBar(0, 1000);
		stageProgressBar.setStringPainted(true);
		stageProgressBar.setForeground(SAFE_COLOR.darker());
		stageProgressBar.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		stageProgressBar.setAlignmentX(Component.LEFT_ALIGNMENT);
		stageProgressBar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
		actionArea.add(stageProgressBar);
		actionArea.add(Box.createVerticalStrut(10));

		actionArea.add(button("Abandon run", runManager::abandonRun));

		if (config.devTools() && !runManager.isRanked())
		{
			actionArea.add(Box.createVerticalStrut(14));
			JLabel dev = sectionLabel("Dev tools");
			dev.setForeground(RISKY_COLOR);
			actionArea.add(dev);
			JPanel grid = new JPanel(new GridLayout(0, 1, 0, 4));
			grid.setBackground(ColorScheme.DARK_GRAY_COLOR);
			grid.setAlignmentX(Component.LEFT_ALIGNMENT);
			grid.add(button("+25% progress", () -> runManager.debugAddProgress(0.25)));
			grid.add(button("Complete stage", runManager::debugCompleteStage));
			grid.add(button("Timer to 10s", () -> runManager.debugSetSecondsRemaining(10)));
			grid.add(button("Simulate death", runManager::debugSimulateDeath));
			actionArea.add(grid);
		}

		updateStageWidgets();
	}

	private void updateStageWidgets()
	{
		if (stageTimerLabel == null || stageProgressBar == null)
		{
			return;
		}
		int secs = runManager.getSecondsRemaining();
		stageTimerLabel.setText("Time left: " + RunManager.formatTime(secs));
		stageTimerLabel.setForeground(secs < 30 ? CURSE_COLOR : Color.WHITE);
		stageProgressBar.setValue((int) Math.round(runManager.getCurrentProgressFraction() * 1000));
		stageProgressBar.setString(runManager.getCurrentProgressText());
	}

	private void buildDrafting()
	{
		actionArea.add(sectionLabel("Draft a card"));
		List<Card> choices = runManager.getDraftChoices();
		for (int i = 0; i < choices.size(); i++)
		{
			final int idx = i;
			Card c = choices.get(i);
			Color color = c.isCurse() ? CURSE_COLOR : BOON_COLOR;
			String text = String.format("<b><font color='%s'>%s</font></b> <font color='%s'>[%s %s]</font><br>%s",
				hex(color), escape(c.getDisplayName()), hex(c.getRarity().getColor()), c.getRarity().getDisplayName(),
				c.isCurse() ? "Curse" : "Boon", escape(c.getDescription()));
			actionArea.add(button(html(text), () -> runManager.pickCard(idx)));
			actionArea.add(Box.createVerticalStrut(6));
		}
	}

	private void buildGameOver()
	{
		actionArea.add(sectionLabel("Game Over"));
		String reason = runManager.getGameOverReason();
		if (reason != null)
		{
			JLabel r = wrapText(reason);
			r.setForeground(CURSE_COLOR);
			actionArea.add(r);
		}
		actionArea.add(Box.createVerticalStrut(6));

		List<StageResult> results = runManager.getResults();
		StringBuilder sb = new StringBuilder();
		sb.append(String.format("<b>Final score: %,d</b><br>Stages cleared: %d<br>Peak loadout: %s gp<br><br>",
			runManager.getTotalScore(), results.size(), StageTask.shortGp(loadoutEvaluator.getPeakValue())));
		for (StageResult r : results)
		{
			sb.append(String.format("S%d %s: %,d (%.2fx)<br>", r.getStage(), escape(r.getTaskName()),
				r.getScore(), r.getTotalMultiplier()));
		}
		actionArea.add(wrapText(sb.toString(), false));
		actionArea.add(Box.createVerticalStrut(8));

		if (runManager.isLastRecordBest())
		{
			JLabel pb = sectionLabel("New personal best!");
			pb.setForeground(SAFE_COLOR);
			actionArea.add(pb);
		}
		RunRecord record = runManager.getLastRecord();
		if (record != null)
		{
			actionArea.add(wrapText(record.isRanked()
				? "Leaderboard run - week " + record.getWeekId() + "."
				: "Casual run - not leaderboard eligible."));
			actionArea.add(Box.createVerticalStrut(4));
			JButton copy = edtButton("Copy run summary", null);
			copy.addActionListener(e ->
			{
				Toolkit.getDefaultToolkit().getSystemClipboard()
					.setContents(new StringSelection(RunSummary.format(record, achievementSummaryLine())), null);
				copy.setText("Copied to clipboard!");
			});
			actionArea.add(copy);
			actionArea.add(Box.createVerticalStrut(4));
			JButton image = edtButton("Copy as image", null);
			image.addActionListener(e -> image.setText(copyRunImage(record)));
			actionArea.add(image);
			actionArea.add(Box.createVerticalStrut(8));
		}

		actionArea.add(button("Play Again", () -> runManager.startRun()));
		actionArea.add(Box.createVerticalStrut(4));
		actionArea.add(button("Back to Idle", runManager::resetToIdle));
	}

	/** Put the run card on the clipboard and save a copy to RuneLite's screenshots folder. EDT only. */
	private String copyRunImage(RunRecord record)
	{
		BufferedImage img = RunCard.render(record, config.shareCardShowName(), FontManager.getRunescapeFont(),
			FontManager.getRunescapeBoldFont());
		Toolkit.getDefaultToolkit().getSystemClipboard().setContents(RunCard.transferable(img), null);
		try
		{
			File dir = new File(RuneLite.SCREENSHOT_DIR, "PvM Roguelike");
			if (dir.isDirectory() || dir.mkdirs())
			{
				String name = "run " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss"))
					+ ".png";
				ImageIO.write(img, "png", new File(dir, name));
				return "Image copied and saved";
			}
		}
		catch (IOException ex)
		{
			// The clipboard copy still worked.
		}
		return "Image copied to clipboard";
	}

	/** Personal bests for the selected mode, one line per bracket that has a record. */
	private JLabel buildBestsSection(boolean ranked, RunMode mode)
	{
		if (!runHistory.hasAccount())
		{
			return wrapText("Log in to see your personal bests.");
		}
		String week = WeeklySeed.weekId(Instant.now());
		StringBuilder sb = new StringBuilder("<b>Personal bests (")
			.append(ranked ? "leaderboard" : "casual")
			.append(mode == RunMode.EXPEDITION ? ", Expedition" : "").append(")</b><br>");
		boolean any = false;
		for (Bracket b : Bracket.values())
		{
			if (ranked && b == Bracket.PRACTICE)
			{
				continue;
			}
			Optional<RunRecord> best = runHistory.best(ranked, mode, b);
			if (!best.isPresent())
			{
				continue;
			}
			any = true;
			sb.append(String.format("%s: %,d (Stage %d)", b.getDisplayName(), best.get().getScore(),
				best.get().getStagesCleared()));
			if (ranked)
			{
				Optional<RunRecord> weekly = runHistory.weeklyBest(week, mode, b);
				sb.append(weekly.isPresent()
					? String.format("<br>&nbsp;&nbsp;This week: %,d", weekly.get().getScore())
					: "<br>&nbsp;&nbsp;This week: -");
			}
			sb.append("<br>");
		}
		if (!any)
		{
			sb.append("No runs yet.");
		}
		return wrapText(sb.toString(), true);
	}

	private static String formatDuration(Duration d)
	{
		long days = d.toDays();
		long hours = d.minusDays(days).toHours();
		if (days > 0)
		{
			return days + "d " + hours + "h";
		}
		long minutes = d.minusHours(d.toHours()).toMinutes();
		return hours + "h " + minutes + "m";
	}

	// ------------------------------------------------------------------ helpers

	private JPanel buildInfoGrid()
	{
		Map<String, JLabel> rows = new LinkedHashMap<>();
		rows.put("Mode", modeValue);
		rows.put("Status", statusValue);
		rows.put("Bracket", bracketValue);
		rows.put("Stage", stageValue);
		rows.put("Score", scoreValue);
		rows.put("Loadout", loadoutValue);
		rows.put("Tier", tierValue);

		JPanel grid = new JPanel(new GridLayout(rows.size(), 1, 0, 2));
		grid.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		grid.setBorder(new EmptyBorder(6, 6, 6, 6));
		grid.setAlignmentX(Component.LEFT_ALIGNMENT);
		for (Map.Entry<String, JLabel> e : rows.entrySet())
		{
			JPanel row = new JPanel(new BorderLayout());
			row.setOpaque(false);
			JLabel key = new JLabel(e.getKey());
			key.setFont(FontManager.getRunescapeSmallFont());
			key.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
			row.add(key, BorderLayout.WEST);
			row.add(e.getValue(), BorderLayout.EAST);
			grid.add(row);
		}
		return grid;
	}

	private static JLabel valueLabel()
	{
		JLabel l = new JLabel("-");
		l.setFont(FontManager.getRunescapeSmallFont());
		l.setForeground(Color.WHITE);
		l.setHorizontalAlignment(SwingConstants.RIGHT);
		return l;
	}

	private static JLabel sectionLabel(String text)
	{
		JLabel l = new JLabel(text);
		l.setFont(FontManager.getRunescapeBoldFont());
		l.setForeground(Color.WHITE);
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		l.setBorder(new EmptyBorder(0, 0, 4, 0));
		return l;
	}

	private static JLabel wrapText(String text)
	{
		return wrapText(escape(text), true);
	}

	private static JLabel wrapText(String htmlBody, boolean small)
	{
		JLabel l = new JLabel(html(htmlBody));
		if (small)
		{
			l.setFont(FontManager.getRunescapeSmallFont());
		}
		l.setForeground(ColorScheme.LIGHT_GRAY_COLOR);
		l.setAlignmentX(Component.LEFT_ALIGNMENT);
		return l;
	}

	/** Button whose action runs on the client thread. */
	private JButton button(String text, Runnable clientThreadAction)
	{
		JButton b = edtButton(text, null);
		b.addActionListener(e -> clientThread.invokeLater(clientThreadAction));
		return b;
	}

	/** Styled button whose action (if any) runs on the Swing thread. */
	private static JButton edtButton(String text, Runnable edtAction)
	{
		JButton b = new JButton(text);
		b.setAlignmentX(Component.LEFT_ALIGNMENT);
		b.setHorizontalAlignment(SwingConstants.LEFT);
		b.setFocusPainted(false);
		b.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		b.setForeground(Color.WHITE);
		b.setBorder(BorderFactory.createCompoundBorder(
			BorderFactory.createLineBorder(ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(6, 8, 6, 8)));
		b.setMaximumSize(new Dimension(Integer.MAX_VALUE, b.getPreferredSize().height));
		if (edtAction != null)
		{
			b.addActionListener(e -> edtAction.run());
		}
		return b;
	}

	// ------------------------------------------------------------------ achievements

	private boolean showingTestAchievements()
	{
		return config.testAchievements();
	}

	private String achievementSummaryLine()
	{
		boolean test = showingTestAchievements();
		return String.format("Achievements: %d/%d (%d Gold)%s", achievements.unlockedCount(test),
			Achievement.values().length, achievements.goldCount(test), test ? " [test]" : "");
	}

	private void rebuildAchievements()
	{
		achievementArea.removeAll();
		boolean test = showingTestAchievements();
		String header = (achievementsOpen ? "Hide" : "Show") + " achievements ("
			+ achievements.unlockedCount(test) + "/" + Achievement.values().length + ")" + (test ? " - test" : "");
		achievementArea.add(edtButton(header, () ->
		{
			achievementsOpen = !achievementsOpen;
			rebuildAchievements();
		}));

		if (achievementsOpen)
		{
			achievementArea.add(Box.createVerticalStrut(6));
			if (!achievements.hasAccount())
			{
				achievementArea.add(wrapText("Log in to see your achievements."));
			}
			else
			{
				if (test)
				{
					JLabel note = wrapText("Showing your test list. Practice and dev-tool runs count here; "
						+ "turn off \"Achievements in test runs\" to see your real ones.");
					note.setForeground(RISKY_COLOR);
					achievementArea.add(note);
					achievementArea.add(Box.createVerticalStrut(4));
					achievementArea.add(edtButton("Reset test achievements", achievements::resetTest));
					achievementArea.add(Box.createVerticalStrut(6));
				}
				String category = null;
				StringBuilder sb = new StringBuilder();
				for (Achievement a : Achievement.values())
				{
					if (!a.getCategory().equals(category))
					{
						category = a.getCategory();
						sb.append(sb.length() == 0 ? "" : "<br>").append("<b>").append(escape(category)).append("</b><br>");
					}
					sb.append(formatAchievement(a, test));
				}
				achievementArea.add(wrapText(sb.toString(), true));
			}
		}
		achievementArea.revalidate();
		achievementArea.repaint();
	}

	private String formatAchievement(Achievement a, boolean test)
	{
		AchievementTier tier = achievements.getTier(a, test);
		Color nameColor = tier == null ? ColorScheme.MEDIUM_GRAY_COLOR : tier.getColor();
		StringBuilder sb = new StringBuilder();
		sb.append("<font color='").append(hex(nameColor)).append("'>").append(escape(a.getDisplayName()));
		if (tier != null)
		{
			sb.append(a.isOneOff() ? " \u2713" : " (" + tier.getDisplayName() + ")");
		}
		sb.append("</font><br>").append(escape(a.getGoal()));
		if (!a.isOneOff())
		{
			long[] t = a.getThresholds();
			sb.append("<br>");
			for (int i = 0; i < t.length; i++)
			{
				AchievementTier step = AchievementTier.values()[i];
				boolean reached = tier != null && tier.ordinal() >= i;
				sb.append(i == 0 ? "" : " &middot; ").append("<font color='")
					.append(hex(reached ? step.getColor() : ColorScheme.MEDIUM_GRAY_COLOR)).append("'>")
					.append(escape(a.formatThreshold(t[i]))).append("</font>");
			}
			Long best = achievements.getBest(a, test);
			if (best != null)
			{
				sb.append("<br>Best: ").append(escape(a.formatValue(best)));
			}
		}
		return sb.append("<br>").toString();
	}

	private static String formatCards(RunManager runManager)
	{
		List<Card> cards = runManager.getActiveCards();
		if (cards.isEmpty())
		{
			return "<font color='#9a9a9a'>No active cards</font>";
		}
		Map<Card, Integer> counts = new LinkedHashMap<>();
		for (Card c : cards)
		{
			counts.merge(c, 1, Integer::sum);
		}
		StringBuilder sb = new StringBuilder("<b>Active cards</b><br>");
		for (Map.Entry<Card, Integer> e : counts.entrySet())
		{
			Card c = e.getKey();
			sb.append("<font color='").append(hex(c.isCurse() ? CURSE_COLOR : BOON_COLOR)).append("'>")
				.append(escape(c.getDisplayName())).append("</font>");
			if (e.getValue() > 1)
			{
				sb.append(" x").append(e.getValue());
			}
			sb.append(" <font color='").append(hex(c.getRarity().getColor())).append("'>")
				.append(c.getRarity().getDisplayName()).append("</font>");
			String label = runManager.cardLabel(c);
			int dash = label.indexOf(" - ");
			if (dash >= 0)
			{
				sb.append(" <i>(").append(escape(label.substring(dash + 3))).append(")</i>");
			}
			sb.append("<br>");
		}
		return sb.toString();
	}

	private static String prettyState(RunState s)
	{
		switch (s)
		{
			case IDLE:
				return "Idle";
			case CHOOSING_PATH:
				return "Choosing path";
			case IN_STAGE:
				return "In stage";
			case DRAFTING:
				return "Drafting";
			case GAME_OVER:
				return "Game over";
			default:
				return s.name();
		}
	}

	private static String html(String body)
	{
		return "<html><div style='width:" + TEXT_WIDTH + "px'>" + body + "</div></html>";
	}

	private static String hex(Color c)
	{
		return String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
	}

	private static String escape(String s)
	{
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
	}
}
