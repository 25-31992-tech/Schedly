package com.scheduler.logic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import com.scheduler.model.ExamEntry;
import com.scheduler.model.Person;
import com.scheduler.model.Room;
import com.scheduler.model.ScheduleEntry;
import com.scheduler.model.TimeSlot;

/**
 * Fills in TBA exams with a random proctor, room and time slot that break no rule.
 *
 * How it works, per exam:
 *  1. Keep only rooms big enough for the section.
 *  2. Shuffle the proctors, rooms and slots (that is the "random" part).
 *  3. Try combinations in that random order. Each try goes through ConflictChecker,
 *     the same rule used everywhere else. Stop at the first one that fits,
 *     or after MAX_ATTEMPTS tries (the retry limit).
 *  4. If nothing fits, the exam stays TBA and we say why.
 *
 * Biggest sections go first, because they have the fewest rooms that fit.
 * Limitation (stated in the documentation): this finds a VALID schedule, not
 * necessarily the best one. It never moves exams that are already scheduled.
 */
public class RandomExamScheduler implements SchedulingStrategy {

    /** Retry limit per exam. Big enough to try every combination for a school-sized dataset. */
    public static final int MAX_ATTEMPTS = 20_000;

    private final Random random;

    public RandomExamScheduler() {
        this(new Random());
    }

    /** For testing: a fixed seed gives the same "random" result every run. */
    public RandomExamScheduler(Random random) {
        this.random = random;
    }

    @Override
    public GenerationResult schedule(List<ExamEntry> toPlace, List<? extends ScheduleEntry> alreadyPlaced,
                                     List<Person> proctors, List<Room> rooms, List<TimeSlot> slots) {
        List<ScheduleEntry> board = new ArrayList<>(alreadyPlaced);
        List<ExamEntry> placed = new ArrayList<>();
        List<GenerationResult.Failure> failed = new ArrayList<>();

        List<ExamEntry> order = new ArrayList<>(toPlace);
        order.sort(Comparator.comparingInt((ExamEntry e) -> e.getSection().getStudentCount()).reversed());

        for (ExamEntry exam : order) {
            String reason = missingResource(exam, proctors, rooms, slots);
            ExamEntry result = reason == null ? tryToPlace(exam, board, proctors, rooms, slots) : null;
            if (result != null) {
                board.add(result);
                placed.add(result);
            } else {
                failed.add(new GenerationResult.Failure(exam, reason != null ? reason : explainBusy(exam, board, slots)));
            }
        }
        return new GenerationResult(placed, failed);
    }

    /** Explains a failure that no amount of retrying can fix. */
    private static String missingResource(ExamEntry exam, List<Person> proctors, List<Room> rooms,
                                          List<TimeSlot> slots) {
        if (proctors.isEmpty()) {
            return "there are no teachers to proctor";
        }
        if (slots.isEmpty()) {
            return "there are no time slots";
        }
        if (rooms.stream().noneMatch(r -> r.canFit(exam.getSection()))) {
            return "no room is big enough for " + exam.getSection().getName() + " ("
                    + exam.getSection().getStudentCount() + " students)";
        }
        return null;
    }

    /** Every combination was tried and failed: is it because the section itself is fully booked? */
    private static String explainBusy(ExamEntry exam, List<ScheduleEntry> board, List<TimeSlot> slots) {
        boolean sectionFull = slots.stream().allMatch(slot -> board.stream().anyMatch(other ->
                other instanceof ExamEntry o && o.getExamDate().equals(exam.getExamDate())
                        && o.getSection().getId() == exam.getSection().getId()
                        && o.getTimeSlot() != null && o.getTimeSlot().overlaps(slot)));
        if (sectionFull) {
            return exam.getSection().getName() + " already has an exam in every time slot that day";
        }
        return "every free proctor and big-enough room is already taken in the remaining time slots";
    }

    private ExamEntry tryToPlace(ExamEntry exam, List<ScheduleEntry> board,
                                 List<Person> proctors, List<Room> rooms, List<TimeSlot> slots) {
        List<Room> fitting = new ArrayList<>(rooms.stream().filter(r -> r.canFit(exam.getSection())).toList());
        List<Person> people = new ArrayList<>(proctors);
        List<TimeSlot> times = new ArrayList<>(slots);
        Collections.shuffle(fitting, random);
        Collections.shuffle(people, random);
        Collections.shuffle(times, random);

        int attempts = 0;
        for (TimeSlot slot : times) {
            for (Room room : fitting) {
                for (Person proctor : people) {
                    if (++attempts > MAX_ATTEMPTS) {
                        return null;
                    }
                    ExamEntry candidate = new ExamEntry(exam.getId(), exam.getSubject(), exam.getSection(),
                            proctor, room, exam.getExamDate(), slot);
                    if (ConflictChecker.isFree(candidate, board)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }
}
