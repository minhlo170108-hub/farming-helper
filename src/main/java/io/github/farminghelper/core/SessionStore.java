package io.github.farminghelper.core;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/** Keeps finished sessions in a text file, one session per line. */
public final class SessionStore {
	private static final Gson GSON = new Gson();
	private final Path file;

	public SessionStore(Path file) {
		this.file = file;
	}

	public void add(SessionSummary session) throws IOException {
		Files.createDirectories(file.toAbsolutePath().getParent());
		Files.writeString(file, GSON.toJson(session) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE,
				StandardOpenOption.APPEND);
	}

	/** All sessions, oldest first. A damaged line is skipped, so it cannot hide the rest. */
	public List<SessionSummary> all() throws IOException {
		List<SessionSummary> sessions = new ArrayList<>();
		if (!Files.exists(file)) return sessions;
		for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
			try {
				SessionSummary session = GSON.fromJson(line, SessionSummary.class);
				if (session != null && session.crop() != null) sessions.add(session);
			} catch (JsonParseException damaged) {
				// Skip this line.
			}
		}
		return sessions;
	}
}
