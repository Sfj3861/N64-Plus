#!/usr/bin/env python3
"""Adapt Dolphin's Android Application bootstrap for embedding in Lemuroid.

Run from the Lemuroid checkout:
  python3 ../scripts/adapt_dolphin_application.py --dolphin ../third_party/dolphin
"""
from __future__ import annotations

import argparse
from pathlib import Path

PACKAGE = "org/dolphinemu/dolphinemu"
DOLPHIN_PACKAGE = "org.dolphinemu.dolphinemu"


def replace_once(path: Path, old: str, new: str) -> None:
    text = path.read_text(encoding="utf-8")
    count = text.count(old)
    if count != 1:
        raise SystemExit(f"Expected exactly one occurrence in {path}: {old!r}; found {count}")
    path.write_text(text.replace(old, new), encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dolphin", required=True, type=Path)
    args = parser.parse_args()

    dolphin_root = args.dolphin.resolve()
    dolphin_app = dolphin_root / "Source/Android/app/src/main"
    kotlin_root = dolphin_app / "java" / PACKAGE
    dolphin_application = kotlin_root / "DolphinApplication.kt"
    host_application = Path("lemuroid-app/src/main/java/com/swordfish/lemuroid/app/LemuroidApplication.kt")

    if not dolphin_application.is_file():
        raise SystemExit(f"Dolphin Android source not found: {dolphin_application}")
    if not host_application.is_file():
        raise SystemExit(f"Lemuroid Application source not found: {host_application}")

    # Replace the Application subclass with the host-callable runtime object.
    runtime_source = Path("../dolphin-adapter/DolphinRuntime.kt").read_text(encoding="utf-8")
    runtime_target = kotlin_root / "DolphinRuntime.kt"
    runtime_target.write_text(runtime_source, encoding="utf-8")
    dolphin_application.unlink()

    # Update every Kotlin source reference to the old Application singleton.
    for source in list((dolphin_app / "java").rglob("*.kt")) + list((dolphin_app / "java").rglob("*.java")):
        content = source.read_text(encoding="utf-8")
        content = content.replace(
            f"import {DOLPHIN_PACKAGE}.DolphinApplication",
            f"import {DOLPHIN_PACKAGE}.DolphinRuntime",
        )
        content = content.replace("DolphinApplication.getAppContext()", "DolphinRuntime.getAppContext()")
        content = content.replace("DolphinApplication.getAppActivity()", "DolphinRuntime.getAppActivity()")
        source.write_text(content, encoding="utf-8")

    # Dolphin is now a library frontend; it must not claim the process Application.
    manifest = dolphin_app / "AndroidManifest.xml"
    manifest_text = manifest.read_text(encoding="utf-8")
    old_application = 'android:name=".DolphinApplication"'
    if old_application not in manifest_text:
        raise SystemExit("Expected Dolphin Application declaration was not found in its manifest")
    manifest.write_text(manifest_text.replace(old_application, ""), encoding="utf-8")

    # Lemuroid remains the only Application. Initialize Dolphin in its main
    # process before Dolphin activities or JNI-backed frontend code can run.
    host_text = host_application.read_text(encoding="utf-8")
    import_line = "import org.dolphinemu.dolphinemu.DolphinRuntime"
    if import_line not in host_text:
        anchor = "import dagger.android.support.DaggerApplication"
        if anchor not in host_text:
            raise SystemExit("Could not find stable import anchor in LemuroidApplication.kt")
        host_text = host_text.replace(anchor, anchor + "\n" + import_line)

    startup_anchor = "        super.onCreate()"
    if host_text.count(startup_anchor) != 1:
        raise SystemExit("Could not uniquely locate LemuroidApplication.onCreate()")
    startup = (
        startup_anchor
        + "\n\n"
        + "        // Initialize Dolphin inside the existing host Application.\n"
        + "        // Dolphin's UI runs in the main process; avoid initializing its\n"
        + "        // process-wide native runtime again in Lemuroid's :game process.\n"
        + "        if (isMainProcess()) {\n"
        + "            DolphinRuntime.initialize(this)\n"
        + "        }"
    )
    host_text = host_text.replace(startup_anchor, startup)
    host_application.write_text(host_text, encoding="utf-8")

    print("Dolphin Application bootstrap adapted to Lemuroid's existing Application.")


if __name__ == "__main__":
    main()
