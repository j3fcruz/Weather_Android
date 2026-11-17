# Pure-Kotlin verification harness

Used to compile and run the Android-independent logic when no Gradle/Android SDK was available. **Not part of the app build.**

1. Get `kotlinc` 2.0.21 (e.g. the GitHub release zip) and put it on PATH.
2. Copy these files, plus the unmodified project sources listed in `docs/VERIFICATION.md`, into one `src/` folder:
   `core/common/*.kt`, `domain/Models.kt`, `domain/Alerts.kt`, `core/network/Dtos.kt`, `core/network/OpenMeteoMapper.kt`,
   the `OpenMeteoParams` object from `Apis.kt`, the `AppSettings` class from `SettingsRepository.kt`, `stepThreshold` from
   `SettingsScreen.kt`, and the test files `Fixtures.kt`, `UnitsAndCodesTest.kt`, `AlertsAndResolverTest.kt`, `SettingsLogicTest.kt`.
3. `kotlinc -d out.jar src/*.kt` then
   `java -cp out.jar:kotlin-stdlib.jar RunnerKt dev.patronhubdevs.weather.core.UnitsAndCodesTest harness.HarnessMapperTest dev.patronhubdevs.weather.domain.AlertsAndResolverTest dev.patronhubdevs.weather.feature.SettingsLogicTest`

Real builds should use `./gradlew :app:testDebugUnitTest` instead.
