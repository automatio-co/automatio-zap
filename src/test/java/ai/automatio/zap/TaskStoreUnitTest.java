/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ai.automatio.zap.AutomatioClient.Reply;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TaskStoreUnitTest {

    @TempDir Path dir;

    private static ResearchTask task(String id) {
        return ResearchTask.create(id, 1, "Why?", "Why?\n\ntext");
    }

    @Test
    void shouldReadWhatItWrote() {
        Path file = dir.resolve("new/questions.json");
        TaskStore store = new TaskStore(file);
        store.add(task("a"));
        store.add(task("b"));
        store.add(task("c"));
        store.update(task("a").after(new Reply.Running("j1")));
        store.update(task("b").after(new Reply.Done("j2", "Därum …", 9)));
        store.remove("c");
        store.update(task("c").after(new Reply.Running("j3")));
        assertEquals(store.getAll(), new TaskStore(file).getAll());
        assertEquals(2, store.getAll().size());
        assertEquals("j1", store.getAll().get(1).jobId());
    }

    @Test
    void shouldKeepTheNewestQuestions() {
        TaskStore store = new TaskStore(dir.resolve("questions.json"));
        for (int i = 0; i <= TaskStore.MAX_TASKS; i++) {
            store.add(task("t" + i));
        }
        assertEquals(TaskStore.MAX_TASKS, store.getAll().size());
        assertEquals("t" + TaskStore.MAX_TASKS, store.getAll().get(0).id());
    }

    @Test
    void shouldStartEmptyWhenTheFileIsBroken() throws Exception {
        Path file = Files.writeString(dir.resolve("questions.json"), "[{");
        assertTrue(new TaskStore(file).getAll().isEmpty());
    }

    @Test
    void shouldKeepTheQuestionUntilTheServerHasIt() {
        ResearchTask later = task("a").after(new Reply.Later("automatio.error.busy", ""));
        assertEquals("Why?\n\ntext", later.goal());
        assertTrue(later.isRunning());
        ResearchTask running = later.after(new Reply.Running("j"));
        assertEquals(null, running.goal());
        assertEquals(null, running.messageKey());
        assertEquals("j", running.after(new Reply.Later("automatio.error.busy", "")).jobId());
    }
}
