/*
 * Copyright 2026 Yassine Safraoui.
 *
 * Based on Morphe Patches, https://github.com/MorpheApp/morphe-patches
 * See the included NOTICE file for GPLv3 Section 7 terms that apply to this code.
 */

package app.yassine.extension.youtube.livecalendar;

/**
 * Reads single fields of a protobuf message, so the patch needs no protobuf library.
 */
final class ProtoMessage {
    private static final int VARINT = 0;
    private static final int FIXED_64 = 1;
    private static final int BYTES = 2;
    private static final int FIXED_32 = 5;

    private final byte[] message;
    private int position;

    private ProtoMessage(byte[] message) {
        this.message = message;
    }

    /**
     * Nested messages are not searched.
     *
     * @return The string, bytes or message of the field, or null if the message does not have it.
     */
    static byte[] getField(byte[] message, int field) {
        return new ProtoMessage(message).find(field);
    }

    private byte[] find(int field) {
        while (position < message.length) {
            final long tag = readVarint();
            switch ((int) (tag & 7)) {
                case VARINT -> readVarint();
                case FIXED_64 -> skip(8);
                case FIXED_32 -> skip(4);
                case BYTES -> {
                    final int length = (int) readVarint();
                    final int valueStart = position;
                    skip(length);
                    if (tag >>> 3 == field) {
                        byte[] value = new byte[length];
                        System.arraycopy(message, valueStart, value, 0, length);
                        return value;
                    }
                }
                default -> {
                    return null;
                }
            }
        }
        return null;
    }

    private long readVarint() {
        long value = 0;
        for (int shift = 0; shift < 64; shift += 7) {
            if (position >= message.length) throw new IllegalArgumentException("Truncated message");
            final byte next = message[position++];
            value |= (long) (next & 0x7F) << shift;
            if (next >= 0) return value;
        }
        throw new IllegalArgumentException("Malformed number");
    }

    private void skip(int count) {
        if (count < 0 || count > message.length - position) {
            throw new IllegalArgumentException("Truncated message");
        }
        position += count;
    }
}
