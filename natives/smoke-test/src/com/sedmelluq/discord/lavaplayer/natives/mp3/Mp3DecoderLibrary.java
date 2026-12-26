package com.sedmelluq.discord.lavaplayer.natives.mp3;

import java.nio.ByteBuffer;
import java.nio.ShortBuffer;

public class Mp3DecoderLibrary {
    public native long create();

    public native void destroy(long instance);

    public native int decode(long instance, ByteBuffer directInput, int inputLength, ShortBuffer directOutput, int outputLengthInBytes);
}
