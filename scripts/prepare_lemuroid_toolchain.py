#!/usr/bin/env python3
"""Align the upstream Lemuroid build with Android API 37 and AGP 8.9.1."""
from pathlib import Path

deps = Path("buildSrc/src/main/java/deps.kt")
root = Path("build.gradle.kts")

def replace_required(path: Path, old: str, new: str) -> None:
    content = path.read_text(encoding="utf-8")
    count = content.count(old)
    if count != 1:
        raise SystemExit(f"{path}: expected exactly one occurrence of {old!r}, found {count}")
    path.write_text(content.replace(old, new, 1), encoding="utf-8")

replace_required(deps, "const val compileSdkVersion = 35", "const val compileSdkVersion = 37")
replace_required(deps, 'const val buildToolsVersion = "34.0.0"', 'const val buildToolsVersion = "37.0.0"')
replace_required(deps, 'const val android = "com.android.tools.build:gradle:8.4.0"', 'const val android = "com.android.tools.build:gradle:8.9.1"')

replace_required(root, 'id("com.android.test") version "8.7.1" apply false', 'id("com.android.test") version "8.9.1" apply false')
replace_required(root, 'id("com.android.application") version "8.4.0" apply false', 'id("com.android.application") version "8.9.1" apply false')

print("Lemuroid toolchain aligned: AGP 8.9.1, Gradle 8.11.1, compileSdk/build-tools 37.")
