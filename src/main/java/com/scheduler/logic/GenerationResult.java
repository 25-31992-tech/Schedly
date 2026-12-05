package com.scheduler.logic;

import java.util.List;

import com.scheduler.model.ExamEntry;

/**
 * What the generator did: exams it placed, and exams it could not place with the reason.
 * (A record: Java writes the constructor, getters, equals and toString for us.)
 */
public record GenerationResult(List<ExamEntry> placed, List<Failure> failed) {

    /** One exam that stays TBA, and why. */
    public record Failure(ExamEntry exam, String reason) { }

    public boolean allPlaced() {
        return failed.isEmpty();
    }
}
