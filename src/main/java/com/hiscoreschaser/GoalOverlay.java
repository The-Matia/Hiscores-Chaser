package com.hiscoreschaser;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.util.List;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.ProgressBarComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/**
 * On-screen rank goal panel. Like any RuneLite overlay, hold Alt (Option on Mac)
 * and drag to move it; right-click it for "Configure".
 */
class GoalOverlay extends OverlayPanel
{
	private static final Color BAR_BACKGROUND = new Color(0, 0, 0, 160);

	private final HiscoresChaserPlugin plugin;
	private final HiscoresChaserConfig config;

	@Inject
	GoalOverlay(HiscoresChaserPlugin plugin, HiscoresChaserConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showGoalOverlay())
		{
			return null;
		}

		List<HiscoresChaserPlugin.GoalView> views = plugin.getGoalViews();
		if (views.isEmpty())
		{
			return null;
		}

		panelComponent.setPreferredSize(new Dimension(config.overlayWidth(), 0));

		boolean first = true;
		for (HiscoresChaserPlugin.GoalView v : views)
		{
			if (!first)
			{
				panelComponent.getChildren().add(LineComponent.builder().left(" ").build());
			}
			first = false;

			panelComponent.getChildren().add(TitleComponent.builder()
				.text(v.stale ? v.skill + " (saved)" : v.skill)
				.color(Color.WHITE)
				.build());

			if (!v.loaded)
			{
				panelComponent.getChildren().add(LineComponent.builder()
					.left(v.unranked ? "Not ranked yet" : v.failed ? "Retrying hiscores..." : "Loading...")
					.leftColor(Color.LIGHT_GRAY)
					.build());
				continue;
			}

			boolean reached = v.rank <= v.goal;

			ProgressBarComponent bar = new ProgressBarComponent();
			bar.setBackgroundColor(BAR_BACKGROUND);
			bar.setForegroundColor(config.goalBarColour());
			bar.setMaximum(100);
			bar.setValue(v.progress * 100);
			panelComponent.getChildren().add(bar);

			panelComponent.getChildren().add(LineComponent.builder()
				.left("Current:").leftColor(Color.WHITE)
				.right(fmt(v.rank)).rightColor(reached ? Color.GREEN : Color.YELLOW)
				.build());

			panelComponent.getChildren().add(LineComponent.builder()
				.left("Goal:").leftColor(Color.WHITE)
				.right(fmt(v.goal)).rightColor(Color.WHITE)
				.build());

			if (reached)
			{
				panelComponent.getChildren().add(LineComponent.builder()
					.left("Goal reached!").leftColor(Color.GREEN)
					.build());
			}
			else
			{
				if (config.showXpToNextRank())
				{
					panelComponent.getChildren().add(LineComponent.builder()
						.left("Next rank in:").leftColor(Color.WHITE)
						.right(v.xpToNext > 0 ? fmt(v.xpToNext) + " xp" : "-").rightColor(Color.WHITE)
						.build());
				}
				if (config.showXpToGoal())
				{
					panelComponent.getChildren().add(LineComponent.builder()
						.left("XP till goal:").leftColor(Color.WHITE)
						.right(v.xpToGoal > 0 ? fmt(v.xpToGoal) + " xp" : "-").rightColor(Color.WHITE)
						.build());
				}
			}
		}

		return super.render(graphics);
	}

	private static String fmt(long n)
	{
		return String.format("%,d", n);
	}
}
