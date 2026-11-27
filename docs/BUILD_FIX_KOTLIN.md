# Android build fix: Kotlin metadata

The first Android Studio build exposed a dependency-version mismatch:

```text
binary version is 2.4.0, expected version is 2.0.0
```

Firebase AI Logic and its ML Kit/Play Services dependencies now resolve
libraries compiled with Kotlin 2.4 metadata. The project was originally on
Kotlin 2.0.21 and KSP `2.0.21-1.0.28`, so KSP failed before compiling app code.

The version catalog now aligns the toolchain:

- Kotlin: `2.4.0`
- KSP: `2.0.21-1.0.28` while this project remains on AGP `8.7.3`; newer KSP
  releases call Android Gradle Plugin APIs that are unavailable in AGP 8.7.
- Coroutines: `1.11.0`

In Android Studio, use **Sync Project with Gradle Files**, then run the `app`
configuration again. Do not use the AGP Upgrade Assistant for this fix.
