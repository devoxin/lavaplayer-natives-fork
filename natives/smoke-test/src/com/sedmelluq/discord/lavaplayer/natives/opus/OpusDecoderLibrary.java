package com.sedmelluq.discord.lavaplayer.natives.opus;

import java.nio.ByteBuffer;
import java.nio.ShortBuffer;

public class OpusDecoderLibrary {
    public native long create(int sampleRate, int channels);

    public native int decode(long instance, ByteBuffer directInput, int inputSize, ShortBuffer directOutput, int frameSize);

    public native void destroy(long instance);
}
