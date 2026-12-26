cmake_minimum_required(VERSION 3.10)
project(samplerate C)

if(${CMAKE_C_COMPILER_ID} STREQUAL "MSVC")
	set(CMAKE_C_FLAGS_RELEASE "/MT")
endif()

# config.h (PACKAGE, VERSION, ...) lives next to this file
include_directories(.)
add_library(samplerate src/samplerate.c src/src_linear.c src/src_sinc.c src/src_zoh.c)
