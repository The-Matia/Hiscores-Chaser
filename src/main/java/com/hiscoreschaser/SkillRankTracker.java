package com.hiscoreschaser;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Tracks one skill.
 *
 * Idea: download your hiscore rank plus the players directly above you once, then
 * compare your live in-game XP against their XP as you play. Every time your XP
 * passes the next player up, your estimated rank improves by one.
 *
 * Thread-safe: fed from the client thread, loaded from a background thread.
 */
class SkillRankTracker
{
	static final class LoadPlan
	{
		/** true = re-download own rank too; false = reuse the current estimate */
		final boolean fullRefresh;
		/** true = (re)load the players above you */
		final boolean needAbove;
		/** true = look up the XP of whoever holds the goal rank right now */
		final boolean needGoal;
		final int goal;
		final int rank;
		final int tableId;

		LoadPlan(boolean fullRefresh, boolean needAbove, boolean needGoal, int goal, int rank, int tableId)
		{
			this.fullRefresh = fullRefresh;
			this.needAbove = needAbove;
			this.needGoal = needGoal;
			this.goal = goal;
			this.rank = rank;
			this.tableId = tableId;
		}
	}

	static final class Update
	{
		final String skillName;
		final int places;
		final int newRank;
		/** Most recently overtaken player; may be null */
		final String overtaken;
		/** XP needed to pass the next player above, or -1 if unknown */
		final long xpToNext;

		Update(String skillName, int places, int newRank, String overtaken, long xpToNext)
		{
			this.skillName = skillName;
			this.places = places;
			this.newRank = newRank;
			this.overtaken = overtaken;
			this.xpToNext = xpToNext;
		}
	}

	static final class Snapshot
	{
		final boolean loaded;
		final boolean unranked;
		final boolean failed;
		final int rank;
		/** XP needed to pass the next player above, or -1 if unknown / already #1 */
		final long xpToNext;
		/** XP of the player directly above you, or -1 if unknown / already #1 */
		final long nextXp;
		/** XP needed to pass whoever holds the goal rank, or -1 if unknown */
		final long xpToGoal;
		/** XP of whoever holds the goal rank, or -1 if unknown */
		final long goalXp;

		Snapshot(boolean loaded, boolean unranked, boolean failed, int rank, long xpToNext, long nextXp,
			long xpToGoal, long goalXp)
		{
			this.loaded = loaded;
			this.unranked = unranked;
			this.failed = failed;
			this.rank = rank;
			this.xpToNext = xpToNext;
			this.nextXp = nextXp;
			this.xpToGoal = xpToGoal;
			this.goalXp = goalXp;
		}
	}

	private static final long RETRY_DELAY_MS = 60_000;

	private final String skillName;

	private long latestXp;
	private long xpAtLastMessage;
	private long lastMessageMillis;

	private boolean loaded;
	private boolean loading;
	private boolean unranked;
	private boolean failed;
	private long loadedAt;
	private long nextAttempt;
	private int tableId = -1;

	/** XP of whoever held the goal rank when last looked up; -1 = unknown. */
	private long goalXp = -1;
	/** The goal rank that {@link #goalXp} belongs to. */
	private int goalXpFor;
	private long goalNextAttempt;

	private int estRank;
	/** The rank we last told the player about (or started the session at). */
	private int lastMessagedRank;
	private final Deque<HiscoreFetcher.Row> above = new ArrayDeque<>();
	private HiscoreFetcher.Row lastOvertaken;

	SkillRankTracker(String skillName, long startXp)
	{
		this.skillName = skillName;
		this.latestXp = startXp;
		this.xpAtLastMessage = startXp;
	}

	String getSkillName()
	{
		return skillName;
	}

	/** Live view for the overlay; counts down as XP is gained. */
	synchronized Snapshot snapshot()
	{
		if (loaded)
		{
			advance();
		}
		long next = above.isEmpty() ? -1 : above.peekFirst().xp;
		long xpToGoal = goalXp < 0 ? -1 : Math.max(0, goalXp - latestXp + 1);
		return new Snapshot(loaded, unranked, failed, estRank, next < 0 ? -1 : next - latestXp + 1, next,
			xpToGoal, goalXp);
	}

	synchronized long xpToNextRank()
	{
		return above.isEmpty() ? -1 : above.peekFirst().xp - latestXp + 1;
	}

	synchronized void onXp(long xp)
	{
		latestXp = xp;
	}

	/**
	 * Returns a plan if a (re)load should start now; the caller must then call applyLoad/markFailed/markUnranked.
	 *
	 * @param goal the rank goal for this skill, or 0 for none
	 */
	synchronized LoadPlan planLoad(long now, long refreshMs, int goal)
	{
		if (goalXpFor != goal)
		{
			goalXp = -1; // the goal changed, so the old number is meaningless
		}
		if (loading || now < nextAttempt)
		{
			return null;
		}
		if (loaded && estRank <= 1)
		{
			return null; // already #1, nobody left to overtake
		}

		boolean stale = !loaded || now - loadedAt > refreshMs;
		boolean exhausted = loaded && above.isEmpty();
		boolean needAbove = stale || exhausted;

		boolean goalOpen = goal > 0 && (!loaded || estRank > goal);
		boolean needGoal = goalOpen && now >= goalNextAttempt && (goalXpFor != goal || stale);

		if (!needAbove && !needGoal)
		{
			return null;
		}

		loading = true;
		return new LoadPlan(stale, needAbove, needGoal, goal, estRank, tableId);
	}

	/**
	 * @param rows   the players above you, or null if this load didn't fetch them
	 * @param goalXp XP at the goal rank, 0 if the goal is already reached, -1 if the lookup failed
	 */
	synchronized void applyLoad(LoadPlan plan, int tableId, int baseRank, List<HiscoreFetcher.Row> rows,
		long goalXp, long now)
	{
		loading = false;

		if (rows != null)
		{
			this.tableId = tableId;
			estRank = baseRank;
			above.clear();
			above.addAll(rows);
			advance();

			if (!loaded)
			{
				lastMessagedRank = baseRank; // session baseline
			}
			else if (plan.fullRefresh && estRank > lastMessagedRank)
			{
				lastMessagedRank = estRank; // other players passed us; don't hide future overtakes
			}

			loaded = true;
			unranked = false;
			failed = false;
			if (plan.fullRefresh)
			{
				loadedAt = now;
			}
		}

		if (plan.needGoal)
		{
			if (goalXp >= 0)
			{
				this.goalXp = goalXp;
				this.goalXpFor = plan.goal;
			}
			else
			{
				goalNextAttempt = now + RETRY_DELAY_MS;
			}
		}
	}

	synchronized void markUnranked(long now, long retryMs)
	{
		loading = false;
		loaded = false;
		unranked = true;
		failed = false;
		nextAttempt = now + retryMs;
	}

	synchronized void markFailed(long now)
	{
		loading = false;
		failed = true;
		nextAttempt = now + RETRY_DELAY_MS;
	}

	/** @return a message to show if one is due under the given throttles, otherwise null */
	synchronized Update evaluate(long now, long minXp, long cooldownMs)
	{
		if (!loaded)
		{
			return null;
		}
		advance();

		if (estRank >= lastMessagedRank)
		{
			return null;
		}
		if (latestXp - xpAtLastMessage < minXp || now - lastMessageMillis < cooldownMs)
		{
			return null; // overtakes stay pending and get batched into the next message
		}

		Update update = new Update(
			skillName,
			lastMessagedRank - estRank,
			estRank,
			lastOvertaken == null ? null : lastOvertaken.name,
			above.isEmpty() ? -1 : above.peekFirst().xp - latestXp + 1);

		lastMessagedRank = estRank;
		xpAtLastMessage = latestXp;
		lastMessageMillis = now;
		lastOvertaken = null;
		return update;
	}

	private void advance()
	{
		while (!above.isEmpty() && latestXp > above.peekFirst().xp)
		{
			lastOvertaken = above.pollFirst();
			estRank = lastOvertaken.rank;
		}
	}
}
