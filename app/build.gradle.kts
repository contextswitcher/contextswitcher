import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.nativeplatform.MachineArchitecture
import org.gradle.nativeplatform.OperatingSystemFamily

plugins {
    application
    id("org.gradlex.jvm-dependency-conflict-resolution") version "2.5"
    id("io.github.danlewis783.jpackage") version "0.1.0"
}

version = "0.2.0"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
    // ShellFX 2.x (the main window's shell, MADR 0032) exists only as
    // snapshots in techsenger's repsy repository; restricted to that group so
    // nothing else can resolve from it.
    // ChatPane (the Conversation lane, MADR 0040) is published as snapshots only.
    maven("https://central.sonatype.com/repository/maven-snapshots") {
        mavenContent {
            snapshotsOnly()
            includeModule("org.jabref", "chatpane")
        }
    }
    maven("https://repo.repsy.io/mvn/techsenger/snapshots") {
        mavenContent {
            snapshotsOnly()
            includeGroupByRegex("com\\.techsenger(\\..*)?")
        }
    }
}

// JavaFX loading as in JabRef (build-logic dependency-rules): the plain Maven
// jars are empty; patch target-platform variants onto the modules so Gradle
// picks the right classified jar. The incubator modules (RichTextArea) have no
// support in org.openjfx.javafxplugin, hence this route.
// javafx-swing: pulled in by shellfx-core.
val jfxVersion = "27.0.1"
val jfxModules = listOf("javafx-base", "javafx-controls", "javafx-graphics", "javafx-swing",
        "jfx-incubator-input", "jfx-incubator-richtext")
jfxModules.forEach { jfxModule ->
    addJfxTarget(jfxModule, "", "none", "none") // matches the empty jars: to get better errors
    addJfxTarget(jfxModule, "linux", OperatingSystemFamily.LINUX, MachineArchitecture.X86_64)
    addJfxTarget(jfxModule, "linux-aarch64", OperatingSystemFamily.LINUX, MachineArchitecture.ARM64)
    addJfxTarget(jfxModule, "mac", OperatingSystemFamily.MACOS, MachineArchitecture.X86_64)
    addJfxTarget(jfxModule, "mac-aarch64", OperatingSystemFamily.MACOS, MachineArchitecture.ARM64)
    addJfxTarget(jfxModule, "win", OperatingSystemFamily.WINDOWS, MachineArchitecture.X86_64)
}

fun addJfxTarget(jfxModule: String, name: String, os: String, arch: String) {
    jvmDependencyConflicts.patch.module("org.openjfx:$jfxModule") {
        addTargetPlatformVariant(name, os, arch)
    }
}

// Resolve for the host platform (packaging for other targets comes later)
val hostOs: String = System.getProperty("os.name").lowercase().let {
    when {
        it.contains("windows") -> OperatingSystemFamily.WINDOWS
        it.contains("mac") -> OperatingSystemFamily.MACOS
        else -> OperatingSystemFamily.LINUX
    }
}
val hostArch: String = when (System.getProperty("os.arch")) {
    "aarch64" -> MachineArchitecture.ARM64
    else -> MachineArchitecture.X86_64
}
configurations.configureEach {
    if (isCanBeResolved) {
        attributes {
            attribute(OperatingSystemFamily.OPERATING_SYSTEM_ATTRIBUTE, objects.named(hostOs))
            attribute(MachineArchitecture.ARCHITECTURE_ATTRIBUTE, objects.named(hostArch))
        }
        // The pinned ShellFX builds take their JavaFX version from a parent
        // POM that is still a floating snapshot: without this, a build gets
        // whatever version that names when Gradle's cache is empty.
        resolutionStrategy.eachDependency {
            if (requested.group == "org.openjfx" && requested.name in jfxModules) {
                useVersion(jfxVersion)
            }
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation("io.github.java-diff-utils:java-diff-utils:4.18")
    implementation("org.openjfx:javafx-controls:$jfxVersion")
    implementation("org.openjfx:jfx-incubator-richtext:$jfxVersion")
    // The Conversation lane's chat view (MADR 0040). Apache-2.0; pulls
    // commonmark (BSD-2-Clause). Pinned to one timestamped snapshot build —
    // for now a pull request's (tables, block gaps, wheel): back to a build of
    // its main branch once they are merged there.
    implementation("org.jabref:chatpane:0.1.0-PR6-20261226.051902-3")
    // Spike https://github.com/contextswitcher/contextswitcher-private/issues/34 / MADR 0007: embedded terminal. JediTermFX is dual-licensed
    // LGPLv3/Apache-2.0 — we elect Apache-2.0; pty4j is EPL-1.0.
    implementation("com.techsenger.jeditermfx:jeditermfx-core:1.1.0")
    implementation("com.techsenger.jeditermfx:jeditermfx-ui:1.1.0")
    implementation("org.jetbrains.pty4j:pty4j:0.13.12")

    implementation("io.github.mkpaz:atlantafx-base:2.1.0")
    // Info center for background-work notifications (MADR 0034). Apache-2.0;
    // pulls ikonli, jsvg, pickerfx, validatorfx (all Apache-2.0).
    implementation("com.dlsc.gemsfx:gemsfx:4.4.5")
    // ShellFX application shell hosting the main window's panes (MADR 0032).
    // Pinned to one timestamped snapshot build, and so are its transitive
    // techsenger -SNAPSHOT dependencies (the constraints below, the builds of
    // the same day): floating, PatternFX moved its ports to another package on
    // 2026-09-18 and the pinned ShellFX stopped compiling against it.
    // Bump all of them together.
    // Since the builds of 2026-12-11 (ShellFX on MVVM) it pulls ControlsFX
    // (BSD-3-Clause), ph-css (Apache-2.0) and jakarta.xml.bind-api (BSD-3-Clause).
    implementation("com.techsenger.shellfx:shellfx-core:2.0.0-20261211.001740-211")
    implementation("com.techsenger.shellfx:shellfx-layout:2.0.0-20261211.001740-210")
    implementation("com.techsenger.shellfx:shellfx-material:2.0.0-20261211.001740-210")
    implementation("com.techsenger.shellfx:shellfx-icons:2.0.0-20261211.001740-208")
    constraints {
        listOf(
            "com.techsenger.shellfx:shellfx-shared:2.0.0-20261211.001740-211",
            "com.techsenger.shellfx:shellfx-base:2.0.0-20261211.001740-35",
            "com.techsenger.patternfx:patternfx-core:2.0.0-20261209.224424-83",
            "com.techsenger.patternfx:patternfx-mvvm:2.0.0-20261209.224424-63",
            "com.techsenger.annotations:annotations:1.0.0-20260317.165229-5",
            "com.techsenger.tabpanepro:tabpanepro-core:2.0.0-20261108.172759-5",
            "com.techsenger.toolkit:toolkit-core:1.2.0-20261209.211143-27",
            "com.techsenger.toolkit:toolkit-fx:1.2.0-20261209.211143-27",
            "com.techsenger.fontjars:fontjars-mdi:1.0.0-20261101.165336-2",
            "com.techsenger.fontjars:fontjars-techsenger-icons:1.0.0-20261101.165336-2",
        ).forEach { pinned ->
            implementation(pinned) { version { strictly(pinned.substringAfterLast(':')) } }
        }
    }
    // SVG icons (MADR 0010) — unicode symbol glyphs do not render in JavaFX
    // on Windows
    implementation("tools.maran:svgnode:2.0.0")
    implementation("tools.maran:svg-materialdesign:1.0.0")
    // Editable per-host settings table (MADR 0038); MIT.
    implementation("tools.maran:extended-table:1.0.1")
    implementation("org.jspecify:jspecify:1.0.1")
    implementation("org.yaml:snakeyaml:2.7")
    implementation("org.java-websocket:Java-WebSocket:1.6.0")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.22.2")

    implementation("org.tinylog:tinylog-api:2.8.0")
    runtimeOnly("org.tinylog:tinylog-impl:2.8.0")
    // Bridge for third-party libraries speaking SLF4J (e.g. Java-WebSocket)
    runtimeOnly("org.tinylog:slf4j-tinylog:2.8.0")

    // JUnit 6: required by the TestFX fork below; plain 5-style Jupiter API.
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // UI automation (MADR 0014): drives the real app on JavaFX's headless glass
    // platform (no display, no Xvfb). fx-labs fork of TestFX (maintained,
    // JavaFX-25-era, AssertJ instead of hamcrest). EUPL-1.2 (weak copyleft),
    // test-scope only.
    testImplementation("io.gitlab.fx-labs:testfx-junit:0.2.0")
}

// One raster of the target-rings mark for the whole product: the Chrome
// extension's icon is copied into the app jar next to `AppIcon`, which loads
// it for the window and the Settings dialog. [impl->dsn~app-icon~6]
tasks.processResources {
    from(rootProject.file("extension/chrome/icon-128.png")) {
        into("com/contextswitcher/ui")
        rename { "icon.png" }
    }
}

application {
    mainClass = "com.contextswitcher.Launcher"
    // JavaFX loads its native libraries (glass, prism) via System.load from
    // the classpath (unnamed module); Java 25 warns on such restricted native
    // access and will block it in a future release (JEP 472) unless granted.
    // The "Unsupported JavaFX configuration" warning itself is inherent to the
    // deliberate classpath loading (incubator modules, see above) and stays.
    // The console log writer prints through System.out, whose charset is the
    // platform's (`stdout.encoding`) — on Windows a legacy code page, in which
    // the em dashes and arrows our log messages use cannot be written. Pinning
    // both streams to UTF-8 makes what the app prints match what it writes to
    // the rolling log file, so a line copied out of a terminal is the line the
    // file holds (field report 2026-09-12: an em dash arriving as "´┐¢").
    // A terminal still has to *read* UTF-8 — `chcp 65001` on a legacy Windows
    // console — but that is the reader's half, and this is ours.
    // -Djavafx.enablePreview: ShellFX's window needs JavaFX's HeaderBar preview
    // API (MADR 0032); jpackage takes these arguments over for the packaged app.
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED",
            "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-Djavafx.enablePreview=true")
}

// `gradlew run` is the from-source development launch, and it cannot restart the
// app the way `just loop` does — but it should at least say so. The
// "Restart to update" button exits with 55 (`AppUpdate.RESTART_EXIT_CODE`), which
// JavaExec otherwise reports as `finished with non-zero exit value 55` on top of a
// red BUILD FAILED, giving no hint that the app did exactly what it was told
// (field report 2026-09-12).
tasks.named<JavaExec>("run") {
    isIgnoreExitValue = true
    doLast {
        // getOrElse, not get: a missing result must not break `gradlew run` itself.
        val code = executionResult.map { it.exitValue }.getOrElse(0)
        if (code == 55) {
            logger.lifecycle("")
            // Same words as `AppUpdate.actionHint(false)`, the update window's line.
            logger.lifecycle("The app quit for an update (exit 55) and does not come back by itself —")
            logger.lifecycle("use `just loop`, which pulls, rebuilds and starts it again.")
        } else if (code != 0) {
            throw GradleException("The app exited with $code")
        }
    }
}

// A failing test must be diagnosable from the console alone: CI uploads no test
// report (artifact budget), so Gradle's default one-line
// "java.lang.AssertionError at FooTest.java:117" is all a red build leaves
// behind — and an assertion's *message* is exactly where its diagnosis lives.
fun Test.logFailuresInFull() {
    testLogging {
        events("failed")
        exceptionFormat = TestExceptionFormat.FULL
        showExceptions = true
        showCauses = true
        showStackTraces = true
    }
}

tasks.test {
    // UI tests (@Tag("ui")) need a display and boot the whole app — kept out
    // of `build` so it stays green headless; run them via :app:uiTest.
    useJUnitPlatform {
        excludeTags("ui")
    }
    logFailuresInFull()
}

// UI automation (MADR 0014): TestFX tests driving the real app against a temp
// config dir on JavaFX 26's headless glass platform — no display needed, and
// the robot never touches the developer's real desktop. Fallback on a display:
// `just uitest-xvfb`, or `-Dglass.platform=` to use the native platform.
// Unit and UI tests log through the app's tinylog.properties, whose rolling
// file is ~/.contextswitcher/logs with 10 backups: every test JVM rolled the
// developer's real logs — a full UI run added ~9 files and pushed their own
// history out. The tests write under build/ instead (a `tinylog.*` system
// property overrides the file's key).
tasks.withType<Test>().configureEach {
    systemProperty("tinylog.writer2.file",
        layout.buildDirectory.file("test-logs/$name/contextswitcher_{count}.log").get().asFile.path)
}

tasks.register<Test>("uiTest") {
    group = "verification"
    description = "Runs the TestFX UI tests on JavaFX's headless glass platform"
    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath
    useJUnitPlatform {
        includeTags("ui")
    }
    // The tests boot the real main window, whose ShellFX shell needs the
    // HeaderBar preview API, as the app does (QueueTabFocusUiTest and every other UI test).
    jvmArgs("--enable-native-access=ALL-UNNAMED", "-Djavafx.enablePreview=true")
    // JavaFX 26's headless glass platform (JDK 24+): a pure-Java screen of
    // 1000x1000 with its own robot. A prototype with two quirks the tests work
    // around (`UiTestSupport.emulateWindowFocusChanges`, MADR 0014). Passed on
    // the command line it overrides this (`-Dglass.platform=gtk` for a display).
    systemProperty("glass.platform", System.getProperty("glass.platform", "headless"))
    // The app's remembered state (filters, sort, model/effort pick) goes through
    // Java Preferences; an in-memory store keeps the tests off the developer's
    // own on every OS (a `userRoot` redirect does not reach the Windows registry).
    jvmArgs("-Djava.util.prefs.PreferencesFactory=com.contextswitcher.ui.InMemoryPreferencesFactory")
    // Headless AWT (JavaFX does not need it) makes `Desktop.isDesktopSupported()`
    // false, so no test click starts the machine's real file manager or URL
    // handler. Such a child inherits the test JVM's output pipe and outlives
    // it, and Gradle then waits for the pipe to close after the last test —
    // the six-hour CI hangs.
    systemProperty("java.awt.headless", "true")
    // Likewise for the desktop integrations driven through `powershell`,
    // `explorer` and `wt` (LocalCommandRunner.NO_DESKTOP_SIDE_EFFECTS): a test
    // click on a folder button or a category switch must not focus Explorer,
    // switch the developer's virtual desktop or move their windows.
    systemProperty("contextswitcher.noDesktopSideEffects", "true")
    // Every test class boots the whole app in this one JVM; at Gradle's 512 MB
    // default the suite ran out of memory (it peaks above 1 GB) and failed at
    // random.
    maxHeapSize = "2g"
    logFailuresInFull()
}

// Forward -Dcontextswitcher.* from the Gradle invocation to the app JVM
// (e.g. -Dcontextswitcher.configDir=<dir> to run against a test config).
tasks.named<JavaExec>("run") {
    System.getProperties().stringPropertyNames()
        .filter { it.startsWith("contextswitcher.") }
        .forEach { systemProperty(it, System.getProperty(it)) }
}

// Self-contained testing build (MADR 0012): jpackage app image with a bundled
// JRE for the host OS, zipped by packageApp. jpackage cannot cross-build, so
// the Windows artifact comes from the windows-latest CI run (build.yml).
// The jpackage call itself is the io.github.danlewis783.jpackage plugin's
// (MADR 0020): it packages the runtimeClasspath, and owns build/jpackage/image
// as a task output — so a stale image is Gradle's problem, not ours.
jpackage {
    appName = "ContextSwitcher"
    mainClass = application.mainClass
    // The same JVM options the `run` task and the start scripts use — the
    // packaged launcher is how the app is actually started (`just run`), so a
    // second, drifting list here would mean the zip behaves unlike the
    // development run.
    javaOptions = application.applicationDefaultJvmArgs.toList()
    // Must be the project toolchain, not the JDK running Gradle: jpackage jlinks
    // the bundled runtime from its own JDK, so a Gradle on 21 would silently
    // package a Java 21 runtime that cannot load our Java 25 classes.
    jpackageJdkVersion = java.toolchain.languageVersion.map { it.asInt() }
    // Non-modular app (JavaFX on the classpath, see above): jlink a plain JRE;
    // jdk.unsupported for Unsafe (prism, pty4j); jdk.management for the
    // extended OperatingSystemMXBean (MemoryLog) — not part of java.se.
    addModules = listOf("java.se", "jdk.unsupported", "jdk.management")
    // The exe's own icon: Windows shows it in the taskbar, Alt+Tab and Task
    // Manager — the window icon (AppIcon) does not reach those. Built from the
    // extension PNGs: `convert extension/chrome/icon-{16,32,48,128}.png app/packaging/ContextSwitcher.ico`.
    if (hostOs == OperatingSystemFamily.WINDOWS) {
        icon = layout.projectDirectory.file("packaging/ContextSwitcher.ico")
    } else if (hostOs == OperatingSystemFamily.LINUX) {
        icon = rootProject.layout.projectDirectory.file("extension/chrome/icon-128.png")
        // The .desktop file registering contextswitcher://, and a deb control
        // file whose dependencies do not depend on the build machine's release.
        resourceDir = layout.projectDirectory.dir("packaging/linux")
    }
    vendor = "ContextSwitcher"
    // An MSI version is three numbers, the first two at most 255: the release
    // date 2026-12-17 is 26.12.17.
    appVersion = providers.gradleProperty("releaseDate")
        .map { it.drop(2).split("-").joinToString(".") { part -> part.toInt().toString() } }
        .orElse(version.toString())
    // `jpackageInstaller`, run by build.yml for releases and on request (MADR 0042).
    installer {
        // The plugin would install each version beside the one before.
        sideBySide = false
        aboutUrl = "https://github.com/contextswitcher/contextswitcher"
        // Here and not as the app's own description, which the Windows task manager shows as its name.
        extraArgs.addAll("--description", "Switches between tasks: terminal, editor, browser tabs, notes")
        if (hostOs == OperatingSystemFamily.WINDOWS) {
            types = listOf("msi")
            winPerUserInstall = true // no admin rights
            winMenu = true
            // Never change it: Windows recognizes an update of the installed app by it.
            winUpgradeUuid = "8a2d8454-107e-4167-ac2d-a2bdb67e8f09"
        } else if (hostOs == OperatingSystemFamily.LINUX) {
            types = listOf("deb", "rpm")
            licenseFile = rootProject.layout.projectDirectory.file("LICENSE")
            // The deb names its dependencies in packaging/linux/control; the
            // rpm by library, as the package names differ between distributions.
            extraArgs.addAll("--linux-shortcut", "--linux-rpm-license-type", "MIT",
                "--linux-package-deps", "libgtk-3.so.0()(64bit)")
        }
    }
}
val jpackageImage = tasks.named("jpackageImage")

tasks.register<Zip>("packageApp") {
    group = "distribution"
    description = "Zips the jpackage app image for distribution"
    from(jpackageImage)
    // Protocol registration next to the app image (https://github.com/contextswitcher/contextswitcher-private/issues/47): the scripts default
    // to the ContextSwitcher/ directory beside them.
    from(rootProject.layout.projectDirectory.dir("scripts"))
    archiveFileName = "ContextSwitcher-$version-$hostOs.zip"
}

// One command to test deep links (https://github.com/contextswitcher/contextswitcher-private/issues/47) from a source checkout without the CI
// zip: build the host-OS app image and register the contextswitcher:// handler
// against that exe. The registration scripts are reused (the exe path is passed
// explicitly), so this and the packaged zip register identically.
tasks.register<Exec>("registerUrlHandler") {
    group = "distribution"
    description = "Builds the app image and registers the contextswitcher:// URL handler (current user)"
    dependsOn(jpackageImage)
    val image = layout.buildDirectory.dir("jpackage/image/ContextSwitcher").get()
    val scripts = rootProject.layout.projectDirectory.dir("scripts")
    if (hostOs == OperatingSystemFamily.WINDOWS) {
        commandLine("cmd", "/c",
            scripts.file("register-url-handler.cmd").asFile.absolutePath,
            image.file("ContextSwitcher.exe").asFile.absolutePath)
    } else {
        commandLine("sh",
            scripts.file("register-url-handler.sh").asFile.absolutePath,
            image.file("bin/ContextSwitcher").asFile.absolutePath)
    }
}

// Spike https://github.com/contextswitcher/contextswitcher-private/issues/34: `gradlew :app:spikeTerminal [-Dspike.remote=user@host] [-Dspike.session=0]`
tasks.register<JavaExec>("spikeTerminal") {
    group = "application"
    description = "Runs the JediTerm + pty4j embedded-terminal spike (#34, MADR 0007)"
    classpath = sourceSets["main"].runtimeClasspath
    mainClass = "com.contextswitcher.spike.SpikeLauncher"
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    System.getProperties().stringPropertyNames()
        .filter { it.startsWith("spike.") }
        .forEach { systemProperty(it, System.getProperty(it)) }
}
