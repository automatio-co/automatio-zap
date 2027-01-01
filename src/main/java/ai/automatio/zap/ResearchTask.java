/*
 * Copyright (c) 2027 Automatio OÜ
 *
 * SPDX-License-Identifier: MIT
 */
package ai.automatio.zap;

import ai.automatio.zap.AutomatioClient.Reply;
import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * A question and what became of it.
 *
 * @param goal what is sent, {@code null} once the server has it
 * @param jobId the server's id, {@code null} until the server has the question
 * @param messageKey the message to show while there is no answer, {@code null} for none
 */
record ResearchTask(
        String id,
        long createdAt,
        String question,
        String goal,
        String jobId,
        State state,
        String answer,
        int credits,
        String messageKey,
        String messageDetail) {

    enum State {
        RUNNING,
        DONE,
        FAILED
    }

    static ResearchTask create(String id, long createdAt, String question, String goal) {
        return new ResearchTask(
                id, createdAt, question, goal, null, State.RUNNING, null, 0, null, null);
    }

    @JsonIgnore
    boolean isRunning() {
        return state == State.RUNNING;
    }

    ResearchTask after(Reply reply) {
        if (reply instanceof Reply.Running running) {
            return new ResearchTask(
                    id, createdAt, question, null, running.jobId(), state, null, 0, null, null);
        }
        if (reply instanceof Reply.Done done) {
            return new ResearchTask(
                    id,
                    createdAt,
                    question,
                    null,
                    done.jobId(),
                    State.DONE,
                    done.answer(),
                    done.credits(),
                    null,
                    null);
        }
        if (reply instanceof Reply.Later later) {
            return new ResearchTask(
                    id,
                    createdAt,
                    question,
                    goal,
                    jobId,
                    state,
                    null,
                    0,
                    later.messageKey(),
                    later.detail());
        }
        Reply.Failed failed = (Reply.Failed) reply;
        return new ResearchTask(
                id,
                createdAt,
                question,
                null,
                jobId,
                State.FAILED,
                null,
                0,
                failed.messageKey(),
                failed.detail());
    }
}
