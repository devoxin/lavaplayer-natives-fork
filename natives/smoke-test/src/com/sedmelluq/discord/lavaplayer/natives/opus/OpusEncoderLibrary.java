package com.sedmelluq.discord.lavaplayer.natives.opus;

import java.nio.ByteBuffer;
import java.nio.ShortBuffer;

public class OpusEncoderLibrary {
    public native long create(int sampleRate, int channels, int application, int quality);

    public native int configure(long instance, int request, int value);

    public native int encode(long instance, ShortBuffer directInput, int frameSize, ByteBuffer directOutput, int outputCapacity);

    public native void destroy(long instance);
}
