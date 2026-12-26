package com.sedmelluq.discord.lavaplayer.natives.statistics;

public class CpuStatisticsLibrary {
    public native void getSystemTimes(long[] timingArray);
}
