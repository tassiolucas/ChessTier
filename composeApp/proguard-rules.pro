# R8 do release (#509, AC-REL-10). Mantenha este arquivo curto: cada -keep devolve bytes ao APK.
# As libs trazem as próprias regras de consumidor (AndroidX, Compose, kotlinx.serialization, Ktor, Firebase, Media3);
# aqui ficam só os casos do app que elas não cobrem.

# kotlinx.serialization: o plugin gera Companion.serializer() e $$serializer, achados por nome/ reflexão leve.
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.chesstier.**$$serializer { *; }
-keepclassmembers class app.chesstier.** {
    *** Companion;
}
-if @kotlinx.serialization.Serializable class app.chesstier.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# Compose Multiplatform Resources: Res.* e os arquivos em composeResources são lidos por caminho, não por classe.
-keep class app.chesstier.resources.** { *; }

# Ktor: o logger SLF4J é opcional e não vem no Android.
-dontwarn org.slf4j.**
-dontwarn io.ktor.**.debug.**
-dontwarn java.lang.management.**

# Os motores (Stockfish, Lc0) são binários nativos executados por ProcessBuilder: sem JNI, nada a manter em Kotlin.
