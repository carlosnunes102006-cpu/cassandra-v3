# Meus Remédios

Despertador de remédios para Android 8 ou mais novo.

Compilar (JDK 17+, Android SDK 35, Gradle 8.14.9):

```
cd lembrete-remedios
gradle :app:testDebugUnitTest :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

Regras: o alarme toca por 5 minutos e repete a cada 10 até você responder. A próxima dose é contada a
partir do momento em que você toca em "TOMEI".
