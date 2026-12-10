# Bloom Nutrition

Appli Android pour suivre ce qu'on mange : calories, protéines, glucides et lipides, jour par jour, avec des graphes et une courbe de poids. Tout reste sur le téléphone, il n'y a pas de compte à créer.

## Installer

Télécharge `Bloom-Nutrition.apk` sur la page [Releases](../../releases/latest) depuis ton téléphone, puis ouvre le fichier. Android demande d'autoriser l'installation depuis le navigateur ou le gestionnaire de fichiers : accepte, puis installe. Sur l'écran d'accueil, l'appli s'appelle Bloom.

Il faut Android 11 ou plus récent.

## Premiers pas

Au premier lancement, les objectifs sont vides et l'appli compte simplement ce que tu manges. Pour fixer des objectifs, ouvre les paramètres avec la roue crantée. Entre ton profil, ton activité et ce que tu vises (sèche, maintien ou masse), puis appuie sur Recalculer : l'appli propose des objectifs que tu peux corriger à la main avant d'enregistrer.

Les thèmes de couleur se choisissent sur la même page. Tu peux aussi créer le tien.

## Ajouter un repas

Le bouton + de l'onglet Nutrition ouvre l'ajout d'un repas. Tu peux entrer les macros à la main ou composer le repas avec des aliments. Quand tu crées un aliment, tu peux scanner son code-barres : les valeurs viennent d'Open Food Facts.

Pour aller plus vite avec une IA, appuie sur { } dans l'écran d'ajout, puis sur « Copier le prompt IA ». Colle ce texte dans ChatGPT ou Claude avec la photo de ton repas. L'IA répond avec un bloc de texte : copie-le, reviens dans l'appli et appuie sur Coller. Le repas se remplit, tu vérifies et tu enregistres.

## Graphes

L'onglet Graphes montre la semaine en cours, les moyennes et l'évolution des calories ou de chaque macro sur une semaine, un mois, trois mois ou depuis le début. Touche un jour pour voir le détail de ses repas. Les pesées se notent dans Pesées et donnent la courbe de poids.

## Sauvegarde

Une fois par semaine, l'appli enregistre une copie de tes données dans Téléchargements/Bloom Nutrition et garde les trois dernières. Dans les paramètres, Exporter PC copie toutes les données dans le presse-papiers et Importer PC les restaure, par exemple sur un nouveau téléphone.

## Mettre à jour

Télécharge la nouvelle version sur la page Releases et installe-la par-dessus l'ancienne. Tes données restent.

## Compiler

Le projet s'ouvre dans Android Studio. La clé qui signe les versions publiées n'est pas dans le dépôt. Sans elle, la version release est signée avec la clé de debug.
