package com.sedmelluq.discord.lavaplayer.natives.vorbis;

public class VorbisDecoderLibrary {
    public native long create();

    public native void destroy(long instance);
}
