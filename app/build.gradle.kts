import java.util.Properties

plugins {
    id("com.android.application")
}

val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.reader(Charsets.UTF_8)?.use(::load)
}

// 릴리스 서명: local.properties의 dokkaebi.signing 이 가리키는 파일(저장소 밖)에서 키 정보를 읽습니다. 없으면 서명 없이 빌드됩니다.
val signingProps = Properties().apply {
    localProps.getProperty("dokkaebi.signing")?.let(::file)?.takeIf { it.exists() }?.reader(Charsets.UTF_8)?.use(::load)
}

android {
    namespace = "kr.ac.lecture.mobilegame"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        applicationId = "kr.ac.lecture.mobilegame"
        minSdk {
            version = release(24)
        }
        targetSdk {
            version = release(37)
        }
        versionCode = 1
        versionName = "0.1.0"

        // 점검 도구(홈 화면 왼쪽 위)를 보일지 정합니다. 릴리스 빌드에서는 숨깁니다.
        buildConfigField("boolean", "DEBUG_BLOCK", "true")
        // 토벌 시간 서버 주소: 보안 때문에 저장소에 올리지 않고 local.properties의 dokkaebi.server에서 읽습니다. 없으면 토벌 시간을 기기 시계로만 잽니다.
        buildConfigField("String", "SERVER_URL", "\"${localProps.getProperty("dokkaebi.server").orEmpty()}\"")
    }

    signingConfigs {
        if (signingProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(signingProps.getProperty("storeFile"))
                storePassword = signingProps.getProperty("storePassword")
                keyAlias = signingProps.getProperty("keyAlias")
                keyPassword = signingProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            signingConfigs.findByName("release")?.let { signingConfig = it }
            buildConfigField("boolean", "DEBUG_BLOCK", "false")
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // Android의 org.json은 단위 테스트에서 비어 있으므로 실제 구현을 넣습니다.
    testImplementation("org.json:json:20240303")
}
