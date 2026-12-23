# SiryxCleaner — nettoyeur Android 13+
**Créé par Prince Simbi** · © 2027 Prince Simbi

## Installer sur ton téléphone
1. Installe **Android Studio** puis ouvre-le.
2. **File → Open** → choisis le dossier `SiryxCleaner` (celui qui contient `settings.gradle.kts`).
3. Attends la fin de « Gradle sync » (1re fois : plusieurs centaines de Mo). Accepte « Update Gradle / AGP » si proposé.
4. Branche ton téléphone (Débogage USB) et clique sur ▶ **Run**, ou **Build → Build APK(s)** puis installe `app/build/outputs/apk/debug/app-debug.apk`.

## Nouveautés de la version 2.2
- **Nouvelle icône Siryx** : le monogramme « S » de l’image fournie est utilisé seul comme icône adaptative de l’application; le texte du visuel n’est pas intégré à l’icône.
- **Cache sans Accessibilité** : SiryxCleaner peut demander à Android d'afficher son propre parcours de consentement pour libérer des caches. Android décide ce qu'il peut supprimer; selon l'appareil, ce parcours peut être indisponible. Le nettoyage application par application reste une action manuelle dans les réglages, ou une automatisation facultative.
- **Mesure du stockage améliorée** : l'écran principal utilise `StorageStatsManager` (capacité et espace libre Android) sur un thread de travail, avec `StatFs` uniquement en secours. Les unités affichées sont décimales, comme dans les réglages usuels.
- **Répartition plus honnête** : les statistiques système du stockage partagé sont privilégiées; les catégories affichent les applications ignorées, les données partielles et les recouvrements au lieu de présenter tout résidu comme du cache supprimable. Le cache est séparé lorsqu'Android l'inclut déjà dans l'espace libre récupérable.
- **Renommée SiryxCleaner**, signature « Prince Simbi » : écran d'accueil, écran « À propos », notification, description d'accessibilité et métadonnée du manifest.
- **Analyse « Autres »** : répartition complète du stockage (applis, données, cache, photos, vidéos, audio, documents) et ce qui reste d'inexpliqué, avec nettoyage de :
  fichiers temporaires (.tmp, .bak, .old, téléchargements interrompus), miniatures et caches cachés (.thumbnails, .cache), journaux (.log, .dmp), dossiers vides, installateurs APK, archives de +50 Mo, vieux téléchargements (+60 jours) et restes d'applis désinstallées (Android/media).
  Les catégories sans risque sont cochées par défaut ; APK, archives et téléchargements restent à cocher toi-même. Confirmation avant toute suppression.
- Liste des **dossiers les plus lourds** du stockage.
- Interface refaite : thème sombre violet/cyan, anneau en dégradé, cartes modernes, icône adaptative.

## Autorisations
Photos/vidéos/audios, accès à l'utilisation (statistiques par appli), notifications, et **accès à tous les fichiers** (pour l'analyse « Autres »). L'accessibilité n'est requise que pour l'automatisation facultative, jamais pour l'analyse ou la demande système de nettoyage. Internet est utilisé par l'Agent IA pour communiquer avec Groq; le nettoyage et l'analyse du stockage restent sur le téléphone.

## Limites d'Android (valables pour toutes les applis de nettoyage)
- Une part de « Autres / Système » appartient à Android (système, mises à jour, données protégées de `Android/data`) : aucune appli ne peut la supprimer. SiryxCleaner supprime tout ce qui est réellement accessible.
- Une appli normale ne peut pas effacer silencieusement le cache privé d'une autre. SiryxCleaner propose une demande de nettoyage global contrôlée par Android; le nettoyage individuel se confirme dans les réglages. L'accessibilité reste facultative pour l'automatisation et peut varier selon le fabricant.
- Pas de « boost RAM » : Android gère la mémoire seul.
- Si tu publies sur le Play Store, l'accès à tous les fichiers demande une justification à Google ; en APK installé directement, pas de problème.

## Compiler sans Android Studio (GitHub Actions)
1. Ouvre le dépôt [PrinceSimbi-oss/SiryxCleaner](https://github.com/PrinceSimbi-oss/SiryxCleaner).
2. Dans l'onglet **Actions**, sélectionne **Build SiryxCleaner APK** et ouvre la dernière exécution terminée avec succès.
3. Dans **Artifacts**, télécharge `SiryxCleaner-APK`, décompresse l'archive et installe `app-debug.apk`.
4. Le workflow vérifie que le fichier existe à `app/build/outputs/apk/debug/app-debug.apk` avant de publier l'artefact. Celui-ci reste téléchargeable pendant 30 jours.

## Version 3.0 — Agent IA et contrôle total
**Créé par Prince Simbi**

- **Agent IA** (onglet en haut de l'accueil) : chat avec Grok (xAI) ou Groq. Il analyse le stockage, cherche des fichiers (et donne leur chemin), trouve les doublons et les plus gros fichiers, crée des dossiers et des fichiers (code compris), déplace, renomme, nettoie. Toute suppression, déplacement ou remplacement demande ton accord par un bouton. Résultats cochables, avec « Copier le chemin » et « Voir le dossier ».
- **Réglages de l'agent** : clé API, adresse de l'API, modèle, lecture du contenu des fichiers texte (désactivée par défaut).
- **WhatsApp** : filtres d'ancienneté, tri, liste des fichiers avec miniatures, sélection fine, tout / aucun / inverser, option « inclure mes envois ».
- **Listes de fichiers** : tri (poids, date, nom), tout / aucun / inverser.
- **Réglages** : seuil des gros fichiers, délai des applis inutilisées, rappel, état de chaque autorisation.
- **Animations** : transitions entre écrans, cartes en cascade, effet d'appui, pourcentage animé, chat animé.

### Confidentialité
Le nettoyage reste sur le téléphone. L'agent IA envoie tes prompts et les noms, chemins et tailles de fichiers nécessaires à Groq. Dans la version 3.8, une clé est intégrée à l'APK : elle peut être extraite par analyse du fichier et ne constitue pas un secret. Une clé personnelle saisie dans l'app reste dans les préférences locales de l'appareil.

## Version 3.1 — correctifs demandés (2027)
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

1. **Clavier du chat IA** : la barre de saisie reste collée au clavier, sans grand vide (un seul padding système + `adjustResize`).
2. **Erreur 400 « tool calling »** : les messages de discussion partent sans outils ; seuls les messages de nettoyage utilisent les outils. Si le modèle refuse les outils, l'app réessaie automatiquement sans outils et ne lui en renvoie plus. Modèles Groq pris en charge d'après la console : GPT OSS 120B/20B et Qwen3 (compatibles outils), Whisper/Orphee exclus (audio).
3. **Année** : © 2027 Prince Simbi.
4. **À propos** : lien cliquable vers le portfolio https://princesimbi.vercel.app
5. **Bouton « Demander à Android de libérer les caches »** : ouvre désormais le vrai écran système quand il existe, sinon les infos de l'appli + explication (avant : rien ne se passait).
6. **Accessibilité « paramètre restreint »** : dialogue guidé pas à pas pour autoriser les paramètres restreints (Infos de l'appli → ⋮ → « Autoriser les paramètres restreints »), une seule fois.
7. **Écran WhatsApp** : actions fiabilisées (sélection, inversion, suppression avec bilan d'échecs, repli si le scan multi-apps échoue).
8. **Toutes les applis** : l'écran devient « Médias des applis » et traite WhatsApp, Telegram, Instagram, TikTok, Messenger, Facebook, Snapchat, Viber, Signal, Discord, LINE, KakaoTalk, Skype et Messages Google (dossiers `Android/media`), plus seulement WhatsApp.

## Version 3.2 — Vocaux Whisper + analyse d'images
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

- **🎙️ Vocaux** : bouton micro dans le chat de l'agent IA. Tu dictes ton message,
  l'audio est transcrit par le modèle Whisper configuré (Groq : `whisper-large-v3-turbo`
  par défaut, d'après la console Groq du créateur ; champ réglable dans Réglages →
  Agent IA → options avancées → « Modèle audio »), puis le **texte transcrit arrive
  dans le champ de saisie**. Tu le modifies si tu veux, puis tu appuies sur Envoyer —
  rien n'est envoyé à l'agent avant ton appui. Le fichier audio est supprimé après transcription.
- **🖼️ Images** : bouton ➕ → Galerie ou Photo. L'image jointe (aperçu retirable) est
  analysée par le modèle vision (Grok voit les images ; sur Groq, modèle vision réglable
  dans les options avancées) avec ton message ; la réponse s'affiche dans le chat et
  l'image apparaît dans ta bulle.
- Le modèle **Orphee** (synthèse vocale Groq) n'est pas utilisé pour la transcription :
  il lit du texte à voix haute, il ne transcrit pas l'audio. Whisper fait la transcription.
- Historique complet des versions (1.x → 3.8) : voir la section « Historique des
  versions » du README du dépôt GitHub.

## Version 3.3 — Barre de saisie refaite + bon modèle vision
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

- **Barre de saisie du chat IA** : une seule frame bordée pleine largeur. En haut à
  gauche dans la frame : boutons **+** et **micro** en vraies icônes Material (plus
  d’emojis). En dessous : champ sans bordure interne, petite police (14 sp), bouton
  Envoyer à droite. Le choix Galerie/Photo s’ouvre avec une animation douce.
- **Analyse d’images corrigée** : sur Groq, l’image est envoyée au modèle vision
  officiel **`qwen/qwen3.8-27b`** (texte + image), et non plus au modèle texte
  `gpt-oss-120b` qui refusait les images (erreur 400). Repli automatique prévu.
  Sur xAI, le modèle Grok principal est utilisé. Le modèle vision reste réglable
  dans Réglages → Agent IA → options avancées.

## Version 3.4 — Cases réparées + cache vraiment nettoyé
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

- **Cases à cocher** : corrigées dans « Médias des applis » (WhatsApp…), gros fichiers,
  doublons, « Autres » et résultats de l’agent. Avant, un appui basculait la ligne ET
  la case : la sélection s’annulait. Maintenant la ligne cochée est surlignée.
- **Options visibles** : Tout / Aucun / Inverser + compteur + bouton Supprimer sont
  affichés en bas de ces écrans en permanence.
- **Cache des applications** : quand l’accessibilité est active, le bouton principal
  lance le nettoyage appli par appli (réglages de chaque appli → « Vider le cache »,
  confirmation des dialogues système incluse). Sans accessibilité, il tente l’écran
  système global puis guide vers l’activation du nettoyage 1 clic.
- **Accessibilité « paramètre restreint »** : suis le dialogue guidé (Infos de
  SiryxCleaner → ⋮ → « Autoriser les paramètres restreints », une seule fois), puis
  active SiryxCleaner dans Accessibilité.

## Version 3.5 — Le bouton cache ne fait plus jamais « rien »
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

- **Bouton cache réparé** : l’ancien bouton lançait un écran système « vider tous les
  caches » qui n’existe pas sur la plupart des téléphones — appui = rien. Maintenant :
  accessibilité active → nettoyage appli par appli réel ; accessibilité inactive →
  dialogue guidé d’activation (paramètre restreint, une seule fois) au lieu d’un écran vide.
- Le bouton affiche « Activer le nettoyage du cache (1 clic) » tant que l’accessibilité
  n’est pas active, puis « Vider le cache des applications ».

## Version 3.6 — Accessibilité débloquée et bouton cache qui agit immédiatement
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

- **Bouton cache** : chaque appui a un effet visible. Accessibilité active → nettoyage
  appli par appli réel. Accessibilité inactive → cache de SiryxCleaner vidé sur-le-champ
  et guide d'activation ouvert tout de suite (plus aucun écran système inexistant attendu).
- **« Paramètre restreint »** : le dialogue réécrit explique que le réglage se trouve
  dans le menu **⋮** de la page **Infos de SiryxCleaner** → « Autoriser les paramètres
  restreints » (une seule fois, à la main — ce n'est pas dans « Autorisations »),
  puis l'activation dans Accessibilité → SiryxCleaner. Deux boutons numérotés ouvrent
  directement ces écrans.
- **Sans accessibilité** : touche une appli dans la liste → Stockage → « Vider le cache ».

## Version 3.7 — Outils fiables, notification, horaires et action de récupération
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

- **Erreur API 400 pendant les actions fichier** : les outils ne sont plus désactivés
  en mémoire après un échec, et l'application ne retente plus silencieusement une tâche
  sans outils. Les demandes fichier/actions passent en mode outils `auto`; si le modèle
  ne prend pas en charge les fonctions, l'erreur le dit sans prétendre que le fichier
  a été modifié.
- **Notification agent en arrière-plan** : une notification privée annonce la fin
  d'une réponse si SiryxCleaner n'est plus au premier plan. Appuie dessus pour ouvrir
  l'application et consulter le chat. Les notifications doivent être autorisées.
- **Rappels réglables** : choisis les jours cochés et l'heure. Un rappel est envoyé
  uniquement si le stockage dépasse 80 %. Android peut retarder l'heure affichée en
  fonction de l'optimisation de batterie.
- **Récupérer de l'espace** : après l'analyse sur l'accueil, un bouton ouvre un écran
  avec des actions réelles vers les caches, les doublons et les anciens médias. Les
  fichiers personnels ne sont pas supprimés automatiquement : tu les sélectionnes et
  confirmes dans leurs écrans dédiés. Le total reste une estimation.

## Version 3.8 — Agent préconfiguré et quota quotidien
**Créé par Prince Simbi** · Portfolio : https://princesimbi.vercel.app

- **Agent Groq préconfiguré** : l'APK officiel inclut la clé injectée au moment du
  build depuis un fichier local ignoré par Git. La valeur n'est pas enregistrée dans
  le code source, les commits ou la documentation. Une clé personnelle peut la remplacer.
- **Quota de 20 prompts par jour** : le compteur est local à l'installation, utilise la
  date locale et se remet à zéro au changement de jour. Un prompt est compté une fois;
  les appels d'outils et étapes internes ne sont pas comptés séparément. À 20, l'envoi
  est bloqué jusqu'au lendemain.
- **Compteur discret** `utilisés/20` en haut à droite de l'écran Agent IA.
- **À savoir** : la clé intégrée à un APK peut être récupérée et utilisée en dehors de
  l'app. Le quota local est une limite d'usage pratique, pas une protection contre le
  contournement (effacer les données ou réinstaller peut le remettre à zéro).

## Versions 1.x — Premières bases
- Création de SiryxCleaner (Android 13+) : analyse du stockage, gros fichiers,
  doublons, captures d'écran, applis inutilisées, rappel de nettoyage.
- Scan du téléphone (`PhoneScanner`, `OtherScanner`), nettoyage 1 clic par
  Accessibilité (`AutoCleaner`), workflow GitHub Actions de compilation APK,
  modernisation de l'interface et correctifs de compilation (import `Box`,
  clashs JVM des setters du ViewModel).
