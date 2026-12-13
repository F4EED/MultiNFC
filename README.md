# multiNFC

Application Android pour créer plusieurs cartes de visite et les partager **sur place**, par NFC ou par QR code. Aucun compte, aucun serveur : les cartes restent dans une base locale du téléphone.

## Télécharger

Version **1.2.0**.

[Télécharger multiNFC-1.2.0.apk](https://github.com/F4EED/MultiNFC/releases/latest/download/multiNFC-1.2.0.apk)

L’archive est aussi sur la page [Releases](https://github.com/F4EED/MultiNFC/releases). Android 8.0 ou plus est requis. À la première installation, autoriser cette source. Une version suivante, signée avec la même clé, se pose par-dessus l’application déjà installée.

## Fonctions

- Créer, modifier et supprimer des cartes, classées en **Personnel**, **Professionnel** et **Associatif** (Perso 1, Pro 2, Asso 3…).
- Renseigner identité, fonction, organisme, téléphones, e-mail, site, adresse et note.
- **Partager en NFC**
  - vers un autre téléphone, qui propose d’enregistrer le contact sans installer multiNFC ;
  - ou en programmant la carte sur un tag NFC (NTAG ou NDEF).
- **Partager en QR code** : le code est généré sur l’appareil et contient la carte au format vCard, lisible par un appareil photo.
- Conserver les cartes reçues, les enregistrer parmi ses cartes, ou les ajouter aux contacts du téléphone.

## Vie privée

L’application ne demande pas l’accès à Internet. Les cartes sont stockées dans une base Room privée (`cartes.db`). La sauvegarde automatique Android est désactivée (`android:allowBackup="false"`), pour éviter qu’un service cloud du système n’emporte ces données.

## Prérequis

- Android 8.0 (API 26) ou plus.
- Une puce NFC pour l’émission et la lecture. Sans NFC, la création des cartes et le QR code restent utilisables.
- JDK 17, Android SDK 37.0 et Android SDK Build-Tools 36.

## Compiler

Ouvrir le dossier dans Android Studio, ou en ligne de commande :

```bash
./gradlew assembleDebug
```

Sous Windows :

```bat
gradlew.bat assembleDebug
```

L’APK de debug est produit dans `app/build/outputs/apk/debug/`. Les tests unitaires (vCard, NDEF, QR) se lancent avec :

```bash
./gradlew test
```

Installer sur un appareil branché en USB :

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Partager une carte

1. Créer une carte et y mettre au moins un nom, un organisme, un téléphone ou un e-mail.
2. Ouvrir **Partager** et choisir la carte.
3. Choisir **NFC** ou **QR code**.

En NFC, deux usages :

| Mode | Ce téléphone | L’autre côté |
| --- | --- | --- |
| Téléphone | Écran allumé et déverrouillé, mode **Téléphone** | NFC activé, écran déverrouillé. multiNFC n'est pas nécessaire : le téléphone propose d'enregistrer le contact |
| Tag NFC | Mode **Tag NFC**, carte ou tag vierge ou réinscriptible maintenu au dos | Lecture du tag par n'importe quel téléphone NFC, ou par l'onglet **Reçues** |

Le téléphone émetteur se comporte comme un tag NFC Forum de type 4 et expose un message NDEF `text/x-vcard`. L’autre téléphone le lit avec son propre NFC, sans installer multiNFC, et propose d’enregistrer le contact. L’onglet **Reçues** sert à ranger dans multiNFC une carte lue sur un tag, ou émise par un autre téléphone.

Le QR code reprend la même vCard. Il est calculé sur l’appareil (ZXing), sans appel réseau.

## Technique

- Kotlin, Jetpack Compose, Material 3
- Room pour les cartes et les cartes reçues
- Émulation de carte NFC (`HostApduService`) et mode lecteur pour écrire ou lire un tag
- QR code vCard généré localement

```
app/src/main/java/fr/multinfc/cartes/
  data/    modèles, Room, vCard, QR
  nfc/     émulation HCE et lecture / écriture de tags
  ui/      écrans Cartes, Partager, Reçues et édition
```

Identifiant d’application : `fr.multinfc.cartes`.
