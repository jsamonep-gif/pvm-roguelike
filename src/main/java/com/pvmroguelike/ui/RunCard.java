package com.pvmroguelike.ui;

import com.pvmroguelike.model.LoadoutTier;
import com.pvmroguelike.model.RunMode;
import com.pvmroguelike.model.RunRecord;
import com.pvmroguelike.model.StageResult;
import com.pvmroguelike.model.StageTask;
import com.pvmroguelike.model.TaskRisk;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Draws a shareable picture of a finished run ("Copy as image"). Pure Java2D: no game screenshot, no server.
 */
public final class RunCard
{
	private static final int WIDTH = 440;
	private static final int PAD = 18;
	/** Drawn at 2x so the picture stays sharp when Discord or Reddit scale it. */
	private static final int SCALE = 2;

	private static final Color BG = new Color(30, 30, 30);
	private static final Color BORDER = new Color(58, 58, 58);
	private static final Color TITLE = new Color(255, 144, 64);
	private static final Color WHITE = Color.WHITE;
	private static final Color MUTED = new Color(154, 154, 154);
	private static final Color FAINT = new Color(122, 122, 122);
	private static final Color SAFE_BAR = new Color(90, 150, 255);
	private static final Color RISKY_BAR = new Color(255, 170, 70);
	private static final Color FAIL_BAR = new Color(255, 110, 110);
	private static final Color COMMON = new Color(220, 220, 220);
	private static final Color RARE = new Color(90, 160, 255);
	private static final Color LEGENDARY = new Color(255, 150, 40);

	private RunCard()
	{
	}

	/**
	 * @param font a regular font (sized ~16)
	 * @param bold a bold font (sized ~16); larger text is derived from it
	 */
	public static BufferedImage render(RunRecord r, boolean showName, Font font, Font bold)
	{
		// Draw onto a tall canvas, then crop to what was used.
		BufferedImage tall = new BufferedImage(WIDTH * SCALE, 1200 * SCALE, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = tall.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.scale(SCALE, SCALE);
		g.setColor(BG);
		g.fillRect(0, 0, WIDTH, 1200);

		Font small = font.deriveFont(12f);
		Font body = font.deriveFont(14f);
		Font head = bold.deriveFont(16f);
		int right = WIDTH - PAD;
		int y = PAD;

		// ---- header: dice + name, mode badge on the right
		drawDice(g, PAD, y);
		g.setFont(head);
		g.setColor(TITLE);
		g.drawString("PvM Roguelike", PAD + 30, y + 16);
		String badge = r.isRanked() ? "Leaderboard · Week " + r.getWeekId() : "Casual run";
		g.setFont(small);
		int bw = chipWidth(g, badge);
		drawChip(g, right - bw, y + 1, badge, r.isRanked() ? RISKY_BAR : COMMON,
			r.isRanked() ? new Color(58, 42, 20) : new Color(42, 42, 42), null);
		y += 36;

		// ---- mode / bracket / player, score and depth
		RunMode mode = r.getModeOrStandard();
		StringBuilder sub = new StringBuilder(mode.getDisplayName()).append(" · ")
			.append(r.getBracket() == null ? "?" : r.getBracket().getDisplayName());
		if (showName && r.getPlayerName() != null)
		{
			sub.append(" · ").append(r.getPlayerName());
		}
		g.setFont(small);
		g.setColor(MUTED);
		g.drawString(sub.toString(), PAD, y);

		g.setFont(bold.deriveFont(36f));
		g.setColor(WHITE);
		g.drawString(String.format(Locale.US, "%,d", r.getScore()), PAD, y + 38);
		String depth = "Stage " + (r.getStagesCleared() + 1);
		g.setFont(bold.deriveFont(24f));
		g.drawString(depth, right - g.getFontMetrics().stringWidth(depth), y + 34);
		g.setFont(small);
		g.setColor(MUTED);
		g.drawString("score", PAD, y + 54);
		g.drawString("reached", right - g.getFontMetrics().stringWidth("reached"), y + 54);
		y += 70;

		// ---- gear tier and mode chips
		LoadoutTier tier = r.getPeakTier() == null ? LoadoutTier.RAG_SETUP : r.getPeakTier();
		g.setFont(small);
		int x = PAD;
		String tierText = tier.badge() + " · " + StageTask.shortGp(r.getPeakLoadoutValue()) + " peak";
		x += drawChip(g, x, y, tierText, tier.getColor(), darken(tier.getColor()), null) + 8;
		if (mode.getMultiplierBonus() > 0)
		{
			drawChip(g, x, y, String.format(Locale.US, "+%.1fx %s", mode.getMultiplierBonus(), mode.getDisplayName()),
				COMMON, new Color(42, 42, 42), null);
		}
		y += 40;

		// ---- score per stage
		g.setFont(small);
		g.setColor(MUTED);
		g.drawString("Score per stage", PAD, y);
		y += 6;
		List<StageResult> stages = r.getStages() == null ? new ArrayList<>() : r.getStages();
		int barArea = 44;
		if (stages.isEmpty())
		{
			g.setColor(FAINT);
			g.drawString("No stages cleared", PAD, y + 26);
		}
		else
		{
			long max = 1;
			for (StageResult s : stages)
			{
				max = Math.max(max, s.getScore());
			}
			int count = stages.size() + 1; // + the stage that ended the run
			int gap = 4;
			double bar = (double) (right - PAD - gap * (count - 1)) / count;
			for (int i = 0; i < count; i++)
			{
				int bx = (int) Math.round(PAD + i * (bar + gap));
				int bwid = (int) Math.round(bar);
				int h;
				if (i < stages.size())
				{
					StageResult s = stages.get(i);
					h = (int) Math.max(3, Math.round(barArea * (double) s.getScore() / max));
					g.setColor(s.getRisk() == TaskRisk.RISKY ? RISKY_BAR : SAFE_BAR);
				}
				else
				{
					h = 3;
					g.setColor(FAIL_BAR);
				}
				g.fillRect(bx, y + barArea - h, bwid, h);
			}
			g.setColor(FAINT);
			g.drawString("S1", PAD, y + barArea + 14);
			String last = "S" + count + " ✕";
			g.drawString(last, right - g.getFontMetrics().stringWidth(last), y + barArea + 14);
		}
		y += barArea + 30;

		// ---- cards
		List<String> cards = r.getCards() == null ? new ArrayList<>() : r.getCards();
		if (!cards.isEmpty())
		{
			g.setFont(small);
			g.setColor(MUTED);
			g.drawString("Cards", PAD, y);
			y += 6;
			x = PAD;
			for (String label : cards)
			{
				String text = cardText(label);
				int w = chipWidth(g, text);
				if (x + w > right)
				{
					x = PAD;
					y += 24;
				}
				Color c = rarityColor(label);
				drawChip(g, x, y, text, c, null, c);
				x += w + 6;
			}
			y += 34;
		}

		// ---- footer
		g.setColor(new Color(51, 51, 51));
		g.drawLine(PAD, y, right, y);
		y += 18;
		g.setFont(small);
		g.setColor(FAINT);
		String seed = "Seed " + r.getSeedLabel();
		int seedW = g.getFontMetrics().stringWidth(seed);
		g.drawString(fit(g, "Ended: " + stripStop(r.getEndReason()), right - PAD - seedW - 12), PAD, y);
		g.drawString(seed, right - seedW, y);
		y += 18;
		g.drawString("Get it on the RuneLite Plugin Hub: PvM Roguelike", PAD, y);
		y += PAD;

		g.setColor(BORDER);
		g.setStroke(new BasicStroke(1f));
		g.drawRect(0, 0, WIDTH - 1, y - 1);
		g.dispose();
		return tall.getSubimage(0, 0, WIDTH * SCALE, y * SCALE);
	}

	/** Clipboard wrapper so the picture pastes straight into Discord and similar apps. */
	public static Transferable transferable(BufferedImage image)
	{
		return new Transferable()
		{
			@Override
			public DataFlavor[] getTransferDataFlavors()
			{
				return new DataFlavor[]{DataFlavor.imageFlavor};
			}

			@Override
			public boolean isDataFlavorSupported(DataFlavor flavor)
			{
				return DataFlavor.imageFlavor.equals(flavor);
			}

			@Override
			public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException
			{
				if (!isDataFlavorSupported(flavor))
				{
					throw new UnsupportedFlavorException(flavor);
				}
				return image;
			}
		};
	}

	// ------------------------------------------------------------------ helpers

	/** "Style Lock (Rare) - no Magic" -> "Style Lock · no Magic". Older saves have just the name. */
	static String cardText(String label)
	{
		String name = label;
		String note = null;
		int dash = name.indexOf(" - ");
		if (dash >= 0)
		{
			note = name.substring(dash + 3);
			name = name.substring(0, dash);
		}
		int paren = name.lastIndexOf(" (");
		if (paren >= 0 && name.endsWith(")"))
		{
			name = name.substring(0, paren);
		}
		return note == null ? name : name + " · " + note;
	}

	static Color rarityColor(String label)
	{
		if (label.contains("(Legendary)"))
		{
			return LEGENDARY;
		}
		if (label.contains("(Rare)"))
		{
			return RARE;
		}
		return COMMON;
	}

	private static int chipWidth(Graphics2D g, String text)
	{
		return g.getFontMetrics().stringWidth(text) + 14;
	}

	/** @return the chip's width */
	private static int drawChip(Graphics2D g, int x, int y, String text, Color fg, Color bg, Color outline)
	{
		FontMetrics fm = g.getFontMetrics();
		int w = chipWidth(g, text);
		int h = fm.getAscent() + 8;
		if (bg != null)
		{
			g.setColor(bg);
			g.fillRoundRect(x, y, w, h, 6, 6);
		}
		if (outline != null)
		{
			g.setColor(outline);
			g.drawRoundRect(x, y, w - 1, h - 1, 6, 6);
		}
		g.setColor(fg);
		g.drawString(text, x + 7, y + fm.getAscent() + 3);
		return w;
	}

	private static void drawDice(Graphics2D g, int x, int y)
	{
		g.setColor(new Color(170, 40, 40));
		g.fillRoundRect(x, y, 22, 22, 6, 6);
		g.setColor(Color.WHITE);
		int[][] pips = {{4, 4}, {14, 4}, {9, 9}, {4, 14}, {14, 14}};
		for (int[] p : pips)
		{
			g.fillOval(x + p[0], y + p[1], 4, 4);
		}
	}

	private static Color darken(Color c)
	{
		return new Color(c.getRed() / 4 + 10, c.getGreen() / 4 + 10, c.getBlue() / 4 + 10);
	}

	private static String stripStop(String s)
	{
		if (s == null)
		{
			return "";
		}
		return s.endsWith(".") ? s.substring(0, s.length() - 1) : s;
	}

	private static String fit(Graphics2D g, String s, int maxWidth)
	{
		FontMetrics fm = g.getFontMetrics();
		if (fm.stringWidth(s) <= maxWidth)
		{
			return s;
		}
		String dots = "…";
		while (s.length() > 1 && fm.stringWidth(s + dots) > maxWidth)
		{
			s = s.substring(0, s.length() - 1);
		}
		return s + dots;
	}
}
