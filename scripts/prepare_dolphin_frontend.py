#!/usr/bin/env python3
"""Materialize Dolphin's Android frontend as a Lemuroid Android library module.

The official Dolphin checkout is supplied by the pinned third_party/dolphin
submodule. Run from the Lemuroid checkout:
  python3 ../scripts/prepare_dolphin_frontend.py --dolphin ../third_party/dolphin
"""
from __future__ import annotations

import argparse
import re
import shutil
import xml.etree.ElementTree as ET
from pathlib import Path

ANDROID = "{http://schemas.android.com/apk/res/android}"
MODULE = Path("dolphin-frontend")
HOST_APP = Path("lemuroid-app/src/main/java/com/swordfish/lemuroid/app/LemuroidApplication.kt")
SETTINGS = Path("settings.gradle.kts")
APP_GRADLE = Path("lemuroid-app/build.gradle.kts")
RUNTIME_SOURCE = Path("../dolphin-adapter/DolphinRuntime.kt")

BUILD_GRADLE = r'''plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "org.dolphinemu.dolphinemu"
    compileSdk = 36
    ndkVersion = "30.0.15729638"

    defaultConfig {
        minSdk = 24
        consumerProguardFiles("consumer-rules.pro")
        buildConfigField("String", "GIT_HASH", "\"n64plus-dolphin\"")
        buildConfigField("String", "BRANCH", "\"embedded\"")
        buildConfigField("String", "VERSION_NAME", "\"embedded\"")
        resValue("string", "app_name_suffixed", "Dolphin Emulator")
        ndk { abiFilters += listOf("arm64-v8a") }
        externalNativeBuild {
            cmake {
                arguments(
                    "-DANDROID_STL=c++_static",
                    "-DANDROID_SUPPORT_FLEXIBLE_PAGE_SIZES=ON",
                    "-DCMAKE_BUILD_TYPE=RelWithDebInfo"
                )
            }
        }
    }

    buildFeatures {
        compose = true
        viewBinding = true
        buildConfig = true
        resValues = true
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    externalNativeBuild {
        cmake {
            path = file("../../third_party/dolphin/CMakeLists.txt")
            version = "3.31.6"
        }
    }

    packaging {
        jniLibs.useLegacyPackaging = true
    }
}

dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.window:window:1.4.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.cardview:cardview:1.0.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    implementation("androidx.slidingpanelayout:slidingpanelayout:1.2.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.core:core-splashscreen:1.2.0")
    implementation("androidx.preference:preference-ktx:1.2.1")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.leanback:leanback:1.2.0")
    implementation("androidx.tvprovider:tvprovider:1.1.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.2.0")
    implementation("io.coil-kt:coil:2.7.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.nononsenseapps:filepicker:4.2.1")
    implementation(platform("androidx.compose:compose-bom:2025.10.00"))
    implementation("androidx.activity:activity-compose")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material3.adaptive:adaptive")
    implementation("androidx.compose.runtime:runtime-livedata")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("com.google.accompanist:accompanist-permissions:0.37.3")
}
'''


def copy_frontend(dolphin: Path) -> None:
    source = dolphin / "Source/Android/app/src/main"
    if not (source / "AndroidManifest.xml").is_file():
        raise SystemExit(f"Dolphin Android frontend not found: {source}")
    target = MODULE / "src/main"
    if MODULE.exists():
        shutil.rmtree(MODULE)
    shutil.copytree(source, target)
    shutil.copy2(dolphin / "Source/Android/app/proguard-rules.pro", MODULE / "proguard-rules.pro")
    (MODULE / "consumer-rules.pro").write_text("# Dolphin consumer rules are maintained by the host app.\n")
    (MODULE / "build.gradle.kts").write_text(BUILD_GRADLE)


def adapt_application() -> None:
    java_root = MODULE / "src/main/java"
    old_app = java_root / "org/dolphinemu/dolphinemu/DolphinApplication.kt"
    if not old_app.is_file():
        raise SystemExit("DolphinApplication.kt missing from copied frontend")
    runtime_target = java_root / "org/dolphinemu/dolphinemu/DolphinRuntime.kt"
    runtime_target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy2(RUNTIME_SOURCE, runtime_target)
    old_app.unlink()

    for source in list(java_root.rglob("*.kt")) + list(java_root.rglob("*.java")):
        content = source.read_text(encoding="utf-8")
        content = content.replace(
            "import org.dolphinemu.dolphinemu.DolphinApplication",
            "import org.dolphinemu.dolphinemu.DolphinRuntime",
        )
        # Dependency resources are not re-exported through this library's R class.
        # Use the owning dependency's R class, while avoiding replacements inside
        # already-qualified aliases such as MaterialR.attr.*.
        appcompat_attrs = ("colorPrimary", "colorError", "colorAccent")
        material_attrs = (
            "colorOnPrimary", "colorPrimaryContainer", "colorOnPrimaryContainer",
            "colorSecondary", "colorOnSecondary", "colorSecondaryContainer",
            "colorOnSecondaryContainer", "colorTertiary", "colorOnTertiary",
            "colorTertiaryContainer", "colorOnTertiaryContainer", "colorOnError",
            "colorErrorContainer", "colorOnErrorContainer", "colorOnBackground",
            "colorSurface", "colorOnSurface", "colorSurfaceVariant",
            "colorOnSurfaceVariant", "colorOutline", "colorSurfaceInverse",
            "colorOnSurfaceInverse", "colorPrimaryInverse",
        )
        used_appcompat = False
        used_material = False
        for attr in appcompat_attrs:
            if re.search(rf"(?<![A-Za-z0-9_])R\\.attr\\.{attr}\\b", content):
                content = re.sub(
                    rf"(?<![A-Za-z0-9_])R\\.attr\\.{attr}\\b",
                    f"AppCompatR.attr.{attr}", content
                )
                used_appcompat = True
        for attr in material_attrs:
            if re.search(rf"(?<![A-Za-z0-9_])R\\.attr\\.{attr}\\b", content):
                content = re.sub(
                    rf"(?<![A-Za-z0-9_])R\\.attr\\.{attr}\\b",
                    f"MaterialR.attr.{attr}", content
                )
                used_material = True
        if re.search(r"(?<![A-Za-z0-9_])R\\.style\\.TextAppearance_AppCompat_Medium\\b", content):
            content = re.sub(
                r"(?<![A-Za-z0-9_])R\\.style\\.TextAppearance_AppCompat_Medium\\b",
                "AppCompatR.style.TextAppearance_AppCompat_Medium", content
            )
            used_appcompat = True
        imports = []
        if used_appcompat and "import androidx.appcompat.R as AppCompatR" not in content:
            imports.append("import androidx.appcompat.R as AppCompatR")
        if used_material and "import com.google.android.material.R as MaterialR" not in content:
            imports.append("import com.google.android.material.R as MaterialR")
        if imports:
            package_end = content.find("\\n", content.find("package "))
            content = content[:package_end + 1] + "\\n" + "\\n".join(imports) + content[package_end + 1:]
        # Android 16/API 37 constants are unavailable when compiling against API 36.
        content = content.replace("Build.VERSION_CODES.CINNAMON_BUN", "37")
        content = content.replace(
            "Manifest.permission.ACCESS_LOCAL_NETWORK",
            '"android.permission.ACCESS_LOCAL_NETWORK"',
        )
        content = content.replace("R.id.title_text", "androidx.leanback.R.id.title_text")
        content = content.replace(
            "R.layout.support_simple_spinner_dropdown_item",
            "androidx.appcompat.R.layout.support_simple_spinner_dropdown_item",
        )
        content = content.replace("R.id.nnf_button_ok", "com.nononsenseapps.filepicker.R.id.nnf_button_ok")
        content = content.replace("R.id.nnf_button_cancel", "com.nononsenseapps.filepicker.R.id.nnf_button_cancel")
        content = content.replace("DolphinApplication.getAppContext()", "DolphinRuntime.getAppContext()")
        content = content.replace("DolphinApplication.getAppActivity()", "DolphinRuntime.getAppActivity()")
        content = content.replace("BuildConfig.APPLICATION_ID", "DolphinRuntime.getAppContext().packageName")
        source.write_text(content, encoding="utf-8")

    remaining = [
        str(source.relative_to(java_root)) for source in list(java_root.rglob("*.kt")) + list(java_root.rglob("*.java"))
        if "DolphinApplication" in re.sub(r"(?m)^\s*//.*$", "", source.read_text(encoding="utf-8"))
    ]
    if remaining:
        raise SystemExit("Unconverted DolphinApplication references remain: " + ", ".join(remaining))

    manifest = MODULE / "src/main/AndroidManifest.xml"
    tree = ET.parse(manifest)
    root = tree.getroot()
    app = root.find("application")
    if app is None:
        raise SystemExit("Dolphin manifest has no application element")
    app.attrib.pop(ANDROID + "name", None)
    # Application-level branding/storage policy belongs to Lemuroid.
    for attr in ("label", "icon", "allowBackup", "fullBackupContent",
                 "dataExtractionRules", "requestLegacyExternalStorage",
                 "preserveLegacyExternalStorage", "supportsRtl", "isGame",
                 "banner", "hasFragileUserData", "enableOnBackInvokedCallback"):
        app.attrib.pop(ANDROID + attr, None)

    # Dolphin's own screens remain available as embedded Activities, but may
    # not compete with N64 Plus for launcher ownership.
    for activity in list(app.findall("activity")):
        name = activity.get(ANDROID + "name", "")
        if name.endswith(".ui.main.MainActivity") or name.endswith(".ui.main.TvMainActivity"):
            for filt in list(activity.findall("intent-filter")):
                actions = [x.get(ANDROID + "name") for x in filt.findall("action")]
                if "android.intent.action.MAIN" in actions:
                    activity.remove(filt)
            activity.set(ANDROID + "exported", "false")
    ET.register_namespace("android", "http://schemas.android.com/apk/res/android")
    ET.register_namespace("tools", "http://schemas.android.com/tools")
    tree.write(manifest, encoding="utf-8", xml_declaration=True)


def wire_into_lemuroid() -> None:
    settings = SETTINGS.read_text(encoding="utf-8")
    if 'include(":dolphin-frontend")' not in settings:
        settings += '\ninclude(":dolphin-frontend")\n'
        SETTINGS.write_text(settings, encoding="utf-8")

    app_gradle = APP_GRADLE.read_text(encoding="utf-8")
    marker = "dependencies {"
    if marker not in app_gradle:
        raise SystemExit("Could not locate dependencies block in lemuroid-app/build.gradle.kts")
    if 'implementation(project(":dolphin-frontend"))' not in app_gradle:
        app_gradle = app_gradle.replace(
            marker, marker + '\n    implementation(project(":dolphin-frontend"))', 1
        )
        APP_GRADLE.write_text(app_gradle, encoding="utf-8")

    host = HOST_APP.read_text(encoding="utf-8")
    import_line = "import org.dolphinemu.dolphinemu.DolphinRuntime"
    if import_line not in host:
        anchor = "import dagger.android.support.DaggerApplication"
        if anchor not in host:
            raise SystemExit("Lemuroid Application import anchor not found")
        host = host.replace(anchor, anchor + "\n" + import_line, 1)
    call = "        if (isMainProcess()) {\n            DolphinRuntime.initialize(this)\n        }"
    if "DolphinRuntime.initialize(this)" not in host:
        anchor = "        super.onCreate()"
        if host.count(anchor) != 1:
            raise SystemExit("Could not uniquely locate LemuroidApplication.onCreate()")
        host = host.replace(anchor, anchor + "\n\n" + call, 1)
    HOST_APP.write_text(host, encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dolphin", required=True, type=Path)
    args = parser.parse_args()
    copy_frontend(args.dolphin.resolve())
    adapt_application()
    wire_into_lemuroid()
    print("Dolphin Android frontend materialized as :dolphin-frontend (arm64-v8a only).")


if __name__ == "__main__":
    main()
