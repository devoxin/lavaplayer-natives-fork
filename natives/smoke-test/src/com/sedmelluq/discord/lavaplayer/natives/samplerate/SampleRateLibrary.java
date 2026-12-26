package com.sedmelluq.discord.lavaplayer.natives.samplerate;

public class SampleRateLibrary {
    public native long create(int type, int channels);

    public native void destroy(long instance);

    public native void reset(long instance);

    public native int process(long instance, float[] in, int inOffset, int inLength, float[] out, int outOffset,
                              int outLength, boolean endOfInput, double sourceRatio, int[] progress);
}
