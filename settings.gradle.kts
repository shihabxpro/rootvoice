pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()

        // sherpa-onnx has no Maven Central artifact: its AAR only ships with the
        // GitHub release. The release asset URL is
        //   .../releases/download/v2.0.4/sherpa-onnx-2.0.4.aar
        // so an artifact-only Ivy repo maps the coordinate onto that exact path.
        ivy {
            name = "sherpaOnnxReleases"
            url = uri("https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.4")
            patternLayout { artifact("[artifact]-[revision].[ext]") }
            metadataSources { artifact() }
            content { includeModule("k2fsa.sherpa", "sherpa-onnx") }
        }
    }
}

rootProject.name = "RootVoice"

include(":app")
include(":core:root")
include(":core:data")
include(":ai:llm")
include(":speech:stt")
include(":speech:tts")
