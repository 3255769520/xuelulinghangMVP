package com.campuspath.model.dto;

import com.campuspath.model.entity.CourseDictionary;

import java.math.BigDecimal;
import java.util.BitSet;
import java.util.List;

/**
 * Lightweight, immutable view of a CourseDictionary with its BitSet pre-computed.
 *
 * Built once in the service layer (after DB fetch) by iterating the CourseDictionary
 * list exactly once. The scheduling engine works exclusively with CourseView objects,
 * performing zero string-to-BitSet conversions during the scheduling loop.
 *
 * This eliminates repeated allocation of temporary BitSet objects inside the tight
 * scheduling loop and prevents GC pressure across hundreds of elective candidates.
 *
 * Requirements: 2.3, 3.3, 4.1
 */
public record CourseView(
        Long id,
        String courseCode,
        String courseName,
        String teacherName,
        BigDecimal credit,
        String courseType,       // "MANDATORY" | "ELECTIVE"
        String timeDescription,
        BitSet bitSetMask        // pre-computed once; never null
) {
    /**
     * Factory: converts a CourseDictionary list to CourseView list in a single pass.
     * Call this once after fetching from DB, before entering the scheduling loop.
     *
     * @param courses    raw DB entities
     * @param maskStr84  function to deserialize the 84-char string → BitSet
     *                   (pass TimeSlotEncoder::deserialize)
     */
    public static List<CourseView> fromList(
            List<CourseDictionary> courses,
            java.util.function.Function<String, BitSet> deserialize) {

        return courses.stream()
                .map(c -> new CourseView(
                        c.getId(),
                        c.getCourseCode(),
                        c.getCourseName(),
                        c.getTeacherName(),
                        c.getCredit(),
                        c.getCourseType(),
                        c.getTimeDescription(),
                        deserialize.apply(
                                c.getTimeSlotMaskStr() != null ? c.getTimeSlotMaskStr()
                                        : "0".repeat(84))
                ))
                .toList();
    }

    /** Convenience: true if this course's time slots overlap with the given accumulated mask. */
    public boolean conflictsWith(BitSet accumulated) {
        return accumulated.intersects(this.bitSetMask);
    }
}
