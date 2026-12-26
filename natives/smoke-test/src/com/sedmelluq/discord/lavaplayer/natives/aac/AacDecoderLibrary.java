package com.sedmelluq.discord.lavaplayer.natives.aac;

import java.nio.ByteBuffer;
import java.nio.ShortBuffer;

public class AacDecoderLibrary {
    public native long create(int transportType);

    public native void destroy(long instance);

    public native int configure(long instance, byte[] config);

    public native int fill(long instance, ByteBuffer directBuffer, int offset, int length);

    public native int decode(long instance, ShortBuffer directBuffer, int length, boolean flush);

    public native long getStreamInfo(long instance);
}
