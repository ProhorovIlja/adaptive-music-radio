extension {
    name = "extensions/extension.mpe"
}

android {
    namespace = "io.github.prohorovilja.radio"
    sourceSets.getByName("main").java.srcDir(rootProject.file("core/src/main/java"))
    sourceSets.getByName("main").java.srcDir(rootProject.file("android-adapter/src/main/java"))
}
