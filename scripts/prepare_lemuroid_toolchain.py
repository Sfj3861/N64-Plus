#!/usr/bin/env python3
"""Align the upstream Lemuroid build with Android API 36 and AGP 8.13.2."""
from pathlib import Path
import re

deps = Path("buildSrc/src/main/java/deps.kt")
root = Path("build.gradle.kts")

def replace_required(path: Path, old: str, new: str) -> None:
    content = path.read_text(encoding="utf-8")
    count = content.count(old)
    if count != 1:
        raise SystemExit(f"{path}: expected exactly one occurrence of {old!r}, found {count}")
    path.write_text(content.replace(old, new, 1), encoding="utf-8")

replace_required(deps, "const val compileSdkVersion = 35", "const val compileSdkVersion = 36")
replace_required(deps, "const val minSdkVersion     = 23", "const val minSdkVersion     = 24")
replace_required(deps, 'const val buildToolsVersion = "34.0.0"', 'const val buildToolsVersion = "36.0.0"')
replace_required(deps, 'const val kotlin          = "2.0.21"', 'const val kotlin          = "2.2.21"')
replace_required(deps, 'const val android = "com.android.tools.build:gradle:8.4.0"', 'const val android = "com.android.tools.build:gradle:8.13.2"')

replace_required(root, 'id("com.android.test") version "8.7.1" apply false', 'id("com.android.test") version "8.13.2" apply false')
replace_required(root, 'id("com.android.application") version "8.4.0" apply false', 'id("com.android.application") version "8.13.2" apply false')
replace_required(root, 'id("com.android.application") version "8.13.2" apply false', 'id("com.android.application") version "8.13.2" apply false\n    id("com.android.library") version "8.13.2" apply false')
replace_required(root, 'id("org.jetbrains.kotlin.plugin.serialization") version "1.4.0"', 'id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21" apply false')

app = Path("lemuroid-app/build.gradle.kts")
app_source = app.read_text(encoding="utf-8")

# Dolphin's Android frontend and current AndroidX dependencies require API 37.
# Keep desugaring enabled on the host application as required by the library.
if "compileOptions {" not in app_source:
    app_source = app_source.replace(
        "android {",
        """android {
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
""",
        1,
    )
elif "isCoreLibraryDesugaringEnabled = true" not in app_source:
    app_source = re.sub(
        r"(?ms)(compileOptions\s*\{)",
        r"\1\n        isCoreLibraryDesugaringEnabled = true",
        app_source,
        count=1,
    )
if "coreLibraryDesugaring(" not in app_source:
    app_source = app_source.replace(
        "dependencies {",
        'dependencies {\n    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")',
        1,
    )
# AGP 9 removed the legacy ProGuard defaults file. Use the optimized
# default ruleset; retain Dolphin's own explicit -dontobfuscate separately.
old_proguard = 'getDefaultProguardFile("proguard-android.txt")'
if app_source.count(old_proguard) != 1:
    raise SystemExit(f"{app}: expected one legacy proguard-android.txt reference")
app_source = app_source.replace(
    old_proguard,
    'getDefaultProguardFile("proguard-android-optimize.txt")',
    1,
)
old_plugin = 'id("kotlinx-serialization")'
if app_source.count(old_plugin) != 1:
    raise SystemExit(f"{app}: expected one legacy serialization plugin declaration")
app_source = app_source.replace(old_plugin, 'id("org.jetbrains.kotlin.plugin.serialization")', 1)
old_compose_options = '''    composeOptions {
        kotlinCompilerExtensionVersion = deps.versions.kotlinExtension
    }

'''
if app_source.count(old_compose_options) != 1:
    raise SystemExit(f"{app}: expected one legacy composeOptions block")
app_source = app_source.replace(old_compose_options, "", 1)

# AGP 9 disables generated resource values by default. Lemuroid declares
# resValue() entries for the debug and release build types, so explicitly
# enable the feature before Gradle configures :lemuroid-app.
build_features_pattern = re.compile(r"(?ms)^(?P<indent>[ \t]*)buildFeatures\s*\{(?P<body>.*?)^(?P=indent)\}")
build_features_matches = list(build_features_pattern.finditer(app_source))
if len(build_features_matches) != 1:
    raise SystemExit(f"{app}: expected exactly one buildFeatures block, found {len(build_features_matches)}")
if not re.search(r"(?m)^\s*resValues\s*=", build_features_matches[0].group("body")):
    match = build_features_matches[0]
    replacement = match.group(0)[:-1] + "        resValues = true\n" + match.group("indent") + "}"
    app_source = app_source[:match.start()] + replacement + app_source[match.end():]
app.write_text(app_source, encoding="utf-8")

# Kotlin 2.2 makes the old android.kotlinOptions.jvmTarget setter an error.
# Migrate every Kotlin-enabled Lemuroid module to the typed compilerOptions DSL.
kotlin_build_files = [
    Path("baselineprofile/build.gradle.kts"),
    Path("retrograde-util/build.gradle.kts"),
    Path("lemuroid-touchinput/build.gradle.kts"),
    Path("lemuroid-app-ext-play/build.gradle.kts"),
    Path("lemuroid-app-ext-free/build.gradle.kts"),
    Path("retrograde-app-shared/build.gradle.kts"),
    Path("lemuroid-metadata-libretro-db/build.gradle.kts"),
    Path("lemuroid-app/build.gradle.kts"),
    Path("lemuroid-cores/bundled-cores/build.gradle.kts"),
]

options_pattern = re.compile(
    r"(?ms)^(?P<indent>[ \t]*)kotlinOptions\s*\{\s*\n.*?^(?P=indent)\}\s*\n?"
)
compose_pattern = re.compile(
    r"(?ms)^(?P<indent>[ \t]*)composeOptions\s*\{\s*\n.*?^(?P=indent)\}\s*\n?"
)

for gradle_file in kotlin_build_files:
    source = gradle_file.read_text(encoding="utf-8")
    if "kotlinOptions" not in source:
        continue

    compiler_args = []
    matched_target = [False]

    def migrate_options(match):
        body = match.group(0)
        if re.search(r'jvmTarget\s*=\s*"17"', body):
            matched_target[0] = True
        args_match = re.search(
            r"freeCompilerArgs\s*\+=\s*listOf\s*\((.*?)\)",
            body,
            flags=re.DOTALL,
        )
        if args_match:
            compiler_args.extend(re.findall(r'"([^"]+)"', args_match.group(1)))
        return ""

    migrated = options_pattern.sub(migrate_options, source)
    if not matched_target[0]:
        raise SystemExit(f"{gradle_file}: Kotlin options found but JVM 17 target was not detected")

    migrated = compose_pattern.sub("", migrated)
    migrated = migrated.replace("import org.jetbrains.kotlin.gradle.dsl.KotlinJvmOptions\n", "")
    compiler_block = [
        "",
        "kotlin {",
        "    compilerOptions {",
        "        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)",
    ]
    if compiler_args:
        compiler_block.append(
            "        freeCompilerArgs.addAll(listOf("
            + ", ".join('"' + arg + '"' for arg in compiler_args)
            + "))"
        )
    compiler_block.extend(["    }", "}", ""])
    migrated = migrated.rstrip() + "\n" + "\n".join(compiler_block)
    gradle_file.write_text(migrated, encoding="utf-8")

# AGP 9 provides built-in Kotlin and the new Android DSL by default.
# Lemuroid still applies the Kotlin Android Gradle plugin and uses legacy DSL APIs.
# Keep those opt-outs until the entire upstream build is migrated.
properties = Path("gradle.properties")
property_lines = properties.read_text(encoding="utf-8").splitlines()
for setting in ("android.builtInKotlin=false", "android.newDsl=false"):
    key = setting.split("=", 1)[0]
    property_lines = [line for line in property_lines if not line.startswith(key + "=")]
    property_lines.append(setting)
properties.write_text("\n".join(property_lines) + "\n", encoding="utf-8")

print("Lemuroid toolchain aligned: AGP 8.13.2, Gradle 9.6.1, compileSdk/build-tools 36.")
