plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.linkbox"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.linkbox"
        minSdk = 26
        targetSdk = 34
        versionCode = 8
        versionName = "1.5.1"

        // 版本与项目地址只在这里定义，UI 一律读 BuildConfig，禁止硬编码。
        buildConfigField("String", "GITHUB_REPO_URL", "\"https://github.com/hseons/LinkBox\"")
        buildConfigField("String", "GITHUB_RELEASES_URL", "\"https://github.com/hseons/LinkBox/releases\"")
        buildConfigField("String", "GITHUB_ISSUES_URL", "\"https://github.com/hseons/LinkBox/issues\"")
        vectorDrawables { useSupportLibrary = true }
    }

    signingConfigs {
        // 首发自测包使用本机 debug keystore 签名，保证 Release APK 可直接安装。
        // 正式上架前替换为自有 keystore，并妥善保管。
        create("localRelease") {
            storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("localRelease")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ""
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs = freeCompilerArgs + "-opt-in=kotlin.RequiresOptIn"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.14" }

    // 更新日志直接打包仓库的 docs/CHANGELOG.md，发版只改一个文件。
    // 只把 docs/CHANGELOG.md 复制一份进 assets，开发文档不进 APK
    val changelogAssetsDir = layout.buildDirectory.dir("generated/changelogAssets")
    sourceSets.getByName("main").assets.srcDir(changelogAssetsDir)
    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "META-INF/DEPENDENCIES")
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.17.2")
    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}

/** 把仓库里的 docs/CHANGELOG.md 复制进 assets，作为应用内更新日志的唯一来源。 */
val copyChangelogToAssets by tasks.registering(Copy::class) {
    from(rootProject.file("docs/CHANGELOG.md"))
    into(layout.buildDirectory.dir("generated/changelogAssets"))
}

tasks.matching { it.name == "preBuild" }.configureEach { dependsOn(copyChangelogToAssets) }
