# Gnome Library — application mobile Android + iOS

## En une phrase
App de bibliothèque personnelle : on scanne le code-barres (ISBN) d'un livre, l'app récupère
ses infos (Google Books, puis Open Library en secours), et on le range dans sa bibliothèque
et éventuellement dans un « lieu » (étagère, carton…). Tout est stocké sur le téléphone.

## Stack (réelle — ne rien ajouter sans demander)
- Kotlin 2.2, **Kotlin Multiplatform** + **Compose Multiplatform** 1.8 (Material 3), un seul module `composeApp`
- Réseau : Ktor 3 (OkHttp sur Android, Darwin sur iOS) + kotlinx.serialization
- Images : Coil 3 · Dates : kotlinx-datetime
- Codes-barres : Android = Google code scanner + ML Kit ; iOS = AVFoundation + Vision
- **Pas** de Room, DataStore, Hilt/Koin, ViewModel, Navigation Compose, ni de tests pour l'instant.
- Toutes les versions sont dans `gradle/libs.versions.toml` (et seulement là).

## Commandes
- Le wrapper `gradlew` n'est **pas** dans le repo : build et lancement via Android Studio
  (config `composeApp`). Si `gradlew` existe : `./gradlew :composeApp:assembleDebug`.
- Vérifier que ça compile après chaque modif (au minimum la cible Android).
- iOS ne se compile que sur Mac : sur Windows, impossible de vérifier `iosMain` → le signaler.

## Architecture
```
composeApp/src/
  commonMain/kotlin/com/mybookshelf/app/   ← code partagé : travailler ici en priorité
    App.kt                 racine : barre du haut, menu du bas, `when` sur la page courante
    navigation/Screen.kt   enum des pages du menu
    data/                  logique métier + état (objets singleton)
    files/  scanner/       `expect` des fonctions qui dépendent de la plateforme
    ui/screens/<page>/     une page = un dossier (ou un fichier si petite)
    ui/components/         composants réutilisés par plusieurs pages
    ui/theme/Theme.kt      couleurs
  androidMain/  iosMain/   les `actual` (fichiers `Nom.android.kt` / `Nom.ios.kt`)
iosApp/                    projet Xcode (simple enveloppe Swift)
```

## Conventions du projet
- **État** : objets singleton dans `data/` (`Library`, `Places`…) qui exposent des `StateFlow` ;
  les écrans les lisent avec `collectAsState()`. Pas de ViewModel : ne pas en introduire.
- Les modifications de `Library` / `Places` se font sur le thread principal (voir le KDoc de `Library`).
- **Code plateforme** : `expect` dans `commonMain`, `actual` dans `androidMain` **et** `iosMain`.
  Ne jamais oublier le côté iOS.
- **Écrans** : état local avec `remember` / `rememberSaveable` ; les sous-composables reçoivent
  des données et des callbacks (`onOpen`, `onNew`…), pas les singletons. Un gros écran se découpe
  en plusieurs fichiers dans son dossier (cf. `ui/screens/places/`).
- **Nouvelle page** : suivre « How to add a new page » du README (Screen.kt + écran + `when` dans App.kt).
- **Textes de l'UI** : en anglais, écrits directement dans le code (pas de `strings.xml` /
  ressources Compose pour l'instant).
- **Commentaires** : le projet est lu par des débutants. Chaque fichier/objet a un KDoc qui dit
  à quoi il sert ; les commentaires expliquent le pourquoi en mots simples. Garder ce ton.
- Pas de `@Preview` obligatoire.

## Données sauvegardées — attention
- Les livres sont stockés en JSON (`LibraryStorage`, clé `"library"`) et lus avec `ignoreUnknownKeys`.
- Tout nouveau champ de `BookInfo`, `Place`, `Corrections`… doit avoir une **valeur par défaut**,
  sinon les bibliothèques déjà sauvegardées ne se chargent plus.
- Ne jamais renommer ni supprimer un champ sérialisé ou une clé de stockage sans prévoir la reprise
  des anciennes données. Idem pour les colonnes du CSV (`BookCsv.kt`) : les anciens exports
  doivent rester importables.

## À ne pas toucher sans demander
- Le package `com.mybookshelf.app` et l'`applicationId` (les changer = une autre app pour le téléphone).
- Les versions dans `libs.versions.toml`, `composeApp/build.gradle.kts`, `AndroidManifest.xml`, `Info.plist`.
- `iosApp/` (config Xcode, `TEAM_ID`).

## Git
- Messages de commit : une phrase courte en anglais qui dit ce que ça change pour l'utilisateur
  (ex : « Export and import books as CSV »). C'est le style du projet ; il remplace ici
  la règle Conventional Commits du CLAUDE.md global.

## Pièges connus du projet
- Scanner sur émulateur Android : il faut une image système « Google Play », sinon taper l'ISBN.
<Ajouter ici chaque erreur que Claude refait.>
