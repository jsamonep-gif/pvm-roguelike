package com.pvmroguelike.ui;

import com.pvmroguelike.RoguelikeConfig;
import com.pvmroguelike.RoguelikePlugin;
import com.pvmroguelike.RunManager;
import com.pvmroguelike.model.LoadoutTier;
import com.pvmroguelike.model.RunState;
import com.pvmroguelike.model.StageTask;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.ProgressBarComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/**
 * Compact HUD: Stage #, MM:SS countdown (red under 30s), objective progress bar, peak multiplier badge.
 * Rendered on the client thread.
 */
public class RoguelikeOverlay extends OverlayPanel
{
	private static final Color TIMER_OK = Color.WHITE;
	private static final Color TIMER_LOW = new Color(255, 70, 70);
	private static final Color BAR_FG = new Color(60, 170, 90);
	private static final Color BAR_BG = new Color(40, 40, 40, 200);
	private static final Color PREP_FREE = new Color(120, 220, 140);
	private static final Color PREP_DEBT = new Color(255, 170, 70);

	private final RunManager runManager;
	private final RoguelikeConfig config;

	@Inject
	public RoguelikeOverlay(RoguelikePlugin plugin, RunManager runManager, RoguelikeConfig config)
	{
		super(plugin);
		this.runManager = runManager;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showOverlay())
		{
			return null;
		}

		RunState state = runManager.getState();
		if (state == RunState.IDLE)
		{
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(170, 0));
		panelComponent.getChildren().add(TitleComponent.builder()
			.text("Roguelike - Stage " + runManager.getStage())
			.color(Color.ORANGE)
			.build());

		switch (state)
		{
			case IN_STAGE:
				renderInStage();
				break;
			case CHOOSING_PATH:
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Choose a path in the sidebar").leftColor(Color.LIGHT_GRAY).build());
				if (runManager.isPacking())
				{
					panelComponent.getChildren().add(LineComponent.builder().left("Packing")
						.right("bank open").rightColor(PREP_FREE).build());
				}
				else if (runManager.isPrepPenaltyEnabled())
				{
					int free = runManager.getPrepFreeSecondsLeft();
					panelComponent.getChildren().add(free > 0
						? LineComponent.builder().left("Free prep")
							.right(RunManager.formatTime(free)).rightColor(PREP_FREE).build()
						: LineComponent.builder().left("Prep debt")
							.right("-" + RunManager.formatTime(runManager.getPrepDebtSeconds()))
							.rightColor(PREP_DEBT).build());
				}
				break;
			case DRAFTING:
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Draft a card in the sidebar").leftColor(Color.LIGHT_GRAY).build());
				break;
			case GAME_OVER:
				panelComponent.getChildren().add(LineComponent.builder()
					.left("GAME OVER").leftColor(TIMER_LOW).build());
				break;
			default:
				break;
		}

		LoadoutTier tier = runManager.getEffectiveTier();
		String label = state == RunState.IN_STAGE || state == RunState.DRAFTING ? "Peak" : "Live";
		panelComponent.getChildren().add(LineComponent.builder()
			.left(label + " " + tier.getDisplayName())
			.leftColor(tier.getColor())
			.right(String.format("%.2fx", runManager.getEffectiveMultiplier()))
			.rightColor(tier.getColor())
			.build());

		panelComponent.getChildren().add(LineComponent.builder()
			.left("Score")
			.right(String.format("%,d", runManager.getTotalScore()))
			.build());

		return super.render(graphics);
	}

	private void renderInStage()
	{
		int secs = runManager.getSecondsRemaining();
		panelComponent.getChildren().add(LineComponent.builder()
			.left("Time")
			.right(RunManager.formatTime(secs))
			.rightColor(secs < 30 ? TIMER_LOW : TIMER_OK)
			.build());

		StageTask task = runManager.getCurrentTask();
		if (task != null)
		{
			panelComponent.getChildren().add(LineComponent.builder()
				.left(task.getName())
				.leftColor(Color.YELLOW)
				.build());
		}

		ProgressBarComponent bar = new ProgressBarComponent();
		bar.setMinimum(0);
		bar.setMaximum(1000);
		bar.setValue(runManager.getCurrentProgressFraction() * 1000);
		bar.setForegroundColor(BAR_FG);
		bar.setBackgroundColor(BAR_BG);
		bar.setLabelDisplayMode(ProgressBarComponent.LabelDisplayMode.TEXT_ONLY);
		bar.setCenterLabel(runManager.getCurrentProgressText());
		panelComponent.getChildren().add(bar);
	}
}
