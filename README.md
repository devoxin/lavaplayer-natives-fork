# lavaplayer-natives
Native libraries for Lavaplayer

## Building

The natives are built, smoke tested and packaged by the [Build Natives](.github/workflows/build-natives.yml) workflow
for every target in `natives-publish/src/main/resources/natives`:

| Target               | Built on / with                          | Smoke tested on              |
|----------------------|------------------------------------------|------------------------------|
| `linux-x86-64`       | ubuntu-latest                            | ubuntu-latest                |
| `linux-x86`          | ubuntu-latest, i686 cross-compiler       | i386 Debian container        |
| `linux-arm` (armhf)  | ubuntu-latest, armhf cross-compiler      | armv7 Debian container (QEMU)|
| `linux-aarch64`      | ubuntu-latest, aarch64 cross-compiler    | ubuntu-24.04-arm             |
| `linux-musl-x86-64`  | ubuntu-latest, musl-gcc                  | Alpine container             |
| `linux-musl-aarch64` | ubuntu-latest, Zig                       | Alpine container (arm64)     |
| `darwin` (universal) | macos-26-intel (arm64 cross-compiled), merged (lipo) | macos-26-intel and macos-26 |
| `win-x86-64`         | windows-latest, MSYS2 UCRT64 gcc         | windows-latest               |

Every dependency is built from source with CMake and linked statically into the connector
(Windows included: `libmpg123-0.dll` is no longer shipped). Dependency versions are in
[`natives/versions.properties`](natives/versions.properties).

The result is uploaded as the `natives-resources` artifact. Running the workflow by hand with `commit` enabled also
commits the tested natives to `natives-publish` on that branch, from where JitPack publishes them.

The smoke test (`natives/smoke-test`) loads the library and calls into every bundled library, including the fork's
`OpusEncoderLibrary.configure` and `AacDecoderLibrary.configure(long, byte[])`.

### Locally

Requires CMake >= 3.27, a C/C++ compiler and JDK 8-11 (for the Gradle wrapper):

```sh
./gradlew :natives:compileNatives
```

builds the connector for the current machine into `natives/dist/<target>` and copies it to `natives-publish`.
