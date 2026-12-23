# SiryxCleaner — nettoyeur Android 13+

**Créé par Prince Simbi** · © 2027 Prince Simbi · Version **3.8** (code 13)
Portfolio : https://princesimbi.vercel.app

Application de nettoyage Android (Android 13 et supérieur) : analyse du stockage,
gros fichiers, doublons, médias des applications (WhatsApp, Telegram, Instagram…),
applis inutilisées, fichiers temporaires et résidus, avec un **agent IA** intégré
(Grok/xAI ou Groq) qui cherche, analyse, crée des dossiers/fichiers et nettoie —
toute suppression ou déplacement demande ton accord. L'agent accepte désormais
aussi les **vocaux** (transcrits par Whisper) et les **images** (analyse vision).

## Télécharger l'APK (version 3.8)

- **Release GitHub v3.8** : https://github.com/PrinceSimbi-oss/SiryxCleaner/releases/tag/v3.8
  (fichier `SiryxCleaner-v3_8.apk` — installe-le directement sur ton téléphone)
- Ou via **Actions → Build SiryxCleaner APK → Artifacts → SiryxCleaner-APK**
  (artefact valable 30 jours).

## Compiler

```sh
./gradlew assembleDebug
# APK généré : app/build/outputs/apk/debug/app-debug.apk
```

Prérequis : JDK 17, Android SDK 35. Pour un build local avec une clé de service,
définis `SIRYX_GROQ_API_KEY` dans `local.properties` (ce fichier est ignoré par Git).
Ne mets jamais de clé dans le code ou un commit. Le workflow GitHub Actions
(`.github/workflows/build.yml`) compile l'APK sans clé intégrée, sauf configuration
explicite d'un secret de build dans le dépôt.

## Documentation

Voir [LISEZMOI.md](LISEZMOI.md) : installation, autorisations, limites d'Android
et confidentialité.

Le nettoyage reste sur le téléphone. La permission Internet sert à l'agent IA
et envoie les prompts à Groq. La version publiée préconfigure une clé dans l'APK :
elle est extractible par analyse du fichier et ne doit pas être considérée comme
un secret. La limite de 20 prompts/jour est stockée localement, par installation,
et n'est pas un contrôle antifraude (effacer les données ou réinstaller peut la
réinitialiser). Les vocaux sont transcrits par le modèle audio configuré puis
supprimés de l'appareil ; les images jointes sont envoyées au modèle vision à l'envoi.

---

## Historique des versions — toutes les améliorations

> Ce journal est maintenu à chaque nouvelle version : chaque entrée décrit
> ce qui a été ajouté ou corrigé dans la version concernée.

### Version 3.8 — Agent préconfiguré et quota quotidien *(actuelle)*

- **Agent Groq prêt à l'emploi** : la clé est injectée au build depuis `local.properties`,
  fichier local ignoré par Git; sa valeur n'est pas dans les sources, commits ni la
  documentation. Une clé personnelle peut toujours remplacer la configuration.
- **Limite locale de 20 prompts par jour** : un prompt accepté compte une fois, y compris
  avec une image; les appels d'outils et étapes internes ne consomment pas d'unités.
  Le compteur est stocké sur l'appareil, repart à zéro au changement de date locale et
  bloque l'envoi dès 20.
- **Compteur discret** `utilisés/20` dans le coin supérieur droit de l'écran Agent IA.
- **Limite de sécurité** : une clé distribuée dans un APK peut être extraite et utilisée
  hors de l'application. Le quota local n'est pas imposable à distance; protéger la clé
  contre un usage externe nécessiterait un service backend ou des clés individuelles.

### Version 3.7 — Appels d'outils fiables, notifications, horaires et récupération depuis l'accueil

- **Erreur API 400 sur les actions fichier corrigée** : une erreur d'API ne marque plus
  durablement le modèle comme incapable d'utiliser des outils et ne relance plus en
  silence la tâche sans outils. Les demandes ambiguës et les instructions de fichiers
  (créer, écrire, déplacer, chercher, etc.) sont envoyées avec les outils en mode
  `auto`. En cas de modèle incompatible, l'app l'indique clairement et ne prétend pas
  que l'action a été effectuée.
- **Notification de réponse de l'agent** : si tu quittes SiryxCleaner pendant une
  tâche, une notification apparaît quand l'agent a terminé. Elle ne révèle pas le
  contenu de la réponse sur l'écran verrouillé; touche-la pour revenir au chat.
- **Rappels personnalisables** : coche les jours de la semaine et choisis l'heure.
  Le rappel se déclenche si le stockage dépasse 80 %; Android peut retarder légèrement
  l'envoi selon les économies de batterie. Au moins un jour reste sélectionné.
- **Récupération depuis le tableau de bord** : après « Analyser mon téléphone », le
  bouton **« Récupérer de l'espace »** ouvre un récapitulatif avec les actions concrètes
  pour caches, doublons et anciens médias. Les fichiers personnels restent à sélectionner
  et confirmer; le chiffre annoncé reste une estimation, pas une promesse de suppression.

### Version 3.6 — Accessibilité débloquée et bouton cache qui agit immédiatement

- **Bouton cache réparé définitivement** : l'ancien bouton attendait un écran système
  « vider tous les caches » qui n'existe pas sur la plupart des téléphones, d'où le
  « rien ne se passe » au clic. Désormais, chaque appui a un effet visible immédiat :
  - accessibilité active : **nettoyage appli par appli réel** (réglages de chaque appli
    → « Stockage » → « Vider le cache », confirmation des dialogues système incluse) ;
  - accessibilité inactive : le cache de SiryxCleaner est vidé sur-le-champ **et** le
    guide d'activation s'ouvre tout de suite, sans attendre un écran fantôme.
- **Dialogue « paramètre restreint » réécrit** : il explique pourquoi Android bloque
  (APK installé hors Play Store), précise que le réglage se trouve dans le menu **⋮**
  de la page **Infos de l'application** (et non dans « Autorisations », où tout est déjà
  accepté), et propose deux boutons numérotés qui ferment le dialogue avant d'ouvrir
  l'écran système : « 1. Infos de SiryxCleaner » puis « 2. Accessibilité ».
- **Mode manuel sans accessibilité** : chaque appli de la liste ouvre directement ses
  réglages ; le sous-texte indique le chemin exact (Stockage → « Vider le cache »).
- Aucune appli normale ne peut contourner la protection Android : l'autorisation des
  paramètres restreints se fait une seule fois, à la main, par l'utilisateur. Après
  cette étape, le nettoyage 1 clic fonctionne sans autre blocage.

### Version 3.5 — Le bouton cache ne fait plus jamais « rien »

- **Bouton « Demander à Android de libérer les caches » réparé** : avant, sur la plupart
  des téléphones, il lançait un écran système qui **n’existe pas** (Android ne fournit
  aucun écran « vider tous les caches » à une appli normale) : appui = rien ne se
  passait. Désormais, chaque appui a un effet visible :
  - accessibilité active + mesure par appli : **vrai nettoyage appli par appli**
    (réglages de chaque appli → « Stockage » → « Vider le cache », dialogues système
    confirmés automatiquement) ;
  - accessibilité active sans mesure par appli : le cache de SiryxCleaner est vidé
    immédiatement + guidage vers l’autorisation de mesure ;
  - accessibilité inactive : tentative de l’écran système global, sinon **dialogue
    guidé d’activation** (paramètre restreint, une seule fois) avec boutons directs.
- Le bouton s’appelle honnêtement **« Activer le nettoyage du cache (1 clic) »** tant
  que l’accessibilité n’est pas active, puis **« Vider le cache des applications »**.
  Un texte clair sous le bouton explique la limite Android au lieu de laisser croire
  à un écran de nettoyage global qui n’existe pas.

### Version 3.4 — Cases qui se cochent enfin + cache vraiment nettoyé

- **Cases à cocher réparées partout** : dans « Médias des applis » (WhatsApp, Telegram…),
  les gros fichiers, les doublons, l’analyse « Autres » et les résultats de l’agent,
  la ligne et sa case basculaient **deux fois** au même appui (la ligne gérait le clic
  et la case rappelait la même bascule) : la sélection s’annulait aussitôt, impossible
  de cocher. Désormais un seul gestionnaire de clic par ligne, case en lecture seule,
  et **ligne surlignée** quand elle est cochée.
- **Options toujours visibles** : en bas de chaque écran à cases, on voit en permanence
  **Tout / Aucun / Inverser**, le nombre d’éléments sélectionnés et le bouton
  **Supprimer** (désactivé avec le texte « Coche des éléments… » tant qu’il n’y a rien
  de coché). Avant, le bouton n’apparaissait qu’après une sélection… qui ne pouvait
  jamais se faire à cause du bug ci-dessus.
- **Bouton cache qui nettoie vraiment** : l’écran « Cache des applications » lance
  désormais, quand l’accessibilité est active, le **nettoyage appli par appli**
  (ouverture des réglages de chaque appli → « Stockage » → « Vider le cache »),
  avec progression et bouton Arrêter. Le moteur confirme aussi les boîtes de
  dialogue système (« Vider le cache ? ») quand elles apparaissent. Sans
  accessibilité, le bouton tente l’écran système global puis guide vers
  l’activation du nettoyage 1 clic au lieu de ne rien faire. Message clair si le
  service n’est pas prêt ou s’il n’y a aucun candidat.
- **Accessibilité** : le dialogue guidé « paramètre restreint » reste affiché tant
  que le service n’est pas actif, avec les boutons directs vers Accessibilité et
  vers les Infos de SiryxCleaner (⋮ → « Autoriser les paramètres restreints »).

### Version 3.3 — Barre de saisie refaite + bon modèle vision

- **Barre de saisie du chat IA entièrement refaite** : une **seule frame bordée** qui
  prend toute la largeur horizontale. À l’intérieur, en haut à gauche : les boutons
  **+** (image) et **micro** en **vraies icônes Material** (plus d’emojis), avec le
  choix Galerie/Photo animé juste au-dessus. En dessous : le champ de saisie **sans
  bordure interne**, en **petite police (14 sp)**, et le bouton **Envoyer à droite**.
  Le contour appartient uniquement à la frame, ce qui donne l’impression d’un seul bloc.
- **Correction du modèle vision (erreur 400 corrigée)** : sur Groq, l’image partait au
  modèle texte `openai/gpt-oss-120b`, qui ne sait pas lire les images
  (« messages[2].content must be a string »). Désormais, Groq utilise automatiquement
  **`qwen/qwen3.8-27b`** — le modèle vision officiel Groq (texte + image, d’après la
  documentation Groq et la console du créateur) — avec un repli automatique sur
  `meta-models/muse-spark-open` si besoin. Sur xAI, le modèle Grok principal (qui voit
  les images) est conservé. Le réglage « Modèle vision » reste modifiable manuellement.
- Dépendance ajoutée : `material-icons-extended` pour les vraies icônes micro, plus,
  image, appareil photo et stop.

### Version 3.2 — Vocaux Whisper + analyse d'images

- **🎙️ Vocaux pour l'agent IA** : nouveau bouton micro dans le chat. Tu parles,
  tu réappuies sur le micro : l'audio est envoyé au **modèle de transcription**
  (Whisper — `whisper-large-v3-turbo` / `whisper-large-v3` sur Groq, d'après la
  console du créateur), et le **texte transcrit apparaît dans le champ de saisie**.
  Tu peux le modifier, puis seulement tu appuies sur Envoyer — rien ne part tout seul.
  Permission micro (`RECORD_AUDIO`) demandée à la première utilisation ;
  l'audio est supprimé après transcription.
- **🖼️ Images pour l'agent IA** : bouton ➕ → **Galerie** ou **Photo** (appareil photo).
  L'image jointe s'affiche en aperçu (retraitable), part au **modèle vision**
  (Grok voit les images ; sur Groq, modèle vision choisi dans les réglages) avec
  ton message, et la réponse de l'agent s'affiche dans le chat. L'image apparaît
  aussi dans ta bulle de message.
- **Réglages agent enrichis** : champs « Modèle audio » et « Modèle vision »
  (options avancées), vides = valeurs automatiques selon le fournisseur.
- Modèle **Orphee** (synthèse vocale Groq) : volontairement non utilisé ici —
  c'est un modèle de *lecture* à voix haute, pas de transcription.

### Version 3.1 — Les 8 correctifs demandés

1. **Clavier du chat IA** : la barre de saisie reste collée au clavier, sans grand
   vide (un seul padding système + `adjustResize` + scroll stabilisé).
2. **Erreur 400 « tool calling »** : les messages de discussion partent **sans
   outils** ; seuls les messages de nettoyage utilisent les outils. Si le modèle
   refuse les outils, l'app réessaie automatiquement sans outils et ne lui en
   renvoie plus. Modèles Groq priorisés d'après la console : **GPT OSS 120B/20B**
   et **Qwen3** (compatibles outils) ; Whisper/Orphee exclus du chat.
3. **Année** : © **2027** Prince Simbi partout.
4. **À propos** : lien cliquable vers le portfolio https://princesimbi.vercel.app
5. **Bouton « Demander à Android de libérer les caches »** : ouvre le vrai écran
   système quand il existe, sinon les infos de l'appli + explication
   (avant : rien ne se passait au clic).
6. **Accessibilité « paramètre restreint »** : dialogue guidé pas à pas pour
   autoriser les paramètres restreints (Infos de l'appli → ⋮ →
   « Autoriser les paramètres restreints »), une seule fois + `canRequestFilterKeyEvents`.
7. **Écran WhatsApp** : actions fiabilisées (sélection, inversion, suppression
   avec bilan d'échecs, repli si le scan échoue).
8. **Toutes les applis** : l'écran devient « **Médias des applis** » et traite
   WhatsApp, Telegram, Instagram, TikTok, Messenger, Facebook, Snapchat, Viber,
   Signal, Discord, LINE, KakaoTalk, Skype et Messages Google.

### Version 3.0 — Agent IA et contrôle total

- **Agent IA** (onglet en haut de l'accueil) : chat avec Grok (xAI) ou Groq.
  Il analyse le stockage, cherche des fichiers (et donne leur chemin), trouve les
  doublons et les plus gros fichiers, crée des dossiers et des fichiers (code
  compris), déplace, renomme, nettoie. Toute suppression, déplacement ou
  remplacement demande ton accord par un bouton. Résultats cochables, avec
  « Copier le chemin » et « Voir le dossier ».
- **Réglages de l'agent** : clé API (fournisseur et modèle trouvés
  automatiquement), lecture du contenu des fichiers texte (désactivée par défaut).
- **WhatsApp** : filtres d'ancienneté, tri, liste des fichiers avec miniatures,
  sélection fine, tout / aucun / inverser, option « inclure mes envois ».
- **Listes de fichiers** : tri (poids, date, nom), tout / aucun / inverser.
- **Réglages** : seuil des gros fichiers, délai des applis inutilisées, rappel,
  état de chaque autorisation.
- **Animations** : transitions entre écrans, cartes en cascade, effet d'appui,
  pourcentage animé, chat animé.
- Correctifs de compilation inclus dans cette version : clashs JVM des setters
  du ViewModel résolus, wrapper Gradle 8.9 ajouté.

### Version 2.2 — Mesure du stockage précise et cache système

- **Nouvelle icône Siryx** : le monogramme « S » comme icône adaptative.
- **Cache sans Accessibilité** : demande à Android d'afficher son parcours de
  consentement pour libérer des caches.
- **Mesure du stockage améliorée** : `StorageStatsManager` (capacité et espace
  libre Android) avec `StatFs` en secours ; unités décimales.
- **Répartition plus honnête** : statistiques système du stockage partagé,
  catégories avec applis ignorées / données partielles / recouvrements expliqués.
- **Analyse « Autres » complète** : répartition du stockage (applis, données,
  cache, photos, vidéos, audio, documents) et nettoyage de : fichiers temporaires
  (.tmp, .bak, .old…), miniatures et caches cachés (.thumbnails, .cache),
  journaux (.log, .dmp), dossiers vides, installateurs APK, archives de +50 Mo,
  vieux téléchargements (+60 jours) et restes d'applis désinstallées (Android/media).
  Les catégories sans risque sont cochées par défaut ; confirmation avant suppression.
- **Dossiers les plus lourds** du stockage listés.
- **Interface refaite** : thème sombre violet/cyan, anneau en dégradé, cartes modernes.
- Signature « Prince Simbi » : accueil, À propos, notification, description
  d'accessibilité et métadonnée du manifest.

### Versions 1.x — Premières bases (création du projet)

- **Création de SiryxCleaner** : application Android 13+ de nettoyage
  (analyse du stockage, gros fichiers, doublons, captures d'écran,
  applis inutilisées, rappel de nettoyage).
- **Scan du téléphone** : `PhoneScanner` (médias, applis, RAM, batterie)
  et `OtherScanner` (catégorie « Autres »).
- **Nettoyage 1 clic par Accessibilité** (`AutoCleaner`) : automatisation
  facultative des réglages application par application.
- **Workflow GitHub Actions** : compilation automatique de l'APK
  (`Build SiryxCleaner APK`) à chaque push, artefact téléchargeable 30 jours.
- **Modernisation de l'interface** et réparation du workflow de compilation APK.
- Correctifs de compilation : import Compose manquant (`Box`), clashs JVM
  des setters du ViewModel (`setWaTree`/`setReminder` renommés).
