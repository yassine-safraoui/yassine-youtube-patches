extension {
    name = "extensions/yassine-youtube.mpe"
}

android {
    namespace = "app.yassine.extension.youtube"

    testOptions.unitTests.isReturnDefaultValues = true
}

dependencies {
    // YouTube has its own copy.
    compileOnly(libs.protobuf)

    testImplementation(libs.junit)
    testImplementation(libs.json)
}
