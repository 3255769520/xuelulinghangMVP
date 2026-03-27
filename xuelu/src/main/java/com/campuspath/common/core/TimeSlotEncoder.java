package com.campuspath.common.core;

import java.util.BitSet;

/**
 * Converts human-readable time description strings to/from BitSet.
 * Bit-position formula: bitIndex = (dayIndex * 12) + (periodIndex - 1)
 * Requirements: 2.3, 6.1, 6.2, 6.3
 */
public interface TimeSlotEncoder {

    BitSet encode(String timeDescription);

    String decode(BitSet bitmask);

    String serialize(BitSet bitmask);

    BitSet deserialize(String serialized);
}
