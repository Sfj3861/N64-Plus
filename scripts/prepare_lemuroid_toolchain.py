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
replace_required(deps, 'const val room            = "2.6.1"', 'const val room            = "2.8.5"')
# Keep Dagger runtime and annotation processor artifacts aligned. The legacy
# HasFragmentInjector APIs were removed; the activity adapters below are migrated
# to HasAndroidInjector, which is supported by this Dagger version.
replace_required(deps, 'const val dagger          = "2.19"', 'const val dagger          = "2.57.2"')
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
for setting in ("android.builtInKotlin=false", "android.newDsl=false", "kapt.correctErrorTypes=true", "kapt.incremental.apt=false"):
    key = setting.split("=", 1)[0]
    property_lines = [line for line in property_lines if not line.startswith(key + "=")]
    property_lines.append(setting)
properties.write_text("\n".join(property_lines) + "\n", encoding="utf-8")

# Maven Central is currently rate-limiting GitHub-hosted CI runners (HTTP 429).
# Prefer Google's public Maven Central mirror for plugin and project dependencies.
MAVEN_MIRROR = "https://maven-central-eu.storage-download.googleapis.com/maven2/"
mirror_line = f'            maven {{ url = uri("{MAVEN_MIRROR}") }}\n'

settings = Path("settings.gradle.kts")
settings_source = settings.read_text(encoding="utf-8")
plugin_repositories = """pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
"""
if plugin_repositories not in settings_source:
    raise SystemExit(f"{settings}: expected pluginManagement repositories block")
settings_source = settings_source.replace(
    plugin_repositories,
    plugin_repositories.replace(
        "        gradlePluginPortal()\n",
        f'        maven {{ url = uri("{MAVEN_MIRROR}") }}\n        gradlePluginPortal()\n',
        1,
    ),
    1,
)
settings.write_text(settings_source, encoding="utf-8")

# buildSrc is a separate build and needs its own plugin repository order.
buildsrc_settings = Path("buildSrc/settings.gradle.kts")
buildsrc_settings.write_text(
    f'''pluginManagement {{
    repositories {{
        maven {{ url = uri("{MAVEN_MIRROR}") }}
        gradlePluginPortal()
        google()
    }}
}}
''',
    encoding="utf-8",
)

# Add the mirror before Maven Central in buildSrc and every Lemuroid module.
for gradle_file in Path(".").rglob("*.gradle.kts"):
    source = gradle_file.read_text(encoding="utf-8")
    if MAVEN_MIRROR in source:
        continue
    source = re.sub(
        r"(?m)^(?P<indent>[ \t]*)mavenCentral\(\)[ \t]*$",
        lambda match: (
            f'{match.group("indent")}maven {{ url = uri("{MAVEN_MIRROR}") }}\n'
            f'{match.group("indent")}mavenCentral()'
        ),
        source,
    )
    gradle_file.write_text(source, encoding="utf-8")

for gradle_file in Path(".").rglob("*.gradle"):
    source = gradle_file.read_text(encoding="utf-8")
    if MAVEN_MIRROR in source:
        continue
    source = re.sub(
        r"(?m)^(?P<indent>[ \t]*)mavenCentral\(\)[ \t]*$",
        lambda match: (
            f'{match.group("indent")}maven {{ url = uri("{MAVEN_MIRROR}") }}\n'
            f'{match.group("indent")}mavenCentral()'
        ),
        source,
    )
    gradle_file.write_text(source, encoding="utf-8")

# Kotlin 2.2 treats these deprecated String APIs as compilation errors in
# GameSystem.kt. Keep the locale-aware behavior while using the supported API.
game_system = Path("retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/library/GameSystem.kt")
game_source = game_system.read_text(encoding="utf-8")
deprecated_calls = game_source.count("toLowerCase(")
if deprecated_calls != 2:
    raise SystemExit(f"{game_system}: expected exactly two deprecated toLowerCase() calls, found {deprecated_calls}")
game_system.write_text(game_source.replace("toLowerCase(", "lowercase("), encoding="utf-8")

# Kotlin 2.2 also treats the deprecated locale-aware String API in the
# Libretro database metadata provider as a compilation error.
libretro_metadata = Path(
    "lemuroid-metadata-libretro-db/src/main/java/com/swordfish/lemuroid/metadata/libretrodb/LibretroDBMetadataProvider.kt"
)
metadata_source = libretro_metadata.read_text(encoding="utf-8")
metadata_calls = metadata_source.count("toLowerCase(")
if metadata_calls != 1:
    raise SystemExit(
        f"{libretro_metadata}: expected exactly one deprecated toLowerCase() call, found {metadata_calls}"
    )
libretro_metadata.write_text(
    metadata_source.replace("toLowerCase(", "lowercase("),
    encoding="utf-8",
)



# Dagger 2.35+ uses HasAndroidInjector for both framework and AndroidX fragments.
# The upstream activities still implement the removed HasFragmentInjector and
# HasSupportFragmentInjector contracts. Replace the two typed dispatchers with
# Dagger's unified dispatcher so AndroidInjection and AndroidSupportInjection
# resolve child injection through the same activity contract.
activity_adapters = [
    Path("retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/android/RetrogradeActivity.kt"),
    Path("retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/android/RetrogradeAppCompatActivity.kt"),
    Path("retrograde-app-shared/src/main/java/com/swordfish/lemuroid/lib/android/RetrogradeComponentActivity.kt"),
]

for activity_file in activity_adapters:
    source = activity_file.read_text(encoding="utf-8")
    if "HasAndroidInjector" in source and "DispatchingAndroidInjector<Any>" in source:
        continue

    replacements = [
        (
            "import androidx.fragment.app.Fragment\n",
            "",
        ),
        (
            "import dagger.android.HasFragmentInjector\n",
            "import dagger.android.HasAndroidInjector\n",
        ),
        (
            "import dagger.android.support.HasSupportFragmentInjector\n",
            "",
        ),
        (
            ", HasFragmentInjector, HasSupportFragmentInjector {",
            ", HasAndroidInjector {",
        ),
        (
            """    @Inject
    lateinit var supportFragmentInjector: DispatchingAndroidInjector<Fragment>

    @Inject
    lateinit var frameworkFragmentInjector: DispatchingAndroidInjector<android.app.Fragment>
""",
            """    @Inject
    lateinit var dispatchingAndroidInjector: DispatchingAndroidInjector<Any>
""",
        ),
        (
            """    override fun supportFragmentInjector(): AndroidInjector<Fragment>? = supportFragmentInjector

    override fun fragmentInjector(): AndroidInjector<android.app.Fragment>? = frameworkFragmentInjector
""",
            """    override fun androidInjector(): AndroidInjector<Any> = dispatchingAndroidInjector
""",
        ),
    ]

    for old, new in replacements:
        occurrences = source.count(old)
        if occurrences != 1:
            raise SystemExit(
                f"{activity_file}: expected exactly one occurrence of {old!r}, found {occurrences}"
            )
        source = source.replace(old, new, 1)

    activity_file.write_text(source, encoding="utf-8")


# AndroidX Leanback's Presenter API requires a non-null ViewHolder and a
# nullable item in onBindViewHolder. Keep the override signatures aligned with
# the current Leanback dependency so Kotlin does not treat these as new methods.
setting_presenter = Path(
    "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/tv/home/SettingPresenter.kt"
)
presenter_source = setting_presenter.read_text(encoding="utf-8")
presenter_replacements = [
    (
        "        viewHolder: Presenter.ViewHolder?,\n        item: Any,",
        "        viewHolder: Presenter.ViewHolder,\n        item: Any?,",
    ),
    (
        "    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder?) {}",
        "    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) {}",
    ),
]
for old, new in presenter_replacements:
    occurrences = presenter_source.count(old)
    if occurrences != 1:
        raise SystemExit(
            f"{setting_presenter}: expected exactly one occurrence of {old!r}, found {occurrences}"
        )
    presenter_source = presenter_source.replace(old, new, 1)
setting_presenter.write_text(presenter_source, encoding="utf-8")



# AndroidX Leanback's Presenter API uses a non-null ViewHolder and nullable item.
# Apply the same signature migration to all TV presenters; ImageCardView exposes
# mainImageView as nullable in the current AndroidX annotations.
presenter_files = [
    Path("lemuroid-app/src/main/java/com/swordfish/lemuroid/app/tv/home/SettingPresenter.kt"),
    Path("lemuroid-app/src/main/java/com/swordfish/lemuroid/app/tv/home/SystemPresenter.kt"),
    Path("lemuroid-app/src/main/java/com/swordfish/lemuroid/app/tv/shared/GamePresenter.kt"),
]
for presenter_file in presenter_files:
    source = presenter_file.read_text(encoding="utf-8")
    source = source.replace(
        "viewHolder: Presenter.ViewHolder?,\n        item: Any,",
        "viewHolder: Presenter.ViewHolder,\n        item: Any?,",
    )
    source = source.replace(
        "viewHolder: Presenter.ViewHolder?,\n        item: Any?,",
        "viewHolder: Presenter.ViewHolder,\n        item: Any?,",
    )
    source = source.replace(
        "override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder?)",
        "override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder)",
    )
    source = source.replace("mCardView.mainImageView.setImageResource(", "mCardView.mainImageView?.setImageResource(")
    source = source.replace("mCardView.mainImageView.setPadding(", "mCardView.mainImageView?.setPadding(")
    source = source.replace("mCardView.mainImageView.setBackgroundColor(", "mCardView.mainImageView?.setBackgroundColor(")
    if presenter_file.name == "SystemPresenter.kt":
        source = source.replace(
            "        val systemInfo = item as MetaSystemInfo\n        val context = (viewHolder as ViewHolder).view.context",
            "        if (item == null || viewHolder !is ViewHolder) return\n        val systemInfo = item as MetaSystemInfo\n        val context = viewHolder.view.context",
        )
    presenter_file.write_text(source, encoding="utf-8")

# RomCatalogActivity is a platform Activity, not a LifecycleOwner. Use an
# activity-owned coroutine scope and cancel it when the Activity is destroyed.
rom_catalog = Path(
    "lemuroid-app/src/main/java/com/swordfish/lemuroid/app/mobile/feature/multiplayer/RomCatalogActivity.kt"
)
rom_source = rom_catalog.read_text(encoding="utf-8")
rom_source = rom_source.replace("import androidx.lifecycle.lifecycleScope\n", "")
if "import kotlinx.coroutines.CoroutineScope" not in rom_source:
    rom_source = rom_source.replace(
        "import kotlinx.coroutines.Dispatchers\n",
        "import kotlinx.coroutines.CoroutineScope\nimport kotlinx.coroutines.Dispatchers\nimport kotlinx.coroutines.SupervisorJob\nimport kotlinx.coroutines.cancel\n",
        1,
    )
if "private val activityScope" not in rom_source:
    rom_source = rom_source.replace(
        "    private val pendingDownloads = mutableMapOf<Long, RomItem>()",
        "    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)\n"
        "    private val pendingDownloads = mutableMapOf<Long, RomItem>()",
        1,
    )
rom_source = rom_source.replace("lifecycleScope.launch(Dispatchers.IO)", "activityScope.launch(Dispatchers.IO)")
rom_source = rom_source.replace(
    "    override fun onDestroy() {\n        try { unregisterReceiver(downloadReceiver) } catch (_: Exception) {}\n        super.onDestroy()\n    }",
    "    override fun onDestroy() {\n        activityScope.cancel()\n        try { unregisterReceiver(downloadReceiver) } catch (_: Exception) {}\n        super.onDestroy()\n    }",
)
rom_catalog.write_text(rom_source, encoding="utf-8")


print("Lemuroid toolchain aligned: AGP 8.13.2, Gradle 8.13, compileSdk/build-tools 36; Maven Central mirror enabled.")
