cmake_minimum_required(VERSION 3.27)
project(lpnatives C)

# Stay on C17: GCC 15 defaults to C23, where glibc >= 2.38 headers redirect
# scanf/strtol to __isoc23_* symbols, which raises the required glibc to 2.38
set(CMAKE_C_STANDARD 17)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_C_EXTENSIONS ON)

# Every library is linked statically into the connector, which is the only shared library
set(BUILD_SHARED_LIBS OFF)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
if(NOT MSVC)
	# Lets the connector link drop everything it does not use (--gc-sections / -dead_strip)
	add_compile_options(-ffunction-sections -fdata-sections)
endif()

# opus picks its SIMD code by CMAKE_SYSTEM_PROCESSOR, which stays empty when CMake cannot read the
# processor from the environment (seen with MSYS2), so fall back to the compiler's target triple
if(NOT CMAKE_SYSTEM_PROCESSOR AND NOT MSVC)
	execute_process(COMMAND "${CMAKE_C_COMPILER}" -dumpmachine OUTPUT_VARIABLE target_triple OUTPUT_STRIP_TRAILING_WHITESPACE)
	string(REGEX REPLACE "-.*" "" CMAKE_SYSTEM_PROCESSOR "${target_triple}")
	message(STATUS "CMAKE_SYSTEM_PROCESSOR is empty, using ${CMAKE_SYSTEM_PROCESSOR} from ${target_triple}")
endif()

# Let the dependencies' option() calls take the values set below
set(CMAKE_POLICY_DEFAULT_CMP0077 NEW)

# Replace text in a downloaded dependency source file; fails if the text is gone (e.g. after an update)
function(patch_dependency file from to)
	set(path "${CMAKE_CURRENT_SOURCE_DIR}/${file}")
	file(READ "${path}" content)
	string(FIND "${content}" "${from}" found)
	if(NOT found EQUAL -1)
		string(REPLACE "${from}" "${to}" content "${content}")
		file(WRITE "${path}" "${content}")
	else()
		string(FIND "${content}" "${to}" patched)
		if(patched EQUAL -1)
			message(FATAL_ERROR "'${from}' not found in ${path}, check whether the patch is still needed")
		endif()
	endif()
endfunction()

# The libraries link libm, which on glibc ties the connector's math functions to the newest symbol versions of the
# build machine (exp@GLIBC_2.29, sqrtf@GLIBC_2.43, ...). Leave them unversioned like before; the JVM has libm loaded.
function(drop_libm_link target)
	get_target_property(libs ${target} INTERFACE_LINK_LIBRARIES)
	if(libs)
		list(FILTER libs EXCLUDE REGEX "(^|:)m>*$")
		set_target_properties(${target} PROPERTIES INTERFACE_LINK_LIBRARIES "${libs}")
	endif()
endfunction()

# --- opus -------------------------------------------------------------------
# Only the library: no programs, tests or install rules. DRED, OSCE & co. stay off (their defaults).
# The encoder settings exposed to Java (OpusEncoderLibrary.configure) are plain opus_encoder_ctl calls
# and need no build options.
set(OPUS_BUILD_PROGRAMS OFF)
set(OPUS_BUILD_TESTING OFF)
set(OPUS_INSTALL_PKG_CONFIG_MODULE OFF)
set(OPUS_INSTALL_CMAKE_CONFIG_MODULE OFF)
if(CMAKE_SYSTEM_PROCESSOR MATCHES "^(aarch64|arm64|ARM64)$")
	# Every 64 bit ARM CPU has NEON. opus only presumes it for "aarch64" and has no runtime NEON detection on macOS.
	set(OPUS_PRESUME_NEON ON)
endif()

add_subdirectory(opus/opus EXCLUDE_FROM_ALL)
drop_libm_link(opus)

if(CMAKE_SYSTEM_PROCESSOR MATCHES "^arm" AND NOT CMAKE_SYSTEM_PROCESSOR STREQUAL "arm64" AND NOT MSVC)
	# opus' CMake build does not add -mfpu=neon to its NEON sources on 32 bit ARM, which fails
	# when the target does not have NEON by default (linux-arm). Runtime detection picks them only on NEON CPUs.
	include(CheckCSourceCompiles)
	check_c_source_compiles("#include <arm_neon.h>
		int main(void) { float32x4_t a = vdupq_n_f32(1.0f); return (int) vgetq_lane_f32(vaddq_f32(a, a), 0); }"
		NEON_WITHOUT_FLAGS)
	if(NOT NEON_WITHOUT_FLAGS)
		get_target_property(opus_sources opus SOURCES)
		list(FILTER opus_sources INCLUDE REGEX "/arm/[^/]*_neon(_intr)?\\.c$")
		list(TRANSFORM opus_sources PREPEND "${CMAKE_CURRENT_SOURCE_DIR}/opus/opus/" REGEX "^[^/]")
		set_source_files_properties(${opus_sources} DIRECTORY opus/opus PROPERTIES COMPILE_OPTIONS "-mfpu=neon")
	endif()
endif()

# --- mpg123 -----------------------------------------------------------------
# mpg123's CMake port asks the build machine, not the target, whether there is an FPU and SSE.
# Every target we build for has both, so pin them instead of depending on the CI runner.
patch_dependency(mp3/mpg123/ports/cmake/src/CMakeLists.txt
	"cmake_host_system_information(RESULT HAVE_FPU QUERY HAS_FPU)" "set(HAVE_FPU 1)")
patch_dependency(mp3/mpg123/ports/cmake/src/libmpg123/CMakeLists.txt
	"cmake_host_system_information(RESULT HAVE_SSE QUERY HAS_SSE)" "set(HAVE_SSE 1)")

# Only libmpg123 itself, with its default feature set (same as the previous ./configure builds)
set(BUILD_LIBOUT123 OFF)
set(BUILD_PROGRAMS OFF)
add_subdirectory(mp3/mpg123/ports/cmake EXCLUDE_FROM_ALL)
drop_libm_link(libmpg123)

# --- the rest, built with our own CMake files --------------------------------
add_subdirectory(samplerate)
add_subdirectory(fdk-aac)
add_subdirectory(vorbis)
add_subdirectory(connector)
