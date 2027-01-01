/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** The newest questions first, kept in a file so that an answer survives closing ZAP. */
class TaskStore {

    static final int MAX_TASKS = 50;

    private static final Logger LOGGER = LogManager.getLogger(TaskStore.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Path file;
    private final List<ResearchTask> tasks = new ArrayList<>();

    TaskStore(Path file) {
        this.file = file;
        if (Files.exists(file)) {
            try {
                tasks.addAll(
                        MAPPER.readValue(
                                file.toFile(), new TypeReference<List<ResearchTask>>() {}));
            } catch (IOException e) {
                LOGGER.warn("Failed to read the saved questions in {}", file, e);
            }
        }
    }

    synchronized List<ResearchTask> getAll() {
        return List.copyOf(tasks);
    }

    synchronized void add(ResearchTask task) {
        tasks.add(0, task);
        if (tasks.size() > MAX_TASKS) {
            tasks.remove(tasks.size() - 1);
        }
        write();
    }

    /** Does nothing when the task was removed in the meantime. */
    synchronized void update(ResearchTask task) {
        for (int i = 0; i < tasks.size(); i++) {
            ResearchTask current = tasks.get(i);
            if (current.id().equals(task.id())) {
                if (!current.equals(task)) {
                    tasks.set(i, task);
                    write();
                }
                return;
            }
        }
    }

    synchronized void remove(String id) {
        if (tasks.removeIf(task -> task.id().equals(id))) {
            write();
        }
    }

    private void write() {
        try {
            Files.createDirectories(file.getParent());
            Path part = file.resolveSibling(file.getFileName() + ".part");
            MAPPER.writeValue(part.toFile(), tasks);
            Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.warn("Failed to save the questions in {}", file, e);
        }
    }
}
