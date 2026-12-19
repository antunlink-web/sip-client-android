# SIP client by Primelink – No Ads

Moderan Android SIP/VoIP klijent bez reklama i praćenja. Kotlin + Jetpack Compose + Material 3,
SIP jezgra: Linphone SDK (od faze 2).

- Package: `hr.primelink.sipclient`
- minSdk 26, targetSdk 36
- Licenca: GPL-3.0 (zbog Linphone SDK-a)
- Font: Manrope (SIL Open Font License, vidi `FONT-LICENSE-Manrope-OFL.txt`)

## Build i instalacija na spojeni telefon

```bash
./gradlew installDebug
adb shell am start -n hr.primelink.sipclient/.MainActivity
```

## Status

Faza 1 – kostur: tema (svijetla/tamna prema sustavu), navigacija, ekrani Biranje, Nedavni i SIP računi
s primjerima podataka. Pozivi još ne rade (faza 2).
