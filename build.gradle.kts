import org.zaproxy.gradle.addon.AddOnStatus
import org.zaproxy.gradle.addon.misc.ConvertMarkdownToHtml

plugins {
    `java-library`
    id("org.zaproxy.add-on") version "0.13.1"
    id("com.diffplug.spotless")
    id("org.zaproxy.common")
}

description = "Asks an AI agent (an LLM at automatio.ai that searches the web) about an alert or a message."

zapAddOn {
    addOnId.set("automatio")
    addOnName.set("Automatio")
    zapVersion.set("2.17.0")
    addOnStatus.set(AddOnStatus.ALPHA)

    releaseLink.set("https://github.com/automatio-co/automatio-zap/compare/v@PREVIOUS_VERSION@...v@CURRENT_VERSION@")
    unreleasedLink.set("https://github.com/automatio-co/automatio-zap/compare/v@CURRENT_VERSION@...HEAD")

    manifest {
        author.set("Automatio")
        url.set("https://www.zaproxy.org/docs/desktop/addons/automatio/")
        repo.set("https://github.com/automatio-co/automatio-zap")
        changesFile.set(tasks.named<ConvertMarkdownToHtml>("generateManifestChanges").flatMap { it.html })

        dependencies {
            addOns {
                register("commonlib") {
                    version.set(">= 1.36.0 & < 2.0.0")
                }
            }
        }
    }
}

java {
    val javaVersion = JavaVersion.VERSION_17
    sourceCompatibility = javaVersion
    targetCompatibility = javaVersion
}

spotless {
    java {
        // Instead of the licence header of the ZAP team.
        clearSteps()
        googleJavaFormat("1.25.2").aosp()
        licenseHeader(
            """
            /*
             * Copyright (c) 2027 Automatio OÜ
             *
             * SPDX-License-Identifier: MIT
             */
            """.trimIndent() + "\n",
        )
    }
    kotlinGradle {
        ktlint()
    }
}

dependencies {
    compileOnly("org.zaproxy.addon:commonlib:1.36.0")
    implementation("org.commonmark:commonmark:0.33.0")
    implementation("org.commonmark:commonmark-ext-gfm-tables:0.33.0")
    implementation("org.commonmark:commonmark-ext-autolink:0.33.0")

    testImplementation("org.zaproxy.addon:commonlib:1.36.0")
    testImplementation(platform("org.junit:junit-bom:5.14.5"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.processResources {
    from("THIRD-PARTY.txt") { into("META-INF") }
}

tasks.test {
    useJUnitPlatform()
}
