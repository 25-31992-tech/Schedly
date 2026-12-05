package com.scheduler.logic;

import java.util.List;

import com.scheduler.model.ExamEntry;
import com.scheduler.model.Person;
import com.scheduler.model.Room;
import com.scheduler.model.ScheduleEntry;
import com.scheduler.model.TimeSlot;

/**
 * POLYMORPHISM through an interface: anything that can fill in TBA exams.
 * The screen only knows this interface, so a smarter generator (e.g. one that
 * balances proctor workload) could replace RandomExamScheduler without
 * changing the screen at all.
 */
public interface SchedulingStrategy {

    /**
     * @param toPlace       TBA exams to assign a proctor, room and time slot
     * @param alreadyPlaced exams (and other entries) already on the board; never moved
     */
    GenerationResult schedule(List<ExamEntry> toPlace, List<? extends ScheduleEntry> alreadyPlaced,
                              List<Person> proctors, List<Room> rooms, List<TimeSlot> slots);
}
