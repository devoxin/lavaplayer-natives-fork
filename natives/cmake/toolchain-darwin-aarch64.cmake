# Apple Silicon (arm64) build on an Intel Mac: Apple's clang & SDK target arm64 directly.
# CMAKE_SYSTEM_PROCESSOR makes opus pick its ARM/NEON code; mpg123 detects arm64 from the compiler.
set(CMAKE_SYSTEM_NAME Darwin)
set(CMAKE_SYSTEM_PROCESSOR arm64)
set(CMAKE_OSX_ARCHITECTURES arm64 CACHE STRING "")
