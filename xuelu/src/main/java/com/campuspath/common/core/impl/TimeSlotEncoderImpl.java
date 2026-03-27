package com.campuspath.common.core.impl;

import com.campuspath.common.core.TimeSlotEncoder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implements TimeSlotEncoder using java.util.BitSet (84 bits: 7 days × 12 periods).
 *
 * Bit-position formula: bitIndex = (dayIndex * 12) + (periodIndex - 1)
 *   dayIndex  : 0=周一, 1=周二, 2=周三, 3=周四, 4=周五, 5=周六, 6=周日
 *   periodIndex: 1-12
 *
 * Canonical string format:
 *   Single block : "周一1-2节"
 *   Multi-block  : "周一1-2节,周三9-12节"
 *
 * DB persistence: serialize() / deserialize() convert BitSet ↔ 84-char '0'/'1' string.
 *
 * Requirements: 2.3, 6.1, 6.2, 6.3
 */
@Component
public class TimeSlotEncoderImpl implements TimeSlotEncoder {

    // ── Constants ─────────────────────────────────────────────────────────────

    private static final int PERIODS_PER_DAY = 12;
    private static final int TOTAL_BITS      = 7 * PERIODS_PER_DAY; // 84

    /** Matches one time block: "周一1-2节" or "周三9节" */
    private static final Pattern BLOCK_PATTERN =
            Pattern.compile("(周[一二三四五六日])(\\d+)(?:-(\\d+))?节");

    private static final Map<String, Integer> DAY_INDEX = Map.of(
            "周一", 0, "周二", 1, "周三", 2, "周四", 3,
            "周五", 4, "周六", 5, "周日", 6
    );

    private static final String[] DAY_NAMES =
            {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    // ── encode ────────────────────────────────────────────────────────────────

    /**
     * Converts a canonical time description string to a BitSet.
     * Supports comma-separated multiple blocks, e.g. "周一1-2节,周三9-12节".
     *
     * @throws IllegalArgumentException if no valid time blocks are found
     */
    @Override
    public BitSet encode(String timeDescription) {
        if (timeDescription == null || timeDescription.isBlank()) {
            throw new IllegalArgumentException("timeDescription must not be blank");
        }

        BitSet bitSet = new BitSet(TOTAL_BITS);
        Matcher matcher = BLOCK_PATTERN.matcher(timeDescription);
        boolean found = false;

        while (matcher.find()) {
            found = true;
            String dayName    = matcher.group(1);
            int startPeriod   = Integer.parseInt(matcher.group(2));
            int endPeriod     = matcher.group(3) != null
                    ? Integer.parseInt(matcher.group(3))
                    : startPeriod;

            int dayIdx = DAY_INDEX.get(dayName);
            for (int p = startPeriod; p <= endPeriod; p++) {
                int bitIndex = (dayIdx * PERIODS_PER_DAY) + (p - 1);
                bitSet.set(bitIndex);
            }
        }

        if (!found) {
            throw new IllegalArgumentException(
                    "No valid time blocks found in: \"" + timeDescription + "\"");
        }
        return bitSet;
    }

    // ── decode ────────────────────────────────────────────────────────────────

    /**
     * Converts a BitSet back to a canonical time description string.
     * Contiguous periods within the same day are merged (e.g. bits for 9,10,11,12 → "9-12节").
     * Multiple day-groups are joined with commas.
     *
     * @return canonical string, or "" if BitSet is empty
     */
    @Override
    public String decode(BitSet bitmask) {
        if (bitmask == null || bitmask.isEmpty()) {
            return "";
        }

        List<String> blocks = new ArrayList<>();

        for (int dayIdx = 0; dayIdx < DAY_NAMES.length; dayIdx++) {
            List<Integer> periods = new ArrayList<>();
            for (int p = 1; p <= PERIODS_PER_DAY; p++) {
                int bitIndex = (dayIdx * PERIODS_PER_DAY) + (p - 1);
                if (bitmask.get(bitIndex)) {
                    periods.add(p);
                }
            }
            if (!periods.isEmpty()) {
                blocks.addAll(mergeRuns(DAY_NAMES[dayIdx], periods));
            }
        }

        return String.join(",", blocks);
    }

    // ── serialize / deserialize ───────────────────────────────────────────────

    /**
     * Serializes a BitSet to a fixed-length 84-char binary string ('0'/'1') for MySQL storage.
     * Index 0 is the leftmost character.
     */
    @Override
    public String serialize(BitSet bitmask) {
        StringBuilder sb = new StringBuilder(TOTAL_BITS);
        for (int i = 0; i < TOTAL_BITS; i++) {
            sb.append(bitmask != null && bitmask.get(i) ? '1' : '0');
        }
        return sb.toString();
    }

    /**
     * Deserializes an 84-char binary string back to a BitSet.
     *
     * @throws IllegalArgumentException if the string length is not 84
     */
    @Override
    public BitSet deserialize(String serialized) {
        if (serialized == null || serialized.length() != TOTAL_BITS) {
            throw new IllegalArgumentException(
                    "Serialized bitmask must be exactly " + TOTAL_BITS + " characters, got: "
                    + (serialized == null ? "null" : serialized.length()));
        }
        BitSet bitSet = new BitSet(TOTAL_BITS);
        for (int i = 0; i < TOTAL_BITS; i++) {
            if (serialized.charAt(i) == '1') {
                bitSet.set(i);
            }
        }
        return bitSet;
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /** Merges a sorted list of period numbers into canonical block strings for one day. */
    private List<String> mergeRuns(String dayName, List<Integer> periods) {
        List<String> result = new ArrayList<>();
        int runStart = periods.get(0);
        int runEnd   = periods.get(0);

        for (int i = 1; i < periods.size(); i++) {
            int p = periods.get(i);
            if (p == runEnd + 1) {
                runEnd = p;
            } else {
                result.add(formatBlock(dayName, runStart, runEnd));
                runStart = p;
                runEnd   = p;
            }
        }
        result.add(formatBlock(dayName, runStart, runEnd));
        return result;
    }

    /** Formats a single block: "周一1节" or "周一1-2节" */
    private String formatBlock(String dayName, int start, int end) {
        return start == end
                ? dayName + start + "节"
                : dayName + start + "-" + end + "节";
    }
}
