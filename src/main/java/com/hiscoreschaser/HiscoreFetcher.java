package com.hiscoreschaser;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Talks to the official OSRS hiscores. Blocking: call from a background thread only.
 *
 * - Your own rank/xp per skill: index_lite.json (one request covers every skill).
 * - The players just above you: the public ranking pages (25 players per page).
 *
 * Requests are spaced out so a burst of skills never hammers the hiscores.
 */
class HiscoreFetcher
{
	private static final Logger log = LoggerFactory.getLogger(HiscoreFetcher.class);

	static final int PAGE_SIZE = 25;

	private static final String BASE = "https://secure.runescape.com/m=";
	private static final long MIN_GAP_MS = 1500;
	private static final long LOOKUP_TTL_MS = 60_000;

	private static final Pattern ROW = Pattern.compile("<tr[^>]*>(.*?)</tr>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
	private static final Pattern CELL = Pattern.compile("<t[dh][^>]*>(.*?)</t[dh]>", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
	private static final Pattern NUMBER = Pattern.compile("[\\d,.\\s]+");
	private static final Pattern ENDPOINT_HINT = Pattern.compile(
		"[\"'(]((?:https?:)?/[^\"'()\\s<>]*(?:json|ranking|hiscore|\\.ws|api)[^\"'()\\s<>]*)[\"')]", Pattern.CASE_INSENSITIVE);
	private static final Pattern TAGS = Pattern.compile("<[^>]*>");

	static final class PlayerSkill
	{
		final int id;
		final int rank;
		final long xp;

		PlayerSkill(int id, int rank, long xp)
		{
			this.id = id;
			this.rank = rank;
			this.xp = xp;
		}
	}

	static final class Row
	{
		final int rank;
		final String name;
		final long xp;

		Row(int rank, String name, long xp)
		{
			this.rank = rank;
			this.name = name;
			this.xp = xp;
		}
	}

	private static final class CachedLookup
	{
		final long time;
		final Map<String, PlayerSkill> skills;

		CachedLookup(long time, Map<String, PlayerSkill> skills)
		{
			this.time = time;
			this.skills = skills;
		}
	}

	private final OkHttpClient http;
	private final Gson gson;
	private final Map<String, CachedLookup> lookupCache = new HashMap<>();
	private long lastRequest;

	HiscoreFetcher(OkHttpClient http, Gson gson)
	{
		this.http = http;
		this.gson = gson;
	}

	/**
	 * @return lower-cased skill name ("overall", "attack", ...) to your stats; empty if the player isn't on the hiscores
	 */
	synchronized Map<String, PlayerSkill> lookup(String player, HiscoreType type) throws IOException
	{
		String key = type + "|" + player.toLowerCase(Locale.ROOT);
		CachedLookup cached = lookupCache.get(key);
		long now = System.currentTimeMillis();
		if (cached != null && now - cached.time < LOOKUP_TTL_MS)
		{
			return cached.skills;
		}

		HttpUrl url = HttpUrl.parse(BASE + type.getPath() + "/index_lite.json").newBuilder()
			.addQueryParameter("player", player)
			.build();
		String body = get(url);

		Map<String, PlayerSkill> result = new HashMap<>();
		if (body != null)
		{
			JsonObject root = gson.fromJson(body, JsonObject.class);
			JsonArray skills = root.getAsJsonArray("skills");
			for (JsonElement el : skills)
			{
				JsonObject o = el.getAsJsonObject();
				result.put(
					o.get("name").getAsString().toLowerCase(Locale.ROOT),
					new PlayerSkill(o.get("id").getAsInt(), o.get("rank").getAsInt(), o.get("xp").getAsLong()));
			}
		}
		lookupCache.put(key, new CachedLookup(now, result));
		return result;
	}

	/**
	 * Returns up to ~50 players ranked directly above {@code rank}, closest first
	 * (rank-1, rank-2, ...).
	 */
	synchronized List<Row> fetchAbove(HiscoreType type, int tableId, int rank) throws IOException
	{
		if (rank <= 1)
		{
			return Collections.emptyList();
		}

		// Page containing rank-1, plus the page before it so we have a decent runway.
		int firstPage = (rank - 2) / PAGE_SIZE + 1;
		List<Row> rows = new ArrayList<>(fetchPage(type, tableId, firstPage));
		if (firstPage > 1)
		{
			rows.addAll(fetchPage(type, tableId, firstPage - 1));
		}

		List<Row> above = new ArrayList<>();
		for (Row r : rows)
		{
			if (r.rank < rank)
			{
				above.add(r);
			}
		}
		above.sort((a, b) -> Integer.compare(b.rank, a.rank));
		return above;
	}

	/**
	 * XP of whoever currently holds {@code rank}, or -1 if that rank isn't on the page.
	 */
	synchronized long fetchXpAtRank(HiscoreType type, int tableId, int rank) throws IOException
	{
		if (rank < 1)
		{
			return -1;
		}
		int page = (rank - 1) / PAGE_SIZE + 1;
		for (Row r : fetchPage(type, tableId, page))
		{
			if (r.rank == rank)
			{
				return r.xp;
			}
		}
		return -1;
	}

	private List<Row> fetchPage(HiscoreType type, int tableId, int page) throws IOException
	{
		HttpUrl url = HttpUrl.parse(BASE + type.getPath() + "/overall").newBuilder()
			.addQueryParameter("category_type", "0")
			.addQueryParameter("table", String.valueOf(tableId))
			.addQueryParameter("page", String.valueOf(page))
			.build();
		String html = get(url);
		if (html == null)
		{
			throw new IOException("Hiscore page not found (404): " + url);
		}

		List<Row> rows = new ArrayList<>();
		int trCount = 0;
		Matcher rowMatcher = ROW.matcher(html);
		while (rowMatcher.find())
		{
			trCount++;
			List<String> cells = new ArrayList<>();
			Matcher cellMatcher = CELL.matcher(rowMatcher.group(1));
			while (cellMatcher.find())
			{
				cells.add(clean(cellMatcher.group(1)));
			}
			// Layout: [empty] | rank | name | level | xp. Skip leading empty cells; header rows have no numeric cell.
			int ri = -1;
			for (int i = 0; i < cells.size(); i++)
			{
				String c = cells.get(i);
				if (NUMBER.matcher(c).matches() && c.matches(".*\\d.*"))
				{
					ri = i;
					break;
				}
			}
			if (ri < 0 || cells.size() < ri + 3)
			{
				continue;
			}
			String xpText = cells.get(cells.size() - 1);
			if (!NUMBER.matcher(xpText).matches())
			{
				continue;
			}
			Long rank = digits(cells.get(ri));
			Long xp = digits(xpText);
			if (rank == null || xp == null)
			{
				continue;
			}
			rows.add(new Row(rank.intValue(), cells.get(ri + 1), xp));
		}

		if (rows.isEmpty())
		{
			logUnparseable(url, html, trCount);
			throw new IOException("no rows found on hiscore page (" + html.length() + " chars, " + trCount
				+ " <tr> tags) - the page layout may have changed; see RuneLite log for details");
		}
		return rows;
	}

	private static void logUnparseable(HttpUrl url, String html, int trCount)
	{
		int t = html.toLowerCase(Locale.ROOT).indexOf("<table");
		int start = Math.max(t, 0);
		String snippet = html.substring(start, Math.min(html.length(), start + 2500)).replaceAll("\\s+", " ");

		List<String> hints = new ArrayList<>();
		Matcher m = ENDPOINT_HINT.matcher(html);
		while (m.find() && hints.size() < 25)
		{
			String h = m.group(1);
			if (!hints.contains(h) && !h.matches(".*\\.(png|jpg|gif|css|svg|ico|woff2?)(\\?.*)?"))
			{
				hints.add(h);
			}
		}

		log.warn("Hiscores Chaser: couldn't parse hiscore page {}\n  length={} chars, <tr> tags={}, <table> found={}\n"
				+ "  endpoint-like strings in page: {}\n  snippet: {}",
			url, html.length(), trCount, t >= 0, hints, snippet);
	}

	private String get(HttpUrl url) throws IOException
	{
		throttle();
		Request request = new Request.Builder().url(url).build();
		try (Response response = http.newCall(request).execute())
		{
			if (response.code() == 404)
			{
				return null;
			}
			if (!response.isSuccessful())
			{
				throw new IOException("HTTP " + response.code() + " from " + url);
			}
			ResponseBody body = response.body();
			if (body == null)
			{
				throw new IOException("Empty response from " + url);
			}
			return body.string();
		}
	}

	private void throttle() throws IOException
	{
		long wait = lastRequest + MIN_GAP_MS - System.currentTimeMillis();
		if (wait > 0)
		{
			try
			{
				Thread.sleep(wait);
			}
			catch (InterruptedException e)
			{
				Thread.currentThread().interrupt();
				throw new IOException("Interrupted", e);
			}
		}
		lastRequest = System.currentTimeMillis();
	}

	private static String clean(String html)
	{
		return TAGS.matcher(html).replaceAll("")
			.replace("&nbsp;", " ")
			.replace('\u00a0', ' ')
			.replace("&amp;", "&")
			.replace("&#39;", "'")
			.replace("&quot;", "\"")
			.trim();
	}

	private static Long digits(String s)
	{
		String d = s.replaceAll("[^0-9]", "");
		return d.isEmpty() ? null : Long.parseLong(d);
	}
}
